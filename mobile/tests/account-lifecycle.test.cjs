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
    Date, Error, Promise, JSON, Math });
  return scope.exports;
}
function accountStore() {
  const requests = [];
  const axios = require('axios');
  const { useAuthStore } = load('src/store/useAuthStore.ts', {
    axios: { __esModule: true, ...axios, default: { post: (...args) => { requests.push(args); return Promise.reject(Error('Offline')); } } },
    './sessionStorage': { sessionStorage: { getItem: async () => null, setItem: async () => {} } },
    '../services/api': { API_BASE_URL: 'https://api.example.com/api/v1', AuthService: {} },
  });
  return { store: useAuthStore, requests };
}
test('logout clears local secrets immediately even when server revocation fails offline', async () => {
  const { store, requests } = accountStore(); await Promise.resolve(); await Promise.resolve();
  store.setState({ user: { id: 'A' }, token: 'access-A', refreshToken: 'refresh-A', isAuthenticated: true });
  store.getState().logout();
  assert.equal(store.getState().isAuthenticated, false); assert.equal(store.getState().token, null);
  assert.equal(store.getState().refreshToken, null); assert.equal(requests.length, 1);
  await Promise.resolve();
});
test('sign-in redirect and success notice are delivered in one state transition', async () => {
  const { store } = accountStore(); await Promise.resolve(); await Promise.resolve();
  store.setState({ requiresSignIn: false, isAuthenticated: true, user: { id: 'A' }, token: 'access-A' });
  const observations = [];
  const stop = store.subscribe((state) => { if (state.requiresSignIn) observations.push(state.notice); });
  store.getState().requireSignIn('password-updated'); stop();
  assert.ok(observations.length > 0); assert.equal(observations[0], 'password-updated');
  assert.equal(store.getState().token, null);
});
function fakeStore(kind, activeOwner, writeFailure = false) {
  const persisted = [];
  const state = { workspaceOwner: activeOwner, savedWorkspaces: { A: { tasks: ['private-A'] }, B: { tasks: ['private-B'] } },
    savedSessions: { A: { taskId: 'A' }, B: { taskId: 'B' } },
    bindWorkspace(owner) { state.workspaceOwner = owner; } };
  return { persisted, getState: () => state, setState: (update) => Object.assign(state, update(state)),
    persist: { getOptions: () => ({ name: kind, partialize: (value) => value,
      storage: { setItem: async (_name, value) => { if (writeFailure) throw Error('Disk full'); persisted.push(JSON.parse(JSON.stringify(value))); } } }) } };
}
function purgeSetup(activeOwner, fail = false) {
  const tasks = fakeStore('tasks', activeOwner, fail), focus = fakeStore('focus', activeOwner), boards = fakeStore('boards', activeOwner);
  const removed = [];
  const { purgeAccountData } = load('src/services/purgeAccountData.ts', {
    '../store/useTaskStore': { useTaskStore: tasks }, '../store/useFocusStore': { useFocusStore: focus },
    '../store/useBoardStore': { useBoardStore: boards }, '../store/taskCacheStorage': { waitForTaskCache: async () => {} },
    './weeklySteps': { removeWeeklyStepsOwner: async () => {} },
    './tasks/stepRefinement': { removeRefinementOwner: async () => {} },
    './focusOutbox': { focusOutbox: { removeOwner: async (owner) => { removed.push(owner); } } },
  });
  return { purgeAccountData, tasks, focus, boards, removed };
}
test('account deletion persists removal of its cached work and queued sessions', async () => {
  const s = purgeSetup('A'); await s.purgeAccountData('A');
  assert.equal(s.tasks.getState().workspaceOwner, 'locked');
  assert.equal(s.tasks.getState().savedWorkspaces.A, undefined); assert.ok(s.tasks.getState().savedWorkspaces.B);
  assert.equal(s.focus.getState().savedSessions.A, undefined); assert.ok(s.focus.getState().savedSessions.B);
  assert.equal(s.tasks.persisted[0].state.savedWorkspaces.A, undefined); assert.deepEqual(s.removed, ['A']);
});
test('finishing deletion after account switch preserves the new account and reports storage failures', async () => {
  const s = purgeSetup('B', true); await assert.rejects(s.purgeAccountData('A'));
  assert.equal(s.tasks.getState().workspaceOwner, 'B'); assert.equal(s.boards.getState().workspaceOwner, 'B');
  assert.ok(s.tasks.getState().savedWorkspaces.B); assert.deepEqual(s.removed, ['A']);
});
