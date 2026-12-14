const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const ts = require('typescript');
function load(path, mocks) {
  const output = ts.transpileModule(fs.readFileSync(path, 'utf8'), { compilerOptions: {
    module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true,
  } }).outputText;
  const scope = { exports: {} };
  vm.runInNewContext(output, { exports: scope.exports, require: (name) => mocks[name] ?? require(name),
    Date, Error, Promise, JSON, Math, AbortController }); return scope.exports;
}
const steps = () => [{ title: 'Open the material', estimatedMinutes: 2, energyLevel: 'LOW' },
  { title: 'Read and answer remaining questions', estimatedMinutes: 12, energyLevel: 'MEDIUM' }];
const http = (status) => Object.assign(Error('HTTP'), { isAxiosError: true, response: { status } });
function setup() {
  const disk = new Map(), calls = [], receipts = new Map(); let failWrite = false, loseAck = false, current = true, revision = 1, handler, beforeWrite;
  let fresh = { id: 'task', syncVersion: 2, status: 'DOING', subtasks: [{ id: 'new', isCompleted: false }] };
  const core = load('src/services/tasks/stepRefinement.ts', {
    '@react-native-async-storage/async-storage': {
      getItem: async (key) => disk.get(key) ?? null,
      setItem: async (key, value) => { if (beforeWrite) await beforeWrite(); if (failWrite) throw Error('Disk full'); disk.set(key, value); },
      removeItem: async (key) => { disk.delete(key); },
    },
    './taskMutations': { mutationKey: () => 'key-' + Math.random().toString(36).slice(2) },
    '../api': { TaskService: { getTask: async () => fresh }, apiClient: { post: async (url, body, config) => {
      calls.push({ url, body: JSON.parse(JSON.stringify(body)), config });
      if (handler) return handler(url, body, config);
      if (url.endsWith('/check')) return { data: { data: receipts.get(body.key) ?? null } };
      if (url.endsWith('/preview')) return { data: { data: { suggestedSubtasks: steps(), isFallback: false } } };
      if (!receipts.has(body.key)) receipts.set(body.key, { task: fresh, firstSubtaskId: 'new' });
      if (loseAck) { loseAck = false; throw Error('Lost ACK'); }
      return { data: { data: receipts.get(body.key) } };
    } } },
  });
  return { ...core, disk, calls, receipts,
    session: (owner = 'API#A', step = 'old') => new core.StepRefinementSession(owner, revision, 'task', step, 1, () => current && revision === 1),
    set failWrite(value) { failWrite = value; }, set loseAck(value) { loseAck = value; },
    set current(value) { current = value; }, set revision(value) { revision = value; },
    set handler(value) { handler = value; }, set fresh(value) { fresh = value; }, set beforeWrite(value) { beforeWrite = value; },
  };
}
test('preview sends explicit reason/context and never writes a command', async () => {
  const s = setup(), session = s.session(); await session.restore(); assert.equal(s.calls.length, 0);
  const result = await session.preview('UNCLEAR', 'Existing passage only', 'vi');
  assert.equal(result.suggestedSubtasks.length, 2); assert.equal(s.disk.size, 0);
  assert.equal(s.calls[0].body.reason, 'UNCLEAR'); assert.equal(s.calls[0].body.expectedVersion, 1);
  assert.equal(s.calls[0].config.timeout, 6000);
});
test('closing or changing accounts ignores a late preview response', async () => {
  for (const changeAccount of [false, true]) {
    const s = setup(); let resolve; s.handler = () => new Promise((done) => { resolve = done; });
    const session = s.session(), result = session.preview('TOO_BIG', '', 'en');
    if (changeAccount) s.revision = 2; else session.close();
    resolve({ data: { data: { suggestedSubtasks: steps() } } });
    await assert.rejects(result, s.RefinementClosed); assert.equal(s.disk.size, 0);
  }
});
test('failed durable write prevents any apply request', async () => {
  const s = setup(); s.failWrite = true; await assert.rejects(s.session().apply(steps()), /Disk full/);
  assert.equal(s.calls.length, 0); assert.equal(s.disk.size, 0);
});
test('lost ACK survives reopening and retries exactly the same payload once', async () => {
  const s = setup(); s.loseAck = true; const first = s.session();
  await assert.rejects(first.apply(steps()), /Lost ACK/); first.close(); assert.equal(s.disk.size, 1);
  const second = s.session();
  s.handler = async () => { throw Error('Still offline during check'); };
  await assert.rejects(second.restore()); s.handler = null;
  assert.equal(second.command.key, s.calls[0].body.key);
  const result = await second.apply([{ ...steps()[0], title: 'Must not replace pending payload' }]);
  assert.deepEqual(s.calls[2].body, s.calls[0].body); assert.equal(s.receipts.size, 1);
  assert.equal(result.firstSubtaskId, 'new'); assert.equal(s.disk.size, 0);
});
test('conflict clears the rejected command without silently retrying a new version', async () => {
  const s = setup(); s.handler = async () => { throw http(409); }; const session = s.session();
  await assert.rejects(session.apply(steps())); assert.equal(session.command, null); assert.equal(s.disk.size, 0);
  assert.equal(s.calls.length, 1); assert.equal(s.calls[0].body.expectedVersion, 1);
});
test('receipt is reconciled with latest server state rather than rolling back later edits', async () => {
  const s = setup(); s.fresh = { id: 'task', syncVersion: 8, title: 'Newer edit', subtasks: [] };
  const result = await s.session().apply(steps()); assert.equal(result.task.syncVersion, 8); assert.equal(result.task.title, 'Newer edit');
});
test('account switch after durable write prevents sending and leaves recoverable command', async () => {
  const s = setup(); s.beforeWrite = async () => { s.current = false; };
  await assert.rejects(s.session().apply(steps()), s.RefinementClosed);
  assert.equal(s.calls.length, 0); assert.equal(s.disk.size, 1);
  s.current = true; s.beforeWrite = null; s.fresh = { id: 'task', syncVersion: 1, subtasks: [{id:'old', isCompleted:false}] }; assert.ok(await s.session().restore());
});
test('pending requests and account cleanup stay scoped to their owner', async () => {
  const s = setup(); s.loseAck = true; await assert.rejects(s.session('API#A').apply(steps()));
  assert.equal(await s.session('API#B').restore(), null);
  await s.removeRefinementOwner('API#B'); assert.equal(s.disk.size, 1);
  await s.removeRefinementOwner('API#A'); assert.equal(s.disk.size, 0);
});
test('refined-step validation enforces count, meaningful names and starter duration', () => {
  const s = setup(); assert.equal(s.validRefinedSteps(steps()), true);
  for (const invalid of [[], [steps()[0]], [{ ...steps()[0], estimatedMinutes: 5 }, steps()[1]],
    [steps()[0], { ...steps()[1], title: ' ' }], [steps()[0], { ...steps()[1], estimatedMinutes: 21 }]]) {
    assert.equal(s.validRefinedSteps(invalid), false);
  }
});
test('Focus keeps paused Pomodoro but resets only a confirmed step timer on advance', async () => {
  const { useFocusStore } = load('src/store/useFocusStore.ts', {
    '@react-native-async-storage/async-storage': { getItem: async () => null, setItem: async () => {} },
  });
  await Promise.resolve(); await Promise.resolve();
  const focus = useFocusStore.getState(); focus.open('task', 'old'); focus.selectMode('pomodoro');
  focus.setTimer({ minutes: 25, remainingSeconds: 1500, endsAt: Date.now() + 1400000, sessionKey: 'same-session' });
  focus.pause(); const paused = useFocusStore.getState().session.timer;
  assert.equal(paused.endsAt, null); focus.advance('new');
  assert.equal(useFocusStore.getState().session.timer.sessionKey, 'same-session');
  assert.equal(useFocusStore.getState().session.timer.remainingSeconds, paused.remainingSeconds);
  focus.selectMode('step'); focus.setTimer({ minutes: 3, remainingSeconds: 80, endsAt: null });
  assert.equal(useFocusStore.getState().session.timer.remainingSeconds, 80); // Cancelling modal does not call advance.
  focus.advance('newer'); assert.equal(useFocusStore.getState().session.timer, undefined);
});

test('read-only reconciliation recovers a saved request even when opening another step', async () => {
  const s = setup(); s.loseAck = true; await assert.rejects(s.session().apply(steps()));
  const opened = s.session('API#A', 'new'); assert.equal(await opened.restore(), null);
  assert.equal(opened.recovered.firstSubtaskId, 'new'); assert.equal(opened.recovered.oldStepId, 'old');
  assert.equal(s.calls.filter((call) => call.url.endsWith('/apply')).length, 1); assert.equal(s.disk.size, 0);
});
test('remounting a session cannot revive an old preview response', async () => {
  const s = setup(); let resolve; s.handler = () => new Promise((done) => { resolve = done; });
  const session = s.session(); const pending = session.preview('UNCLEAR', '', 'en'); session.close(); session.activate();
  resolve({data:{data:{suggestedSubtasks:steps()}}}); await assert.rejects(pending, s.RefinementClosed);
});
