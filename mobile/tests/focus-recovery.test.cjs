const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const ts = require('typescript');
function load(path, mocks) {
  const output = ts.transpileModule(fs.readFileSync(path, 'utf8'), {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true },
  }).outputText;
  const scope = { exports: {} };
  vm.runInNewContext(output, { exports: scope.exports, require: (name) => mocks[name] ?? require(name),
    Date, Intl, Error, Promise, JSON, Math });
  return scope.exports;
}
function setup({ storageFailure = false, signedIn = true } = {}) {
  let raw = null;
  const calls = [];
  const now = Date.now();
  const focus = { workspaceOwner: 'https://api.example.com/api/v1#A', session: { taskId: 'task', mode: 'pomodoro',
    timer: { minutes: 25, remainingSeconds: 1500, sessionKey: 'recovered-key', startedAt: now - 1600000, endsAt: now - 100000 } },
    setTimer(timer) { this.session.timer = timer; } };
  const state = { isAuthenticated: signedIn, user: { id: 'A' } };
  const core = load('src/services/focus/FocusOutbox.ts', {});
  const service = load('src/services/focusOutbox.ts', {
    '@react-native-async-storage/async-storage': { getItem: async () => raw,
      setItem: async (_key, value) => { if (storageFailure) throw Error('Disk full'); raw = value; } },
    './api': { API_BASE_URL: 'https://api.example.com/api/v1', apiClient: { post: async (_url, payload) => { calls.push(payload); } } },
    '../store/useAuthStore': { useAuthStore: { getState: () => state } },
    '../store/useFocusStore': { useFocusStore: { getState: () => focus } },
    '../store/useTaskStore': { useTaskStore: { getState: () => ({ fetchStreak: async () => {} }) } },
    './focus/FocusOutbox': core,
  });
  return { service, calls, focus, state, get raw() { return raw; } };
}
test('opening Today recovers a timer that expired while app was closed', async () => {
  const s = setup(); const end = s.focus.session.timer.endsAt;
  await s.service.syncFocusOutbox();
  assert.equal(s.calls.length, 1); assert.equal(s.calls[0].clientSessionKey, 'recovered-key');
  assert.equal(s.calls[0].completedAt, new Date(end).toISOString());
  assert.equal(s.focus.session.timer.endsAt, null); assert.equal(s.focus.session.timer.remainingSeconds, 0);
  await s.service.syncFocusOutbox(); assert.equal(s.calls.length, 1);
});
test('failed durable write retains expired timer for recovery and sends nothing', async () => {
  const s = setup({ storageFailure: true }); await s.service.syncFocusOutbox();
  assert.equal(s.calls.length, 0); assert.notEqual(s.focus.session.timer.endsAt, null);
  assert.equal(s.service.useFocusSyncState.getState().storageError, true);
});
test('logout or another account cannot recover the previous owner timer', async () => {
  const s = setup({ signedIn: false }); await s.service.syncFocusOutbox(); assert.equal(s.calls.length, 0);
  s.state.isAuthenticated = true; s.state.user.id = 'B';
  await s.service.syncFocusOutbox(); assert.equal(s.calls.length, 0); assert.notEqual(s.focus.session.timer.endsAt, null);
});
