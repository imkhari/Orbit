import React, { useEffect, useRef, useState } from 'react';
import { KeyboardAvoidingView, Modal, Platform, Pressable, ScrollView, StyleSheet, Text, TextInput, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { isAxiosError } from 'axios';
import { ActionButton, ScreenHeader } from '../ui/Controls';
import { colors } from '../ui/theme';
import { deviceText, useLocale } from '../ui/locale';
import { useSettingsStore } from '../store/useSettingsStore';
import { useAuthStore } from '../store/useAuthStore';
import { useTaskStore } from '../store/useTaskStore';
import { useFocusStore } from '../store/useFocusStore';
import { TaskService } from '../services/api';
import { RefinementClosed, RefinementPendingElsewhere, StepRefinementSession, validRefinedSteps } from '../services/tasks/stepRefinement';
import type { RefinedStep, StepDifficulty, Subtask, Task } from '../types';

function acceptResult(saved: Task, firstSubtaskId: string, oldStepId: string) {
  useTaskStore.setState((state) => ({ tasks: state.tasks.map((item) => item.id === saved.id
    && !state.pendingMutations.some((op) => op.taskId === item.id)
    && (item.syncVersion ?? 0) <= (saved.syncVersion ?? 0)
    ? { ...saved, clientId: item.clientId } : item) }));
  const focus = useFocusStore.getState();
  if (focus.session?.taskId === saved.id && (!focus.session.stepId || focus.session.stepId === oldStepId)
    && saved.subtasks.some((item) => item.id === firstSubtaskId && !item.isCompleted)) {
    focus.pause();
    focus.advance(firstSubtaskId);
  }
}

export function StepRefinementModal({ task, step, onClose }: { task: Task; step: Subtask; onClose: () => void }) {
  const t = useLocale();
  const language = useSettingsStore((state) => state.language);
  const [scope] = useState(() => ({ owner: useTaskStore.getState().workspaceOwner,
    revision: useAuthStore.getState().sessionRevision, taskId: task.id, stepId: step.id }));
  const createSession = (version: number) => new StepRefinementSession(scope.owner ?? 'locked', scope.revision,
    scope.taskId, scope.stepId, version, () => useAuthStore.getState().sessionRevision === scope.revision
      && useTaskStore.getState().workspaceOwner === scope.owner);
  const [session, setSession] = useState(() => createSession(task.syncVersion ?? 0));
  const [stepTitle, setStepTitle] = useState(step.title);
  const [reason, setReason] = useState<StepDifficulty | null>(null);
  const [context, setContext] = useState('');
  const [steps, setSteps] = useState<RefinedStep[]>([]);
  const [fallback, setFallback] = useState(false);
  const [notice, setNotice] = useState('');
  const [loaded, setLoaded] = useState(false);
  const [busy, setBusy] = useState(false);
  const [pending, setPending] = useState(false);
  const [conflict, setConflict] = useState(false);
  const [unavailable, setUnavailable] = useState(false);
  const running = useRef(false);
  const [initialFocus] = useState(() => useFocusStore.getState().session);
  const resetsStepTimer = initialFocus?.taskId === task.id && initialFocus.mode === 'step'
    && !!initialFocus.timer;

  useEffect(() => {
    if (useFocusStore.getState().session?.taskId === task.id) useFocusStore.getState().pause();
  }, [task.id]);
  useEffect(() => {
    let active = true;
    session.activate();
    session.restore().then((command) => {
      if (!active || !session.isCurrent()) return;
      setLoaded(true);
      if (session.recovered) {
        acceptResult(session.recovered.task, session.recovered.firstSubtaskId, session.recovered.oldStepId);
        if (session.recovered.task.id === session.taskId && session.recovered.oldStepId === session.stepId) setUnavailable(true);
        setNotice(deviceText('Yêu cầu trước đã được lưu. Đồng hồ vẫn tạm dừng.', 'The earlier request was saved. The timer remains paused.'));
      }
      if (command) { setSteps(command.steps); setPending(true); }
    }).catch((error) => {
      if (!active || !session.isCurrent()) return;
      setLoaded(true); setUnavailable(!session.command);
      if (session.command) { setSteps(session.command.steps); setPending(true); }
      setNotice(error instanceof RefinementPendingElsewhere
        ? deviceText('Có yêu cầu chưa rõ kết quả ở bước khác. Quay lại bước đó để kiểm tra trước.', 'Another step has an unresolved request. Return to that step and check it first.')
        : deviceText('Chưa đọc được yêu cầu đã lưu. Hãy đóng và thử lại.', 'Could not read the saved request. Close and try again.'));
    });
    return () => { active = false; session.close(); };
  }, [session]);

  const close = () => { session.close(); onClose(); };
  const locallyReady = () => {
    const state = useTaskStore.getState();
    return scope.owner && scope.owner !== 'locked' && !task.id.startsWith('temp-')
      && !state.pendingMutations.some((op) => op.taskId === task.id)
      && !state.pendingDeletes.some((op) => op.task.id === task.id);
  };
  const failure = (error: unknown) => {
    if (error instanceof RefinementClosed || !session.isCurrent()) return;
    const status = isAxiosError(error) ? error.response?.status : undefined;
    setPending(!!session.command);
    if (status === 409 || status === 404) {
      setConflict(true);
      setNotice(t('Bước đã thay đổi. Gợi ý của bạn vẫn ở đây; tải dữ liệu mới rồi xem lại trước khi lưu.', 'The step changed. Your draft is still here; load the latest data and review it before saving.'));
    } else setNotice(session.command
      ? t('Chưa rõ kết quả lưu. Giữ nguyên gợi ý và kiểm tra lại cùng yêu cầu để tránh tạo trùng.', 'The save result is unclear. Check the same request again to avoid duplicates.')
      : t('Chưa thực hiện được. Hãy kiểm tra kết nối rồi thử lại; nội dung vẫn được giữ.', 'Could not complete this. Check your connection and try again; your edits are kept.'));
  };
  const generate = async () => {
    if (!reason || running.current || !locallyReady()) {
      if (!locallyReady()) setNotice(t('Đồng bộ việc và các thay đổi trước khi dùng tính năng này.', 'Sync the task and its changes before using this feature.'));
      return;
    }
    running.current = true; setBusy(true); setNotice('');
    try {
      const proposal = await session.preview(reason, context.trim(), language);
      if (!session.isCurrent()) return;
      const result = proposal.suggestedSubtasks.map(({ title, estimatedMinutes, energyLevel }) => ({ title, estimatedMinutes, energyLevel }));
      if (!validRefinedSteps(result)) throw new Error('Invalid proposal');
      setSteps(result); setFallback(!!proposal.isFallback);
    } catch (error) { failure(error); }
    finally { running.current = false; if (session.isCurrent()) setBusy(false); }
  };
  const apply = async () => {
    if (running.current) return;
    if (!locallyReady()) { setNotice(t('Đồng bộ các thay đổi trước khi tiếp tục.', 'Sync pending changes before continuing.')); return; }
    running.current = true; setBusy(true); setNotice('');
    try {
      const result = await session.apply(steps);
      if (!session.isCurrent()) return;
      acceptResult(result.task, result.firstSubtaskId, step.id);
      useTaskStore.getState().showToast(t('Đã thay bằng các bước nhỏ hơn.', 'Smaller steps saved.'), 'success');
      close();
    } catch (error) { failure(error); }
    finally { running.current = false; if (session.isCurrent()) setBusy(false); }
  };
  const reload = async () => {
    if (running.current) return;
    running.current = true; setBusy(true);
    try {
      const latest = await TaskService.getTask(task.id);
      if (!session.isCurrent()) return;
      const target = latest.subtasks.find((item) => item.id === step.id && !item.isCompleted);
      if (!target || latest.status === 'DONE') {
        setUnavailable(true);
        setNotice(t('Bước này không còn chờ làm. Bạn có thể giữ lại nội dung gợi ý trước khi đóng.', 'This step is no longer pending. You can keep the draft text before closing.'));
        return;
      }
      setBusy(false);
      session.close();
      setSession(createSession(latest.syncVersion ?? 0));
      setStepTitle(target.title);
      setConflict(false); setPending(false);
      setNotice(t(`Nội dung hiện tại: ${target.title}. Hãy xem lại gợi ý trước khi áp dụng.`, `Current step: ${target.title}. Review your draft before applying.`));
    } catch (error) { failure(error); }
    finally { running.current = false; if (session.isCurrent()) setBusy(false); }
  };
  const reasons: { id: StepDifficulty; label: string }[] = [
    { id: 'TOO_BIG', label: t('Bước này còn quá lớn', 'This step is too big') },
    { id: 'UNCLEAR', label: t('Chưa rõ phải làm gì', 'I’m not sure what to do') },
    { id: 'MISSING_RESOURCE', label: t('Chưa có thứ cần thiết', 'I’m missing something') },
  ];
  return <Modal visible animationType="none" onRequestClose={close}>
    <SafeAreaView style={styles.screen}>
      <KeyboardAvoidingView style={styles.screen} enabled={Platform.OS === 'ios'} behavior="padding">
        <View style={styles.header}><ScreenHeader title={t('Bước này vẫn khó', 'Make this step easier')} onClose={close} /></View>
        <ScrollView keyboardShouldPersistTaps="handled" contentContainerStyle={styles.content}>
          <Text style={styles.title}>{stepTitle}</Text>
          <Text style={styles.muted}>{t('Điều gì đang khiến bạn khó bắt đầu?', 'What is making it hard to start?')}</Text>
          {reasons.map(({ id, label }) => <Pressable key={id} style={[styles.reason, reason === id && styles.selected]}
            disabled={busy || pending || unavailable} accessibilityRole="radio" accessibilityState={{ checked: reason === id, disabled: busy || pending || unavailable }}
            accessibilityLabel={label} onPress={() => { setReason(id); setSteps([]); }}><Text style={styles.label}>{label}</Text></Pressable>)}
          <TextInput style={styles.input} multiline value={context} onChangeText={(value) => { setContext(value); setSteps([]); }}
            maxLength={1000} editable={!busy && !pending && !unavailable} placeholder={t('Thêm ngữ cảnh nếu bạn muốn', 'Add context if you like')}
            placeholderTextColor={colors.muted} accessibilityLabel={t('Ngữ cảnh bổ sung', 'Additional context')} />
          {!pending && <ActionButton variant="secondary" label={busy ? t('Đang xử lý…', 'Working…') : t('Gợi ý bước dễ hơn', 'Suggest easier steps')}
            disabled={!loaded || !reason || busy || conflict || unavailable} onPress={() => void generate()} />}
          {steps.length > 0 && <View style={styles.panel}>
            <Text style={styles.label}>{pending ? t('Yêu cầu đang chờ kiểm tra', 'Request awaiting confirmation') : fallback ? t('Gợi ý nhanh', 'Quick suggestions') : t('Gợi ý từ Gemini', 'Gemini suggestions')}</Text>
            <Text style={styles.muted}>{t('Kiểm tra các bước vẫn bao phủ mục tiêu ban đầu trước khi lưu.', 'Check these steps still cover the original outcome before saving.')}</Text>
            {steps.map((item, index) => <View key={index} style={styles.field}>
              <TextInput multiline style={styles.input} value={item.title} maxLength={255} editable={!busy && !pending && !unavailable}
                accessibilityLabel={t(`Sửa bước ${index + 1}`, `Edit step ${index + 1}`)} onChangeText={(title) => setSteps((current) => current.map((s, i) => i === index ? { ...s, title } : s))} />
              <Text style={styles.muted}>{t(`${item.estimatedMinutes} phút`, `${item.estimatedMinutes} min`)}</Text>
            </View>)}
            {!validRefinedSteps(steps) && <Text style={styles.notice}>{t('Điền tên cho mọi bước trước khi lưu.', 'Name every step before saving.')}</Text>}
          </View>}
          {initialFocus?.taskId === task.id && <Text style={styles.muted}>{t('Đồng hồ đang tạm dừng. Bạn tự chọn tiếp tục sau khi quay lại.', 'The timer is paused. Choose when to resume after returning.')}</Text>}
          {resetsStepTimer && <Text style={styles.notice}>{t('Khi áp dụng, đồng hồ của bước cũ sẽ được đặt lại cho bước mới; thời gian đó không được tính thành phiên hoàn thành.', 'Applying resets the old step timer for the new step; that time will not count as a completed session.')}</Text>}
          {!!notice && <Text style={styles.notice} accessibilityLiveRegion="polite">{notice}</Text>}
          {conflict && !unavailable && <ActionButton variant="secondary" label={t('Tải dữ liệu mới', 'Load latest data')} disabled={busy} onPress={() => void reload()} />}
          {steps.length > 0 && <ActionButton label={pending ? t('Kiểm tra lại yêu cầu lưu', 'Check save request again') : t('Dùng các bước này', 'Use these steps')}
            disabled={!loaded || busy || conflict || unavailable || !validRefinedSteps(steps)} onPress={() => void apply()} />}
          <ActionButton variant="quiet" label={unavailable ? t('Đóng', 'Close') : t('Giữ bước hiện tại', 'Keep current step')} onPress={close} />
        </ScrollView>
      </KeyboardAvoidingView>
    </SafeAreaView>
  </Modal>;
}
const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.canvas }, header: { paddingHorizontal: 16, paddingTop: 8 },
  content: { padding: 16, paddingBottom: 32, gap: 12 }, title: { color: colors.text, fontSize: 22, lineHeight: 29, fontWeight: '700' },
  label: { color: colors.text, fontSize: 15, lineHeight: 22, fontWeight: '600' }, muted: { color: colors.muted, fontSize: 14, lineHeight: 21 },
  reason: { minHeight: 44, minWidth: 44, padding: 12, borderWidth: 1, borderColor: colors.outline, borderRadius: 12 },
  selected: { borderColor: colors.accent, backgroundColor: colors.surface },
  input: { minHeight: 48, padding: 12, fontSize: 16, color: colors.text, borderWidth: 1, borderColor: colors.outline, borderRadius: 12, textAlignVertical: 'top' },
  panel: { gap: 12, padding: 12, backgroundColor: colors.surface, borderRadius: 14 }, field: { gap: 6 },
  notice: { color: colors.warning, fontSize: 14, lineHeight: 21 },
});
