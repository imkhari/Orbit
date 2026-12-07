import { removeWeeklyStepsOwner } from './weeklySteps';
import { removeRefinementOwner } from './tasks/stepRefinement';
import type { PersistOptions } from 'zustand/middleware';
import { useTaskStore } from '../store/useTaskStore';
import { useBoardStore } from '../store/useBoardStore';
import { useFocusStore } from '../store/useFocusStore';
import { waitForTaskCache } from '../store/taskCacheStorage';
import { focusOutbox } from './focusOutbox';

async function persistSnapshot<S, P>(store: { getState(): S; persist: { getOptions(): Partial<PersistOptions<S, P>> } }) {
  const options = store.persist.getOptions();
  if (!options.name || !options.storage || !options.partialize) throw new Error('Missing account cache persistence');
  await options.storage.setItem(options.name, { state: options.partialize(store.getState()), version: options.version ?? 0 });
}

export async function purgeAccountData(owner: string) {
  // Save then remove this workspace. Never switch away from another account that signed in meanwhile.
  if (useTaskStore.getState().workspaceOwner === owner) useTaskStore.getState().bindWorkspace('locked');
  if (useFocusStore.getState().workspaceOwner === owner) useFocusStore.getState().bindWorkspace('locked');
  if (useBoardStore.getState().workspaceOwner === owner) useBoardStore.getState().bindWorkspace('locked');
  useTaskStore.setState((state) => {
    const savedWorkspaces = { ...state.savedWorkspaces }; delete savedWorkspaces[owner]; return { savedWorkspaces };
  });
  useFocusStore.setState((state) => {
    const savedSessions = { ...state.savedSessions }; delete savedSessions[owner]; return { savedSessions };
  });
  // Await durable snapshots, including the task store's serialized storage writer.
  const results = await Promise.allSettled([
    persistSnapshot(useTaskStore), persistSnapshot(useFocusStore), persistSnapshot(useBoardStore), focusOutbox.removeOwner(owner), removeRefinementOwner(owner), removeWeeklyStepsOwner(owner),
  ]);
  await waitForTaskCache();
  if (results.some((result) => result.status === 'rejected')) throw new Error('Local account cleanup needs retry');
}
