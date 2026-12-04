import React, { useState } from 'react';
import { Alert, StyleSheet, Text, View } from 'react-native';
import { useTaskStore } from '../store/useTaskStore';
import { ActionButton } from '../ui/Controls';
import { colors } from '../ui/theme';
import { useLocale } from '../ui/locale';

export function TaskSyncNotice() {
  const t = useLocale();
  const { pendingMutations, tasks, resolveMutation, syncPending } = useTaskStore();
  const [busy, setBusy] = useState(false);
  if (!pendingMutations.length) return null;
  const conflict = pendingMutations.find((operation) => operation.blocked);
  const title = tasks.find((task) => task.id === conflict?.taskId)?.title ?? t('Việc này', 'This task');
  const resolve = async (choice: 'server' | 'local') => {
    if (!conflict || busy) return;
    setBusy(true);
    const ok = await resolveMutation(conflict.taskId, choice);
    setBusy(false);
    if (!ok) useTaskStore.getState().showToast(t('Chưa kết nối được. Thay đổi vẫn được giữ trên máy.', 'Could not connect. Your changes are still saved on this device.'), 'info');
  };
  return <View style={styles.container}>
    <Text style={styles.text} accessibilityLiveRegion="polite">{conflict
      ? t(`“${title}” cần xem lại trước khi đồng bộ. Nội dung trên máy vẫn được giữ.`, `“${title}” needs review before syncing. Your changes are kept on this device.`)
      : t(`${pendingMutations.length} thay đổi đã lưu trên máy, đang chờ đồng bộ`, `${pendingMutations.length} change(s) saved on this device, waiting to sync`)}</Text>
    {conflict ? <View style={styles.actions}>
      <ActionButton variant="secondary" disabled={busy} label={t('Thử lại thay đổi', 'Retry my changes')} onPress={() => void resolve('local')} />
      <ActionButton variant="quiet" disabled={busy} label={t('Dùng bản máy chủ', 'Use server copy')} onPress={() => Alert.alert(
        t('Dùng bản máy chủ?', 'Use server copy?'), t('Các thay đổi đang chờ của việc này sẽ được bỏ sau khi tải bản máy chủ.', 'Pending changes for this task will be discarded after the server copy is loaded.'),
        [{ text: t('Giữ lại', 'Keep changes'), style: 'cancel' }, { text: t('Dùng bản máy chủ', 'Use server copy'), onPress: () => void resolve('server') }])} />
    </View> : <ActionButton variant="quiet" label={t('Đồng bộ lại', 'Retry sync')} onPress={() => void syncPending(true)} />}
  </View>;
}
const styles = StyleSheet.create({ container: { backgroundColor: colors.surface, paddingHorizontal: 16, paddingVertical: 8, gap: 8 },
  text: { color: colors.text, fontSize: 14, lineHeight: 20 }, actions: { flexDirection: 'row', flexWrap: 'wrap', gap: 8 } });
