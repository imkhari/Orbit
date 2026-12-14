import React from 'react';
import { StyleSheet, Text, View } from 'react-native';
import { authenticatedFocusOwner, focusOutbox, useFocusSyncState } from '../services/focusOutbox';
import { ActionButton } from '../ui/Controls';
import { useLocale } from '../ui/locale';
import { colors } from '../ui/theme';

export function FocusSyncNotice() {
  const t = useLocale();
  const { entries, storageError, lastSyncedOwner } = useFocusSyncState();
  const owner = authenticatedFocusOwner();
  const pending = entries.filter((entry) => entry.owner === owner);
  if (!owner || (!pending.length && !storageError && lastSyncedOwner !== owner)) return null;
  const blocked = pending.some((entry) => entry.blocked);
  return <View style={styles.row}>
    <Text accessibilityLiveRegion="polite" style={styles.text}>{storageError
      ? t('Chưa lưu được phiên trên máy. Hãy giữ app mở và thử lại.', 'Could not save the session on this device. Keep the app open and try again.')
      : blocked ? t('Có phiên chưa được ghi nhận. Kiểm tra lại ngày giờ thiết bị và công việc liên quan.', 'A session needs attention. Check the device date and related task.')
      : pending.length ? t(`${pending.length} phiên đã lưu trên máy, đang chờ đồng bộ`, `${pending.length} session(s) saved on this device, waiting to sync`)
      : t('Đã đồng bộ phiên tập trung', 'Focus sessions synced')}</Text>
    {pending.length > 0 && <ActionButton variant="quiet" label={t('Thử lại', 'Retry')}
      onPress={() => { if (owner) void focusOutbox.retry(owner).catch(() => undefined); }} />}
  </View>;
}
const styles = StyleSheet.create({ row: { backgroundColor: colors.surface, paddingHorizontal: 16, paddingVertical: 8, gap: 8 },
  text: { color: colors.text, fontSize: 14, lineHeight: 20 } });
