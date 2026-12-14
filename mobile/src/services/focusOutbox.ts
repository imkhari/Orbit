import AsyncStorage from '@react-native-async-storage/async-storage';
import { isAxiosError, isCancel } from 'axios';
import { create } from 'zustand';
import { apiClient, API_BASE_URL } from './api';
import { useFocusStore, FocusTimerState } from '../store/useFocusStore';
import { useTaskStore } from '../store/useTaskStore';
import { useAuthStore } from '../store/useAuthStore';
import { FocusOutbox, PendingFocus } from './focus/FocusOutbox';

export const useFocusSyncState = create<{ entries: PendingFocus[]; storageError: boolean; lastSyncedOwner: string | null }>(() => ({
  entries: [], storageError: false, lastSyncedOwner: null,
}));
export const authenticatedFocusOwner = () => {
  const state = useAuthStore.getState();
  return state.isAuthenticated && state.user ? `${API_BASE_URL}#${state.user.id}` : null;
};
export const focusOutbox = new FocusOutbox({
  read: () => AsyncStorage.getItem('orbit-focus-outbox-v1'),
  write: async (value) => {
    try { await AsyncStorage.setItem('orbit-focus-outbox-v1', value); useFocusSyncState.setState({ storageError: false }); }
    catch (error) { useFocusSyncState.setState({ storageError: true }); throw error; }
  },
  currentOwner: authenticatedFocusOwner,
  changed: (entries) => useFocusSyncState.setState({ entries, storageError: false }),
  retryable: (error) => isCancel(error) || !isAxiosError(error) || !error.response
    || [401, 408, 409, 425, 429].includes(error.response.status) || error.response.status >= 500,
  send: async (entry) => {
    if (authenticatedFocusOwner() !== entry.owner) throw new Error('Account changed');
    await apiClient.post('/focus/sessions', entry.payload, { headers: { 'Idempotency-Key': entry.payload.clientSessionKey } });
    if (authenticatedFocusOwner() === entry.owner) {
      useFocusSyncState.setState({ lastSyncedOwner: entry.owner });
      void useTaskStore.getState().fetchStreak();
    }
  },
});
export const queueFocusCompletion = async (owner: string, taskId: string, timer: FocusTimerState) => {
  if (!timer.sessionKey) throw new Error('Missing focus session key');
  const end = timer.endsAt ?? Date.now();
  await focusOutbox.enqueue(owner, {
    taskId, durationMinutes: timer.minutes, isCompleted: true, clientSessionKey: timer.sessionKey,
    startedAt: new Date(timer.startedAt ?? end - timer.minutes * 60000).toISOString(),
    completedAt: new Date(end).toISOString(),
    timezone: Intl.DateTimeFormat().resolvedOptions().timeZone || 'Asia/Ho_Chi_Minh',
  });
};

export const syncFocusOutbox = async () => {
  try {
    const owner = authenticatedFocusOwner();
    const focus = useFocusStore.getState();
    const session = focus.session;
    const timer = session?.timer;
    // Recover a timer that expired while the process was closed, even when Today opens first.
    if (owner && focus.workspaceOwner === owner && session?.mode === 'pomodoro'
        && timer?.endsAt != null && timer.endsAt <= Date.now()) {
      await queueFocusCompletion(owner, session.taskId, timer);
      const current = useFocusStore.getState();
      if (authenticatedFocusOwner() === owner && current.workspaceOwner === owner && current.session?.timer === timer) {
        current.setTimer({ ...timer, remainingSeconds: 0, endsAt: null });
      }
    }
    await focusOutbox.flush();
  } catch { useFocusSyncState.setState({ storageError: true }); }
};
