const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const ts = require('typescript');
const clone = (value) => JSON.parse(JSON.stringify(value));
const httpError = (status, data = {}) => Object.assign(Error(status ? `HTTP ${status}` : 'Offline'),
  { isAxiosError: true, ...(status ? { response: { status, data: { success: false, data } } } : {}) });
function load(path, mocks) {
  const output = ts.transpileModule(fs.readFileSync(path, 'utf8'), { compilerOptions: {
    module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true,
  } }).outputText;
  const module = { exports: {} };
  vm.runInNewContext(output, { exports: module.exports, require: (name) => mocks[name] ?? require(name),
    Date, Intl, Math, Error, Promise, JSON, Set, Map, Object, AbortController, console: { warn() {} },
    setTimeout: (fn, ms) => { const timer = setTimeout(fn, ms); timer.unref(); return timer; }, clearTimeout });
  return module.exports;
}
const task = (id = 'task-A') => ({ id, title: 'Original', description: '', boardId: 'board-main', status: 'TODO',
  energyRequired: 'MEDIUM', urgency: 'MEDIUM', position: 0, syncVersion: 0, createdAt: '2026-12-04T10:00:00Z',
  subtasks: [{ id: 'step-A', taskId: id, title: 'Open file', estimatedMinutes: 3, energyLevel: 'LOW', stepOrder: 1, isCompleted: false }] });
async function setup() {
  const disk = new Map(); const server = new Map([['task-A', task()], ['task-B', task('task-B')]]);
  const receipts = new Map(), captures = new Map(), requests = []; let offline = false, failWrites = false, lostAck = false, customSend;
  const focus = { session: null, pause() { this.paused = true; } };
  const storage = { getItem: async (key) => disk.get(key) ?? null,
    setItem: async (key, value) => { if (failWrites) throw Error('Disk full'); disk.set(key, value); }, removeItem: async (key) => disk.delete(key) };
  let store, cache;
  const api = {
    getTasks: async () => clone([...server.values()]),
    getTask: async (id) => { if (!server.has(id)) throw httpError(404); return clone(server.get(id)); },
    mutate: async (id, op) => {
      requests.push({ owner: store.getState().workspaceOwner, id, op: clone(op) });
      if (customSend) return customSend(id, op);
      if (offline) throw httpError();
      if (!server.has(id)) throw httpError(404);
      if (receipts.has(op.key)) return clone(receipts.get(op.key));
      const current = server.get(id);
      if (current.syncVersion !== op.expectedVersion) throw httpError(409, { code: 'STALE_VERSION', task: clone(current) });
      if (op.kind === 'STATUS' && op.status === 'DOING' && [...server.values()].some((t) => t.id !== id && t.status === 'DOING')) {
        throw httpError(409, { rule: 'SINGLE_TASK_WIP_LIMIT' });
      }
      if (op.kind === 'UPDATE') { Object.assign(current, op.update); if (op.update.clearDeadline) current.deadline = null; }
      if (op.kind === 'STATUS') current.status = op.status;
      if (op.kind === 'SUBTASK') current.subtasks.find((step) => step.id === op.subtaskId).isCompleted = op.completed;
      current.syncVersion++; receipts.set(op.key, clone(current));
      if (lostAck) { lostAck = false; throw httpError(); }
      return clone(current);
    },
    quickCapture: async (title, energy, description, board, key) => {
      if (offline) throw httpError();
      if (captures.has(key)) return clone(captures.get(key));
      const created = { ...task('created-task'), title, description, energyRequired: energy, captureKey: key, status: 'BACKLOG', subtasks: [] };
      server.set(created.id, created); captures.set(key, clone(created)); return clone(created);
    },
    deleteTask: async (id) => { if (offline) throw httpError(); server.delete(id); },
    cancelCapture: async () => {},
  };
  const streakApi = { getStreak: async () => ({}) };
  async function restart() {
    cache = load('src/store/taskCacheStorage.ts', { '@react-native-async-storage/async-storage': storage });
    const model = load('src/services/tasks/taskMutations.ts', {});
    const module = load('src/store/useTaskStore.ts', {
      './taskCacheStorage': cache, '../services/tasks/taskMutations': model,
      '../ui/locale': { deviceText: (_vi, en) => en }, 'react-native': { AppState: { currentState: 'background' } },
      '../services/haptics': { triggerImpact() {}, triggerNotification() {}, ImpactFeedbackStyle: {}, NotificationFeedbackType: {} },
      './useFocusStore': { useFocusStore: { getState: () => focus } },
      '../services/api': { TaskService: api, StreakService: streakApi },
    });
    store = module.useTaskStore;
    if (!store.persist.hasHydrated()) await new Promise((resolve) => store.persist.onFinishHydration(resolve));
  }
  await restart(); store.getState().bindWorkspace('A'); store.setState({ tasks: clone([...server.values()]) }); await cache.waitForTaskCache();
  return { get store() { return store; }, server, requests, disk, focus, api, streakApi, restart,
    offline: (value) => { offline = value; }, failWrites: (value) => { failWrites = value; },
    loseAck: () => { lostAck = true; }, send: (value) => { customSend = value; },
    flush: async () => { await store.getState().syncPending(true); await cache.waitForTaskCache(); },
    persisted: () => JSON.parse(disk.get('orbit-task-storage')).state };
}

test('offline edit survives read and restart, then syncs with its stable key', async () => {
  const s = await setup(); s.offline(true);
  assert.equal(await s.store.getState().updateTaskDetails('task-A', { title: 'Báo cáo tiếng Việt', deadline: null }), true);
  await s.flush(); const key = s.store.getState().pendingMutations[0].key;
  await s.store.getState().fetchTasks(); assert.equal(s.store.getState().tasks.find((t) => t.id === 'task-A').title, 'Báo cáo tiếng Việt');
  assert.equal(s.persisted().pendingMutations[0].key, key);
  await s.restart(); s.offline(false); await s.flush();
  assert.equal(s.store.getState().pendingMutations.length, 0); assert.equal(s.server.get('task-A').title, 'Báo cáo tiếng Việt');
  assert.equal(s.requests.at(-1).op.key, key); assert.equal(s.server.get('task-A').deadline, null);
});
test('two offline checklist presses persist desired true then false in order', async () => {
  const s = await setup(); s.offline(true);
  await Promise.all([s.store.getState().toggleSubtask('task-A', 'step-A'), s.store.getState().toggleSubtask('task-A', 'step-A')]);
  await s.flush();
  assert.deepEqual(Array.from(s.store.getState().pendingMutations, (op) => op.completed), [true, false]);
  await s.restart(); s.offline(false); await s.flush();
  assert.equal(s.server.get('task-A').subtasks[0].isCompleted, false); assert.equal(s.server.get('task-A').syncVersion, 2);
  assert.equal(s.store.getState().pendingMutations.length, 0);
});
test('lost acknowledgement replays the same operation without toggling twice', async () => {
  const s = await setup(); s.loseAck();
  await s.store.getState().toggleSubtask('task-A', 'step-A'); await s.flush();
  const original = s.requests[0].op.key;
  // A second flush may already acknowledge the committed receipt; every request still has the same key.
  await s.restart(); await s.flush();
  assert.ok(s.requests.every((request) => request.op.key === original));
  assert.equal(s.server.get('task-A').syncVersion, 1); assert.equal(s.server.get('task-A').subtasks[0].isCompleted, true);
});
test('remote edits are retained as a visible conflict until the user chooses server copy', async () => {
  const s = await setup(); s.offline(true); await s.store.getState().updateTaskDetails('task-A', { title: 'Local edit' }); await s.flush();
  Object.assign(s.server.get('task-A'), { title: 'Remote edit', syncVersion: 1 }); s.offline(false); await s.flush();
  assert.equal(s.store.getState().pendingMutations[0].blocked, 'CONFLICT');
  assert.equal(s.store.getState().tasks.find((t) => t.id === 'task-A').title, 'Local edit');
  const count = s.requests.length; await s.flush(); assert.equal(s.requests.length, count);
  assert.equal(await s.store.getState().resolveMutation('task-A', 'server'), true);
  assert.equal(s.store.getState().pendingMutations.length, 0);
  assert.equal(s.store.getState().tasks.find((t) => t.id === 'task-A').title, 'Remote edit');
});
test('explicit local conflict resolution rebases and sends retained intent', async () => {
  const s = await setup(); s.offline(true); await s.store.getState().updateTaskDetails('task-A', { description: 'Local notes' }); await s.flush();
  Object.assign(s.server.get('task-A'), { title: 'Remote title', syncVersion: 1 }); s.offline(false); await s.flush();
  assert.equal(await s.store.getState().resolveMutation('task-A', 'local'), true); await s.flush();
  assert.equal(s.server.get('task-A').description, 'Local notes'); assert.equal(s.server.get('task-A').title, 'Remote title');
  assert.equal(s.store.getState().pendingMutations.length, 0);
});
test('remote WIP wins, pauses local focus, and retry never renders two active tasks', async () => {
  const s = await setup(); s.offline(true); await s.store.getState().moveTask('task-A', 'DOING'); await s.flush();
  s.focus.session = { taskId: 'task-A' }; Object.assign(s.server.get('task-B'), { status: 'DOING', syncVersion: 1 });
  s.offline(false); await s.flush();
  assert.equal(s.store.getState().pendingMutations[0].blocked, 'WIP'); assert.equal(s.focus.paused, true);
  assert.equal(s.store.getState().tasks.filter((t) => t.status === 'DOING').length, 1);
  Object.assign(s.server.get('task-B'), { status: 'TODO', syncVersion: 2 });
  await s.store.getState().resolveMutation('task-A', 'local'); await s.flush();
  assert.equal(s.store.getState().pendingMutations.length, 0);
  assert.deepEqual(Array.from(s.store.getState().tasks.filter((t) => t.status === 'DOING'), (t) => t.id), ['task-A']);
});
test('confirmed task deletion wins over pending edits', async () => {
  const s = await setup(); s.offline(true); await s.store.getState().updateTaskDetails('task-A', { title: 'Pending' }); await s.flush();
  s.server.delete('task-A'); s.offline(false); await s.flush();
  assert.equal(s.store.getState().pendingMutations.length, 0); assert.ok(!s.store.getState().tasks.some((t) => t.id === 'task-A'));
});
test('404 for a mutation endpoint does not delete a parent task that still exists', async () => {
  const s = await setup(); s.send(async () => { throw httpError(404); });
  await s.store.getState().updateTaskDetails('task-A', { title: 'Pending' }); await s.flush();
  assert.ok(s.store.getState().tasks.some((t) => t.id === 'task-A'));
  assert.equal(s.store.getState().pendingMutations[0].blocked, 'INVALID');
});
test('storage failure rolls back optimistic edit and never sends an unpersisted mutation', async () => {
  const s = await setup(); s.failWrites(true);
  assert.equal(await s.store.getState().updateTaskDetails('task-A', { title: 'Must not send' }), false);
  assert.equal(s.requests.length, 0); assert.equal(s.store.getState().pendingMutations.length, 0);
  assert.equal(s.store.getState().tasks.find((t) => t.id === 'task-A').title, 'Original');
});
test('switching accounts while a request is in flight cannot acknowledge or overwrite the new workspace', async () => {
  const s = await setup(); let release, didStart; const delayed = new Promise((resolve) => { release = resolve; });
  const started = new Promise((resolve) => { didStart = resolve; });
  s.send(async (id) => { didStart(); await delayed; return { ...clone(s.server.get(id)), title: 'Server A', syncVersion: 1 }; });
  await s.store.getState().updateTaskDetails('task-A', { title: 'Saved A' });
  const sending = s.store.getState().syncPending();
  await started;
  // The persisted intent belongs to A regardless of when the cancelled request finishes.
  s.store.getState().bindWorkspace('B'); s.store.setState({ tasks: [task('B-private')] }); release(); await sending;
  assert.equal(s.store.getState().workspaceOwner, 'B'); assert.equal(s.store.getState().tasks[0].id, 'B-private');
  assert.equal(s.store.getState().pendingMutations.length, 0);
  s.store.getState().bindWorkspace('A'); assert.equal(s.store.getState().pendingMutations.length, 1);
});
test('offline-created tasks remap dependent edits and status to their server identity', async () => {
  const s = await setup(); s.store.setState({ tasks: [] }); s.server.clear(); s.offline(true);
  const local = s.store.getState().addTask('A new task');
  await s.store.getState().updateTaskDetails(local.id, { description: 'Keep notes', estimatedMinutes: 20 });
  await s.store.getState().moveTask(local.id, 'DOING'); await s.flush();
  await s.restart(); s.offline(false); await s.flush();
  assert.equal(s.store.getState().pendingMutations.length, 0);
  assert.equal(s.server.get('created-task').description, 'Keep notes'); assert.equal(s.server.get('created-task').estimatedMinutes, 20);
  assert.equal(s.server.get('created-task').status, 'DOING');
  assert.ok(s.requests.every((request) => request.id === 'created-task'));
});
test('old persisted caches without pendingMutations still hydrate', async () => {
  const s = await setup(); const cached = s.persisted(); delete cached.pendingMutations;
  s.disk.set('orbit-task-storage', JSON.stringify({ state: cached, version: 0 })); await s.restart();
  assert.equal(s.store.getState().pendingMutations.length, 0); assert.ok(s.store.getState().tasks.length > 0);
});

test('late streak acknowledgement from the old account cannot overwrite the new workspace', async () => {
  const s = await setup(); let finish;
  s.streakApi.getStreak = () => new Promise((resolve) => { finish = resolve; });
  const pending = s.store.getState().fetchStreak();
  s.store.getState().bindWorkspace('B');
  s.store.setState({ streak: { ...s.store.getState().streak, totalXp: 7 } });
  finish({ totalXp: 999 }); await pending;
  assert.equal(s.store.getState().streak.totalXp, 7);
});

test('failed storage during deletion retains the task and its pending edits', async () => {
  const s = await setup(); s.offline(true);
  await s.store.getState().updateTaskDetails('task-A', { title: 'Keep this local edit' }); await s.flush();
  s.offline(false); s.failWrites(true); await s.store.getState().deleteTask('task-A');
  assert.equal(s.store.getState().tasks.find((t) => t.id === 'task-A')?.title, 'Keep this local edit');
  assert.equal(s.store.getState().pendingMutations.length, 1);
  assert.equal(s.store.getState().pendingDeletes.length, 0);
  assert.equal(s.server.has('task-A'), true);
});

test('failed storage while choosing server copy does not discard retained local intent', async () => {
  const s = await setup(); s.offline(true);
  await s.store.getState().updateTaskDetails('task-A', { title: 'Keep this local edit' }); await s.flush();
  Object.assign(s.server.get('task-A'), { title: 'Remote edit', syncVersion: 1 }); s.offline(false); await s.flush();
  s.failWrites(true);
  assert.equal(await s.store.getState().resolveMutation('task-A', 'server'), false);
  assert.equal(s.store.getState().pendingMutations.length, 1);
  assert.equal(s.store.getState().tasks.find((t) => t.id === 'task-A').title, 'Keep this local edit');
});

test('stopping point survives offline restart and lost ACK with unchanged task progress', async () => {
  const s = await setup(); s.offline(true);
  const note = 'Đã viết ý 1. Lần tới thêm ví dụ cho ý 2.';
  assert.equal(await s.store.getState().updateTaskDetails('task-A', { resumeNote: note }), true);
  await s.flush(); const first = s.store.getState().pendingMutations[0];
  assert.equal(s.persisted().tasks.find((t) => t.id === 'task-A').resumeNote, note);
  assert.equal(s.store.getState().tasks[0].title, 'Original');
  assert.equal(s.store.getState().tasks[0].subtasks[0].isCompleted, false);
  await s.restart(); s.offline(false); s.loseAck(); await s.flush(); await s.flush();
  assert.equal(s.server.get('task-A').resumeNote, note); assert.equal(s.server.get('task-A').syncVersion, 1);
  assert.equal(s.store.getState().pendingMutations.length, 0);
  assert.equal(s.requests.filter((r) => r.id === 'task-A').every((r) => r.op.key === first.key), true);
  assert.equal(s.focus.session, null);
});
test('stopping point removal is durable offline and does not delete task notes', async () => {
  const s = await setup(); s.offline(true);
  await s.store.getState().updateTaskDetails('task-A', { resumeNote: 'Continue here', description: 'General task note' });
  await s.flush(); await s.store.getState().updateTaskDetails('task-A', { resumeNote: '' });
  await s.flush(); await s.restart(); s.offline(false); await s.flush();
  assert.equal(s.server.get('task-A').resumeNote, ''); assert.equal(s.server.get('task-A').description, 'General task note');
});
test('stopping point disk failure retains prior content and does not send a mutation', async () => {
  const s = await setup(); s.offline(true);
  s.store.setState({ tasks: s.store.getState().tasks.map((t) => t.id === 'task-A' ? { ...t, resumeNote: 'Previous point' } : t) });
  await s.flush(); s.failWrites(true);
  assert.equal(await s.store.getState().updateTaskDetails('task-A', { resumeNote: 'New point' }), false);
  assert.equal(s.store.getState().tasks.find((t) => t.id === 'task-A').resumeNote, 'Previous point');
  assert.equal(s.store.getState().pendingMutations.length, 0); assert.equal(s.requests.length, 0);
});
test('resume note draft guard preserves Vietnamese, normalizes clearing and rejects stale drafts', () => {
  const core = load('src/services/tasks/taskMutations.ts', {});
  const original = { ...task(), resumeNote: 'Previous point' };
  const mutation = core.resumeNoteMutation(original, '  Tiếp tục phần hai\nThêm ví dụ.  ', 'Previous point');
  assert.equal(mutation.update.resumeNote, 'Tiếp tục phần hai\nThêm ví dụ.');
  assert.equal(core.resumeNoteMutation(original, ' \n ', 'Previous point').update.resumeNote, '');
  assert.equal(core.resumeNoteMutation(original, 'Previous point', 'Previous point'), null);
  assert.throws(() => core.resumeNoteMutation(original, 'New point', 'Old point'), core.ResumeNoteChanged);
  assert.throws(() => core.resumeNoteMutation(original, 'x'.repeat(1001), 'Previous point'));
});
test('fresh workspace uses neutral new-account streak defaults', async () => {
  const s = await setup();
  s.store.getState().bindWorkspace('fresh-user');
  const { streak } = s.store.getState();
  assert.equal(streak.currentStreak, 0);
  assert.equal(streak.longestStreak, 0);
  assert.equal(streak.freezeCredits, 1);
  assert.equal(streak.totalXp, 0);
  assert.equal(streak.currentLevel, 1);
  assert.equal(streak.streakState, 'ACTIVE');
});
