const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const ts = require('typescript');
function setup() {
  const disk = new Map(), calls = []; let current = true, failWrite = false, handler;
  const scope = { exports: {} };
  const output = ts.transpileModule(fs.readFileSync('src/services/weeklySteps.ts', 'utf8'), { compilerOptions: {
    module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true,
  } }).outputText;
  vm.runInNewContext(output, { exports: scope.exports, Date, Intl, Error, Promise, JSON, Number, AbortController,
    require: (name) => ({ '@react-native-async-storage/async-storage': {
      getItem: async (key) => disk.get(key) ?? null,
      setItem: async (key, value) => { if (failWrite) throw Error('Disk full'); disk.set(key, value); },
      removeItem: async (key) => { disk.delete(key); },
    }, './api': { apiClient: { get: async (url, config) => {
      calls.push({ url, config }); if (handler) return handler();
      return { data: { data: dto(8) } };
    } } } })[name] });
  const core = scope.exports;
  const dto = (count) => {
    const monday = core.localWeekStart('UTC');
    const sunday = new Date(monday + 'T12:00:00Z'); sunday.setUTCDate(sunday.getUTCDate() + 6);
    return { weekStart: monday, weekEnd: sunday.toISOString().slice(0, 10), timeZone: 'UTC', completedSteps: count };
  };
  return { ...core, disk, calls, dto,
    session: (owner = 'API#A') => new core.WeeklyStepsSession(owner, 'UTC', 1, () => current),
    set current(value) { current = value; }, set failWrite(value) { failWrite = value; }, set handler(value) { handler = value; },
  };
}
test('weekly calendar respects timezone, DST and crossing a year', () => {
  const s = setup(), now = Date.parse('2026-12-06T17:01:00Z');
  assert.equal(s.localWeekStart('Asia/Ho_Chi_Minh', now), '2026-12-07');
  assert.equal(s.localWeekStart('UTC', now), '2026-11-30');
  assert.equal(s.localWeekStart('America/New_York', Date.parse('2026-03-08T16:00:00Z')), '2026-03-02');
  assert.equal(s.localWeekStart('UTC', Date.parse('2027-01-01T12:00:00Z')), '2026-12-28');
});
test('cache is scoped by owner, week and timezone; zero remains a valid number', async () => {
  const s = setup(); const data = s.dto(0); s.handler = async () => ({data:{data}});
  await s.session().refresh();
  const saved = await s.session().load(); assert.equal(saved.data.completedSteps, 0);
  assert.equal(await s.session('API#B').load(), null);
  assert.equal(s.matchesWeek(saved, 'API#A', 'Asia/Ho_Chi_Minh'), false);
  assert.equal(s.matchesWeek(saved, 'API#A', 'UTC', Date.now() + 8 * 86400000), false);
});
test('corrupt or expired cache does not invent a zero count', async () => {
  const s = setup(); s.disk.set('orbit-weekly-steps:API#A', '{bad'); assert.equal(await s.session().load(), null);
  s.disk.set('orbit-weekly-steps:API#A', JSON.stringify({owner:'API#A',data:{...s.dto(8),weekStart:'2000-01-03'}}));
  assert.equal(await s.session().load(), null);
});
test('network failure keeps the saved snapshot intact', async () => {
  const s = setup(); await s.session().refresh(); s.handler = async () => { throw Error('Offline'); };
  await assert.rejects(s.session().refresh()); assert.equal((await s.session().load()).data.completedSteps, 8);
});
test('latest server response wins and an older response cannot overwrite it', async () => {
  const s = setup(), session = s.session(); const responses = [];
  s.handler = () => new Promise((resolve) => responses.push(resolve));
  const first = session.refresh(); const oldRejected = assert.rejects(first, s.WeeklyStepsClosed);
  const second = session.refresh(); responses[1]({data:{data:s.dto(9)}}); await second;
  responses[0]({data:{data:s.dto(2)}}); await oldRejected;
  assert.equal((await session.load()).data.completedSteps, 9);
});
test('closing or switching account ignores late responses without caching them', async () => {
  for (const close of [true, false]) {
    const s = setup(); let resolve; s.handler = () => new Promise((done) => { resolve = done; });
    const session = s.session(), request = session.refresh(); const rejected = assert.rejects(request, s.WeeklyStepsClosed);
    if (close) session.close(); else s.current = false;
    resolve({data:{data:s.dto(8)}}); await rejected; assert.equal(s.disk.size, 0);
  }
});
test('storage failure retains live server figures and reports cache unavailable', async () => {
  const s = setup(); s.failWrite = true; const result = await s.session().refresh();
  assert.equal(result.snapshot.data.completedSteps, 8); assert.equal(result.cached, false); assert.equal(s.disk.size, 0);
});
test('account deletion removes only its own weekly snapshot', async () => {
  const s = setup(); await s.session('API#A').refresh(); await s.session('API#B').refresh();
  await s.removeWeeklyStepsOwner('API#A'); assert.equal(await s.session('API#A').load(), null);
  assert.equal((await s.session('API#B').load()).data.completedSteps, 8);
});
test('malformed or wrong-week provider data is never accepted as a fresh count', async () => {
  const s = setup();
  for (const data of [{...s.dto(8),completedSteps:-1},{...s.dto(8),completedSteps:1.2},{...s.dto(8),weekStart:'2000-01-03'},{...s.dto(8),weekEnd:'invalid'}]) {
    s.handler = async () => ({data:{data}}); await assert.rejects(s.session().refresh());
  }
  assert.equal(s.disk.size, 0);
});
test('apiClient preserves explicit X-Timezone-Offset, falls back to UTC, and keeps only UUID subtask IDs', async () => {
  let deviceTimeZone = 'Asia/Ho_Chi_Minh';
  const requests = [];
  const scope = { exports: {} };
  const output = ts.transpileModule(fs.readFileSync('src/services/api.ts', 'utf8'), { compilerOptions: {
    module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true,
  } }).outputText;
  vm.runInNewContext(output, {
    exports: scope.exports,
    __DEV__: true,
    process: { env: {} },
    Intl: { DateTimeFormat: () => ({ resolvedOptions: () => ({ timeZone: deviceTimeZone }) }) },
    Date, Error, Promise, JSON, Set, RegExp, encodeURIComponent,
    require: (name) => ({
      axios: require('axios'),
      'react-native': { Platform: { OS: 'android' } },
      './tasks/taskMutations': { mutationBody: (op) => op },
      '../store/useAuthStore': { useAuthStore: { getState: () => ({ sessionRevision: 1, token: 'tok', refreshToken: null }) } },
    })[name] ?? require(name),
  });
  const { apiClient, TaskService } = scope.exports;
  apiClient.defaults.adapter = async (config) => {
    requests.push(config);
    return { data: { success: true, data: { id: 'task-1', subtasks: [] } }, status: 200, statusText: 'OK', headers: {}, config };
  };

  await apiClient.get('/users/me/progress/weekly-steps', { headers: { 'X-Timezone-Offset': 'UTC' } });
  assert.equal(requests[0].headers.get('X-Timezone-Offset'), 'UTC');

  deviceTimeZone = '';
  await apiClient.get('/tasks');
  assert.equal(requests[1].headers.get('X-Timezone-Offset'), 'UTC');

  const validUuid = '550e8400-e29b-41d4-a716-446655440000';
  await TaskService.applySubtasks('task-1', [
    { id: validUuid, title: 'Keep existing', estimatedMinutes: 4, energyLevel: 'LOW', stepOrder: 1, isCompleted: true },
    { id: 'proposal-0', title: 'AI step', estimatedMinutes: 3, energyLevel: 'LOW', stepOrder: 2, isCompleted: false },
    { id: '', title: 'Manual step', estimatedMinutes: 5, energyLevel: 'MEDIUM', stepOrder: 3, isCompleted: false },
  ]);
  const sent = JSON.parse(requests[2].data);
  assert.equal(sent.subtasks[0].id, validUuid);
  assert.equal('id' in sent.subtasks[1], false);
  assert.equal('id' in sent.subtasks[2], false);
});
