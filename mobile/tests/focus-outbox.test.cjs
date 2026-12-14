const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const ts = require('typescript');
const source = fs.readFileSync('src/services/focus/FocusOutbox.ts', 'utf8');
const compiled = ts.transpileModule(source, { compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022 } });
const moduleScope = { exports: {} };
vm.runInNewContext(compiled.outputText, { exports: moduleScope.exports, Date, Promise, Error, JSON, Math });
const { FocusOutbox } = moduleScope.exports;
const payload = (key = 'stable-key') => ({ taskId: 'task-1', durationMinutes: 25, isCompleted: true,
  clientSessionKey: key, startedAt: '2026-12-01T10:00:00Z', completedAt: '2026-12-01T10:25:00Z', timezone: 'Asia/Ho_Chi_Minh' });
function setup() {
  let raw = null, owner = 'A', now = 100, failWrite = false, send = async () => {};
  let entries = [], calls = [];
  const dependencies = { read: async () => raw, write: async (next) => { if (failWrite) throw Error('Disk full'); raw = next; },
    send: async (entry) => { calls.push(entry); await send(entry); }, currentOwner: () => owner,
    retryable: (error) => error.status !== 400, changed: (next) => { entries = next; }, now: () => now };
  let outbox = new FocusOutbox(dependencies);
  return { get box() { return outbox; }, get raw() { return raw; }, get entries() { return entries; }, calls,
    owner: (value) => { owner = value; }, clock: (value) => { now = value; }, failWrite: (value) => { failWrite = value; },
    send: (fn) => { send = fn; }, restart: () => { outbox = new FocusOutbox(dependencies); } };
}
test('persists before sending and keeps stable key after restart', async () => {
  const s = setup(); await s.box.enqueue('A', payload());
  assert.equal(s.calls.length, 0); assert.ok(s.raw.includes('stable-key'));
  s.restart(); await s.box.flush(); assert.equal(s.calls[0].payload.clientSessionKey, 'stable-key'); assert.equal(s.entries.length, 0);
});
test('offline and timeout retain results, back off and later send once', async () => {
  const s = setup(); s.send(async () => { throw Error('Offline or timeout'); });
  await s.box.enqueue('A', payload()); await s.box.flush(); assert.equal(s.entries.length, 1);
  await s.box.flush(); assert.equal(s.calls.length, 1);
  s.clock(100000); s.send(async () => {}); await s.box.flush(); assert.equal(s.calls.length, 2); assert.equal(s.entries.length, 0);
});
test('account switch and logout never send another owner work', async () => {
  const s = setup(); await s.box.enqueue('A', payload()); await s.box.enqueue('B', payload('B-key'));
  s.owner(null); await s.box.flush(); assert.equal(s.calls.length, 0);
  s.owner('B'); await s.box.flush(); assert.equal(s.calls.length, 1); assert.equal(s.calls[0].owner, 'B');
  s.owner('A'); await s.box.flush(); assert.equal(s.calls[1].owner, 'A');
});
test('concurrent flush and duplicate enqueue do not duplicate delivery', async () => {
  const s = setup(); await Promise.all([s.box.enqueue('A', payload()), s.box.enqueue('A', payload())]);
  await Promise.all([s.box.flush(), s.box.flush(), s.box.flush()]); assert.equal(s.calls.length, 1);
});
test('storage failure prevents sends and preserves prior work', async () => {
  const s = setup(); s.failWrite(true); await assert.rejects(s.box.enqueue('A', payload())); assert.equal(s.calls.length, 0);
  s.failWrite(false); await s.box.enqueue('A', payload()); s.failWrite(true); await assert.rejects(s.box.flush());
  assert.equal(s.entries.length, 1); s.failWrite(false); await s.box.flush(); assert.equal(s.calls[0].payload.clientSessionKey, s.calls[1].payload.clientSessionKey);
});
test('permanent errors remain visible without automatic infinite retry', async () => {
  const s = setup(); s.send(async () => { throw { status: 400 }; }); await s.box.enqueue('A', payload()); await s.box.flush();
  assert.equal(s.entries[0].blocked, true); s.clock(100000); await s.box.flush(); assert.equal(s.calls.length, 1);
});
test('deleting one account removes its queued work only', async () => {
  const s = setup(); await s.box.enqueue('A', payload()); await s.box.enqueue('B', payload('B-key')); await s.box.removeOwner('A');
  s.restart(); await s.box.hydrate(); assert.equal(s.entries.length, 1); assert.equal(s.entries[0].owner, 'B');
});

test('manual retry can recover a previously blocked record after user intervention', async () => {
  const s = setup(); s.send(async () => { throw { status: 400 }; });
  await s.box.enqueue('A', payload()); await s.box.flush(); assert.equal(s.entries[0].blocked, true);
  s.send(async () => {}); await s.box.retry('A'); assert.equal(s.entries.length, 0); assert.equal(s.calls.length, 2);
});
