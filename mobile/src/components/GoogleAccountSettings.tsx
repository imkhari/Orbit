import React, { useEffect, useRef, useState } from 'react';
import { Text, View } from 'react-native';
import { authorizeGoogle, CalendarStatus, googleCalendar, googleError } from '../services/google';
import { useTaskStore } from '../store/useTaskStore';
import { ActionButton } from '../ui/Controls';
import { useLocale } from '../ui/locale';
import { colors } from '../ui/theme';

export function GoogleAccountSettings() {
  const t = useLocale();
  const [status, setStatus] = useState<CalendarStatus>();
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const operation = useRef<AbortController | null>(null);

  useEffect(() => {
    const controller = new AbortController();
    googleCalendar.status().then((result) => {
      if (!controller.signal.aborted) setStatus(result);
    }).catch(() => {});
    return () => {
      controller.abort();
      operation.current?.abort();
    };
  }, []);

  const run = async (action: (signal: AbortSignal) => Promise<void>) => {
    if (operation.current) return;
    const controller = new AbortController();
    operation.current = controller;
    setBusy(true);
    setNotice('');
    try {
      await action(controller.signal);
    } catch (error) {
      if (!controller.signal.aborted) setNotice(googleError(error, t));
    } finally {
      operation.current = null;
      if (!controller.signal.aborted) setBusy(false);
    }
  };

  const sync = async (signal: AbortSignal) => {
    const result = await googleCalendar.sync();
    if (signal.aborted) return;
    setStatus(result);
    if (result.connected && !result.requiresReconnect) await useTaskStore.getState().fetchTasks();
  };

  return (
    <View style={{ gap: 8 }}>
      <ActionButton variant="secondary" disabled={busy} label={t('Liên kết đăng nhập Google', 'Link Google sign-in')}
        onPress={() => void run(async (signal) => {
          await authorizeGoogle('link', signal);
          if (!signal.aborted) setNotice(t('Đã liên kết đăng nhập Google.', 'Google sign-in linked.'));
        })} />
      <Text style={{ color: colors.text, fontWeight: '600' }}>Google Calendar</Text>
      <Text style={{ color: colors.muted }}>
        {status?.requiresReconnect ? t('Cần kết nối lại Google Calendar.', 'Reconnect Google Calendar.')
          : status?.connected ? t('Đã kết nối lịch Orbit Tasks.', 'Connected to the Orbit Tasks calendar.')
          : t('Đồng bộ ngày hẹn với lịch riêng Orbit Tasks.', 'Sync deadlines with the separate Orbit Tasks calendar.')}
      </Text>
      {status?.connected && status.lastSyncedAt && <Text style={{ color: colors.muted }}>
        {t('Đồng bộ lần cuối', 'Last synced')} · {new Date(status.lastSyncedAt).toLocaleString()}
      </Text>}
      {status?.connected && !status.requiresReconnect ? (
        <ActionButton variant="secondary" disabled={busy} label={t('Đồng bộ ngay', 'Sync now')}
          onPress={() => void run(sync)} />
      ) : (
        <ActionButton variant="secondary" disabled={busy || status?.available === false}
          label={status?.requiresReconnect ? t('Kết nối lại', 'Reconnect') : t('Kết nối Google Calendar', 'Connect Google Calendar')}
          onPress={() => void run(async (signal) => {
            await authorizeGoogle('calendar', signal);
            const result = await googleCalendar.status();
            if (signal.aborted) return;
            setStatus(result);
            await sync(signal);
          })} />
      )}
      {status?.connected && <ActionButton variant="quiet" disabled={busy} label={t('Ngắt đồng bộ', 'Disconnect sync')}
        onPress={() => void run(async (signal) => {
          const result = await googleCalendar.disconnect();
          if (!signal.aborted) setStatus(result);
        })} />}
      {status?.available === false && <Text style={{ color: colors.muted }}>
        {t('Máy chủ chưa cấu hình Google Calendar.', 'Google Calendar is not configured on the server.')}
      </Text>}
      {!!notice && <Text style={{ color: colors.text }} accessibilityLiveRegion="polite">{notice}</Text>}
      {busy && <Text style={{ color: colors.muted }} accessibilityLiveRegion="polite">
        {t('Đang xử lý. Nếu trình duyệt mở, hãy quay lại Orbit sau khi xong.', 'Working. If a browser opened, return to Orbit when finished.')}
      </Text>}
    </View>
  );
}
