import React, { useRef, useState } from 'react';
import { Alert, KeyboardAvoidingView, Modal, Platform, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { ActionButton, ScreenHeader } from '../ui/Controls';
import { colors } from '../ui/theme';
import { useLocale } from '../ui/locale';
import { useAuthStore } from '../store/useAuthStore';
import { useTaskStore } from '../store/useTaskStore';
import { ResumeNoteChanged, resumeNoteMutation } from '../services/tasks/taskMutations';
import type { Task } from '../types';

export function ResumeNotePreview({ note, compact = false }: { note?: string | null; compact?: boolean }) {
  const t = useLocale();
  if (!note?.trim()) return null;
  return <View style={styles.preview}>
    <Text style={styles.label}>{t('Lần tới bắt đầu từ…', 'Next time, start with…')}</Text>
    <Text style={styles.note} numberOfLines={compact ? 2 : undefined}>{note}</Text>
  </View>;
}

export function ResumeNoteEditor({ task, onClose }: { task: Task; onClose: () => void }) {
  const t = useLocale();
  const [scope] = useState(() => ({ revision: useAuthStore.getState().sessionRevision,
    owner: useTaskStore.getState().workspaceOwner, taskId: task.id }));
  const [baseNote, setBaseNote] = useState(task.resumeNote ?? '');
  const [draft, setDraft] = useState(task.resumeNote ?? '');
  const [busy, setBusy] = useState(false);
  const [failure, setFailure] = useState<'storage' | 'changed' | null>(null);
  const running = useRef(false);
  const mounted = useRef(true);
  React.useEffect(() => { mounted.current = true; return () => { mounted.current = false; }; }, []);
  const current = () => mounted.current && useAuthStore.getState().sessionRevision === scope.revision
    && useTaskStore.getState().workspaceOwner === scope.owner;
  const close = () => { if (!running.current) { mounted.current = false; onClose(); } };
  const save = async (value = draft) => {
    if (running.current || !current()) return;
    running.current = true; setBusy(true); setFailure(null);
    try {
      const saved = await useTaskStore.getState().queueMutation(scope.taskId,
        (latest) => resumeNoteMutation(latest, value, baseNote));
      if (!current()) return;
      if (!saved) { setFailure('storage'); return; }
      useTaskStore.getState().showToast(value.trim() ? t('Đã ghi điểm dừng.', 'Stopping point saved.')
        : t('Đã xóa điểm dừng.', 'Stopping point cleared.'), 'success');
      mounted.current = false; onClose();
    } catch (error) { if (current()) setFailure(error instanceof ResumeNoteChanged ? 'changed' : 'storage'); }
    finally { running.current = false; if (current()) setBusy(false); }
  };
  const reload = () => {
    const note = useTaskStore.getState().tasks.find((item) => item.id === scope.taskId || item.clientId === scope.taskId)?.resumeNote ?? '';
    setBaseNote(note); setDraft(note); setFailure(null);
  };
  return <Modal visible animationType="none" onRequestClose={close}>
    <SafeAreaView style={styles.screen}>
      <KeyboardAvoidingView style={styles.screen} enabled={Platform.OS === 'ios'} behavior="padding">
        <View style={styles.header}><ScreenHeader title={t('Ghi điểm dừng', 'Leave a stopping point')} onClose={close} /></View>
        <ScrollView keyboardShouldPersistTaps="handled" contentContainerStyle={styles.content}>
          <Text style={styles.task}>{task.title}</Text>
          <Text style={styles.label}>{t('Lần tới bắt đầu từ…', 'Next time, start with…')}</Text>
          <Text style={styles.muted}>{t('Một câu để bạn dễ tiếp tục. Không cần ghi mỗi lần tạm dừng.', 'A sentence to help you pick up where you left off. Optional whenever you pause.')}</Text>
          <TextInput multiline style={styles.input} value={draft} onChangeText={(value) => { setDraft(value); if (failure === 'storage') setFailure(null); }}
            maxLength={1000} editable={!busy} accessibilityLabel={t('Nội dung điểm dừng', 'Stopping point note')}
            placeholder={t('Ví dụ: Đã viết xong ý 1. Lần tới thêm ví dụ cho ý 2.', 'Example: Point one is done. Next, add an example for point two.')}
            placeholderTextColor={colors.muted} />
          <Text style={styles.muted}>{draft.length}/1000</Text>
          <Text style={styles.muted}>{t('Lưu trên thiết bị trước, tự đồng bộ khi kết nối được. Không thay đổi đồng hồ hay tiến độ bước.', 'Saved on this device first, then synced when connected. Your timer and checklist are unchanged.')}</Text>
          {failure && <Text style={styles.warning} accessibilityLiveRegion="polite">{failure === 'changed'
            ? t('Điểm dừng đã thay đổi ở nơi khác. Nội dung bạn đang gõ vẫn còn; hãy xem lại trước khi lưu.', 'The stopping point changed elsewhere. Your draft is still here; review it before saving.')
            : t('Chưa lưu được trên thiết bị. Nội dung vẫn ở đây để bạn thử lại.', 'Could not save on this device. Your draft is still here to try again.')}</Text>}
          {failure === 'changed' && <ActionButton variant="secondary" label={t('Nạp điểm dừng mới', 'Load latest stopping point')}
            disabled={busy} onPress={() => Alert.alert(t('Thay bản đang nhập?', 'Replace your draft?'),
              t('Nội dung đang gõ sẽ được thay bằng điểm dừng mới nhất trên máy.', 'Your draft will be replaced by the latest stopping point on this device.'),
              [{ text: t('Hủy'), style: 'cancel' }, { text: t('Nạp lại', 'Reload'), onPress: reload }])} />}
          <ActionButton label={busy ? t('Đang lưu…', 'Saving…') : t('Lưu điểm dừng', 'Save stopping point')}
            disabled={busy || draft.trim().length > 1000 || failure === 'changed'} onPress={() => void save()} />
          {!!baseNote && <ActionButton variant="quiet" label={t('Xóa điểm dừng', 'Clear stopping point')} disabled={busy || failure === 'changed'}
            onPress={() => Alert.alert(t('Xóa điểm dừng?', 'Clear stopping point?'), t('Các bước và ghi chú công việc vẫn được giữ.', 'Your checklist and task notes stay saved.'),
              [{ text: t('Hủy'), style: 'cancel' }, { text: t('Xóa', 'Clear'), onPress: () => void save('') }])} />}
          <ActionButton variant="quiet" label={t('Hủy')} disabled={busy} onPress={close} />
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  </Modal>;
}
const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.canvas }, header: { paddingHorizontal: 16, paddingTop: 8 },
  content: { padding: 16, paddingBottom: 32, gap: 12 }, task: { color: colors.text, fontSize: 20, lineHeight: 27, fontWeight: '700' },
  label: { color: colors.accent, fontSize: 14, lineHeight: 21, fontWeight: '600' },
  muted: { color: colors.muted, fontSize: 14, lineHeight: 21 },
  input: { minHeight: 140, borderWidth: 1, borderColor: colors.outline, borderRadius: 12, padding: 12, fontSize: 16,
    color: colors.text, backgroundColor: colors.surface, textAlignVertical: 'top' },
  preview: { borderLeftWidth: 2, borderLeftColor: colors.accent, paddingLeft: 12, paddingVertical: 6, gap: 6 },
  note: { color: colors.text, fontSize: 15, lineHeight: 22 }, warning: { color: colors.warning, fontSize: 14, lineHeight: 21 },
});
