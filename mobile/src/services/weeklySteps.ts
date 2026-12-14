import AsyncStorage from '@react-native-async-storage/async-storage';
import { apiClient } from './api';
import type { ApiResponse, WeeklyStepsResponse } from '../types';

export interface WeeklyStepsSnapshot {
  owner: string;
  fetchedAt: number;
  data: WeeklyStepsResponse;
}
let writes: Promise<unknown> = Promise.resolve();
const serial = <T>(operation: () => Promise<T>) => {
  const next = writes.catch(() => undefined).then(operation); writes = next; return next;
};
const key = (owner: string) => `orbit-weekly-steps:${owner}`;
export const removeWeeklyStepsOwner = (owner: string) => serial(() => AsyncStorage.removeItem(key(owner)));

/** Calendar arithmetic, not a fixed 7*24h duration: local weeks can cross DST. */
export function localWeekStart(timeZone: string, now = Date.now()) {
  const parts = new Intl.DateTimeFormat('en-US', { timeZone, year: 'numeric', month: '2-digit', day: '2-digit' }).formatToParts(now);
  const value = (name: string) => Number(parts.find((part) => part.type === name)?.value);
  const day = new Date(Date.UTC(value('year'), value('month') - 1, value('day')));
  day.setUTCDate(day.getUTCDate() - (day.getUTCDay() + 6) % 7);
  return day.toISOString().slice(0, 10);
}
export function matchesWeek(snapshot: WeeklyStepsSnapshot | null, owner: string, timeZone: string, now = Date.now()) {
  if (!snapshot?.data) return false;
  const sunday = new Date(`${localWeekStart(timeZone, now)}T12:00:00Z`);
  sunday.setUTCDate(sunday.getUTCDate() + 6);
  return snapshot.data.weekEnd === sunday.toISOString().slice(0, 10) && snapshot.owner === owner && snapshot.data.timeZone === timeZone
    && snapshot.data.weekStart === localWeekStart(timeZone, now)
    && Number.isSafeInteger(snapshot.data.completedSteps) && snapshot.data.completedSteps >= 0;
}
export class WeeklyStepsClosed extends Error {}

export class WeeklyStepsSession {
  private active = true;
  private sequence = 0;
  private controller: AbortController | null = null;
  constructor(readonly owner: string, readonly timeZone: string, readonly revision: number,
    private current: () => boolean) {}
  isCurrent() { return this.active && this.current(); }
  close() { this.active = false; this.sequence++; this.controller?.abort(); }
  async load(): Promise<WeeklyStepsSnapshot | null> {
    const sequence = this.sequence;
    const raw = await serial(() => AsyncStorage.getItem(key(this.owner)));
    if (!this.isCurrent() || sequence !== this.sequence) throw new WeeklyStepsClosed();
    try {
      const snapshot: WeeklyStepsSnapshot | null = raw ? JSON.parse(raw) : null;
      return matchesWeek(snapshot, this.owner, this.timeZone) ? snapshot : null;
    } catch { return null; }
  }
  async refresh(): Promise<{ snapshot: WeeklyStepsSnapshot; cached: boolean }> {
    const sequence = ++this.sequence;
    this.controller?.abort(); this.controller = new AbortController();
    const current = () => this.isCurrent() && sequence === this.sequence;
    if (!current()) throw new WeeklyStepsClosed();
    const config = { headers: { 'X-Timezone-Offset': this.timeZone }, signal: this.controller.signal, orbitRevision: this.revision };
    const response = await apiClient.get<ApiResponse<WeeklyStepsResponse>>('/users/me/progress/weekly-steps', config);
    const snapshot: WeeklyStepsSnapshot = { owner: this.owner, fetchedAt: Date.now(), data: response.data.data };
    if (!current()) throw new WeeklyStepsClosed();
    if (!matchesWeek(snapshot, this.owner, this.timeZone)) throw new Error('Weekly response does not match current week');
    let cached = true;
    try {
      await serial(async () => {
        if (!current()) throw new WeeklyStepsClosed();
        await AsyncStorage.setItem(key(this.owner), JSON.stringify(snapshot));
      });
    } catch (error) {
      if (error instanceof WeeklyStepsClosed) throw error;
      cached = false;
    }
    if (!current()) throw new WeeklyStepsClosed();
    return { snapshot, cached };
  }
}
