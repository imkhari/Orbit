import React, { useEffect, useState } from 'react';
import { AppState, StyleSheet, Text, View } from 'react-native';
import { useAuthStore } from '../store/useAuthStore';
import { useTaskStore } from '../store/useTaskStore';
import { API_BASE_URL } from '../services/api';
import { localWeekStart, matchesWeek, WeeklyStepsClosed, WeeklyStepsSession, type WeeklyStepsSnapshot } from '../services/weeklySteps';
import { useLocale } from '../ui/locale';
import { ActionButton } from '../ui/Controls';
import { OrbitMark } from '../ui/OrbitArtwork';
import { colors } from '../ui/theme';
import type { Task } from '../types';

export function WeeklyStepsCard({ tasks }: { tasks: Task[] }) {
  const t = useLocale();
  const revision = useAuthStore((state) => state.sessionRevision);
  const signedIn = useAuthStore((state) => state.isAuthenticated);
  const userId = useAuthStore((state) => state.user?.id);
  const workspaceOwner = useTaskStore((state) => state.workspaceOwner);
  const owner = userId && workspaceOwner === `${API_BASE_URL}#${userId}` ? workspaceOwner : null;
  const queued = useTaskStore((state) => state.pendingMutations.length + state.pendingDeletes.length)
    + tasks.filter((task) => task.id.startsWith('temp-')).length;
  const [snapshot, setSnapshot] = useState<WeeklyStepsSnapshot | null>(null);
  const [status, setStatus] = useState<'loading' | 'fresh' | 'offline' | 'memory'>('loading');
  const [retry, setRetry] = useState(0);
  const [now, setNow] = useState(Date.now);
  const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC';
  const week = localWeekStart(timeZone, now);
  // Server versions and optimistic completion changes refresh the count, never infer its value.
  const signature = tasks.map((task) => `${task.id}:${task.syncVersion}:${task.subtasks.map((step) => `${step.id}:${step.isCompleted}:${step.completedAt}`).join(',')}`).join('|');
  useEffect(() => {
    const clock = setInterval(() => { if (AppState.currentState === 'active') setNow(Date.now()); }, 60000);
    return () => clearInterval(clock);
  }, []);
  useEffect(() => {
    if (!signedIn || !owner || owner === 'locked') return;
    const session = new WeeklyStepsSession(owner, timeZone, revision, () =>
      useAuthStore.getState().isAuthenticated && useAuthStore.getState().sessionRevision === revision
      && useTaskStore.getState().workspaceOwner === owner && useAuthStore.getState().user?.id === userId);
    const refresh = async () => {
      try {
        const result = await session.refresh();
        if (session.isCurrent()) { setSnapshot(result.snapshot); setStatus(result.cached ? 'fresh' : 'memory'); }
      } catch (error) {
        if (!(error instanceof WeeklyStepsClosed) && session.isCurrent()) setStatus('offline');
      }
    };
    void session.load().then((saved) => {
      if (session.isCurrent()) { if (saved) setSnapshot(saved); setStatus('loading'); }
    }).catch(() => undefined).finally(() => { if (session.isCurrent()) void refresh(); });
    const foreground = AppState.addEventListener('change', (state) => {
      if (state === 'active') { setNow(Date.now()); void refresh(); }
    });
    return () => { foreground.remove(); session.close(); };
  }, [owner, userId, signedIn, revision, timeZone, week, signature, queued, retry]);
  if (!signedIn || !owner || owner === 'locked') return null;
  const data = matchesWeek(snapshot, owner, timeZone, now) ? snapshot?.data : null;
  const date = (value: string) => new Date(`${value}T12:00:00Z`).toLocaleDateString(t('vi-VN', 'en-US'),
    { timeZone: 'UTC', day: 'numeric', month: 'numeric' });
  return <View style={styles.card}>
    <View style={styles.heading}>
      <Text style={styles.label}>{t('Tuần này của bạn', 'Your week')}</Text><OrbitMark size={28} />
    </View>
    {data ? <>
      <Text style={styles.total} accessibilityLiveRegion="polite">
        {t(`${data.completedSteps} bước nhỏ đã xong`, `${data.completedSteps} small ${data.completedSteps === 1 ? 'step' : 'steps'} completed`)}
      </Text>
      <Text style={styles.muted}>{date(data.weekStart)} – {date(data.weekEnd)}</Text>
      {data.completedSteps === 0 && <Text style={styles.muted}>{t('Chưa có bước hoàn thành nào được ghi nhận trong tuần này.', 'No completed steps recorded this week yet.')}</Text>}
    </> : <Text style={styles.muted}>{status === 'offline'
      ? t('Chưa tải được tiến bộ tuần này.', 'Could not load this week’s progress.')
      : t('Đang tải tiến bộ tuần này…', 'Loading this week’s progress…')}</Text>}
    {status === 'loading' && data && <Text style={styles.muted}>{t('Số liệu đã lưu · Đang cập nhật…', 'Saved figures · Updating…')}</Text>}
    {status === 'offline' && data && <Text style={styles.notice}>{t('Chưa cập nhật được. Đây là số liệu đã lưu.', 'Could not update. Showing saved figures.')}</Text>}
    {status === 'offline' && <ActionButton variant="quiet" label={t('Thử lại', 'Try again')} onPress={() => setRetry((value) => value + 1)} />}
    {status === 'memory' && <Text style={styles.notice}>{t('Số liệu mới chưa lưu được trên máy.', 'New figures could not be saved on this device.')}</Text>}
    {queued > 0 && <Text style={styles.notice}>{t('Một số thay đổi đang chờ đồng bộ; số liệu trên là phần đã ghi nhận ở máy chủ.', 'Some changes are waiting to sync; figures show what the server has recorded.')}</Text>}
    <Text style={styles.explanation}>{t('Tính các bước hiện đang hoàn thành trong tuần, trên tất cả bảng. Bỏ tick hoặc xóa bước sẽ điều chỉnh số liệu.', 'Counts currently completed steps this week across all boards. Unchecking or deleting a step adjusts the count.')}</Text>
  </View>;
}
const styles = StyleSheet.create({
  card: { padding: 16, borderRadius: 16, borderWidth: 1, borderColor: colors.border, backgroundColor: colors.surface, gap: 8, marginBottom: 16 },
  heading: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 8 },
  label: { flex: 1, color: colors.accent, fontSize: 14, fontWeight: '600' },
  total: { color: colors.text, fontSize: 22, lineHeight: 29, fontWeight: '700' },
  muted: { color: colors.muted, fontSize: 14, lineHeight: 21 },
  explanation: { color: colors.muted, fontSize: 12, lineHeight: 18 },
  notice: { color: colors.warning, fontSize: 13, lineHeight: 19 },
});
