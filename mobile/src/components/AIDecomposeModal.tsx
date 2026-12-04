import { useLocale } from '../ui/locale';
import React, { useState, useEffect, useRef } from 'react';
import {
  StyleSheet,
  Text,
  View,
  Modal,
  Keyboard,
  KeyboardAvoidingView,
  TouchableOpacity,
  ScrollView,
  TextInput,
  Platform,
} from 'react-native';
import { ImpactFeedbackStyle, triggerImpact } from '../services/haptics';
import { Task, EnergyLevel, Subtask, AIDecomposeResponse } from '../types';
import { TaskService } from '../services/api';
import { useTaskStore } from '../store/useTaskStore';
import { SafeAreaView } from 'react-native-safe-area-context';
import { ActionButton, ScreenHeader } from '../ui/Controls';
import { OrbitMark } from '../ui/OrbitArtwork';
import { colors } from '../ui/theme';
import { useSettingsStore } from '../store/useSettingsStore';

interface ProposedStep {
  id: string;
  title: string;
  estimatedMinutes: number;
  energyLevel: EnergyLevel;
  isSelected: boolean;
}

interface AIDecomposeModalProps {
  visible: boolean;
  task: Task | null;
  onClose: () => void;
  onApplySubtasks: (taskId: string, subtasks: Subtask[]) => Promise<Task | null>;
  onStartFocus: (taskId: string, step?: Subtask) => Promise<boolean>;
  doingTask: Task | null;
}

export const AIDecomposeModal: React.FC<AIDecomposeModalProps> = ({
  visible,
  task,
  onClose,
  onApplySubtasks,
  onStartFocus,
  doingTask,
}) => {
  const t = useLocale();
  const [steps, setSteps] = useState<ProposedStep[]>([]);
  const [isLoading, setIsLoading] = useState<boolean>(false);
  const [isApplying, setIsApplying] = useState<boolean>(false);
  const [isFallback, setIsFallback] = useState<boolean>(false);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [confirmAction, setConfirmAction] = useState<'save' | 'start' | null>(null);
  const [savedTask, setSavedTask] = useState<Task | null>(null);
  const saving = useRef(false);

  // Tự động gọi API AI decompose khi modal mở ra
  useEffect(() => {
    if (!visible || !task) {
      setSteps([]);
      setIsLoading(false);
      setIsApplying(false);
      setIsFallback(false);
      setSaveError(null);
      setConfirmAction(null);
      setSavedTask(null);
      return;
    }

    let isMounted = true;
    setIsLoading(true);
    setIsFallback(false);
    setSaveError(null);

    const fetchDecomposition = async () => {
      const language = useSettingsStore.getState().language === 'en' ? 'en' : 'vi';
      try {
        const ready = task.id.startsWith('temp-')
          ? await Promise.race([
            useTaskStore.getState().ensureTask(task.id, false),
            new Promise<null>((resolve) => setTimeout(() => resolve(null), 400)),
          ])
          : task;
        if (!isMounted) return;
        const hasPendingEdits = useTaskStore.getState().pendingMutations.some((op) => op.taskId === ready?.id && op.kind === 'UPDATE');
        const response: AIDecomposeResponse | null = ready && !hasPendingEdits
          ? await TaskService.decomposeWithAI(ready.id, language).catch(() => null)
          : null;
        if (!isMounted) return;
        const suggestions = response?.suggestedSubtasks;
        const fallbackStarter = /slide|thuyết trình/i.test(task.title)
          ? t("Mở slide và viết 3 ý chính", "Open the slides and write down three main points")
          : t("Chuẩn bị thứ đầu tiên bạn cần để bắt đầu", "Get the first thing you need to start");
        const source = suggestions?.length ? suggestions.slice(0, 5) : [
          { title: fallbackStarter, estimatedMinutes: 3, energyLevel: 'LOW' as const },
          { title: t("Thực hiện phần đầu tiên của việc này", "Do the first part of the task"), estimatedMinutes: 10, energyLevel: 'LOW' as const },
          { title: t("Xem lại kết quả và ghi việc cần làm tiếp", "Review what you did and write down what comes next"), estimatedMinutes: 5, energyLevel: 'LOW' as const },
        ];
        setSteps(source.map((step, index) => ({
          id: `proposal-${index}`,
          title: step.title,
          estimatedMinutes: Math.min(index === 0 ? 4 : 20, Math.max(1, step.estimatedMinutes)),
          energyLevel: step.energyLevel,
          isSelected: true,
        })));
        setIsFallback(!suggestions?.length || Boolean(response?.isFallback));
      } finally {
        if (isMounted) {
          setIsLoading(false);
        }
      }
    };

    fetchDecomposition();

    return () => {
      isMounted = false;
    };
  }, [visible, task]);

  const toggleSelect = (id: string) => {
    triggerImpact(ImpactFeedbackStyle.Light);
    setSavedTask(null);
    setConfirmAction(null);
    setSaveError(null);
    setSteps((prev) =>
      prev.map((step) =>
        step.id === id ? { ...step, isSelected: !step.isSelected } : step
      )
    );
  };

  const updateTitle = (id: string, newTitle: string) => {
    setSavedTask(null);
    setConfirmAction(null);
    setSaveError(null);
    setSteps((prev) =>
      prev.map((step) => (step.id === id ? { ...step, title: newTitle } : step))
    );
  };

  const selected = steps.filter((step) => step.isSelected);
  const originalStarter = selected.find((step) => step.estimatedMinutes < 5) ?? selected[0];
  const starter = originalStarter?.estimatedMinutes >= 5 ? {
    ...originalStarter,
    title: t(`Làm 4 phút đầu của bước này — ${originalStarter.title.trim()}`, `Do the first 4 minutes of this step — ${originalStarter.title.trim()}`),
    estimatedMinutes: 4,
  } : originalStarter;
  const planned = starter ? [starter, ...selected.filter((step) => step.id !== starter.id)] : [];
  const validation = selected.length === 0 ? t('Chọn ít nhất một bước.', 'Select at least one step.')
    : selected.some((step) => !step.title.trim()) ? t('Điền tên cho bước đã chọn.', 'Name each selected step.')
    : planned.some((step) => step.title.trim().length > 255) ? t('Rút ngắn tên bước đầu tiên.', 'Shorten the first step name.')
    : null;
  const valid = validation === null;
  const blockedBy = doingTask && doingTask.id !== (savedTask?.id ?? task?.id) ? doingTask : null;

  const handleApply = async (action: 'save' | 'start', confirmed = false) => {
    if (!task || !valid || saving.current) return;
    Keyboard.dismiss();
    if (!savedTask && task.subtasks.length > 0 && !confirmed) {
      setConfirmAction(action);
      return;
    }

    saving.current = true;
    setIsApplying(true);
    setConfirmAction(null);
    setSaveError(null);
    try {
      const checklist = planned.map((step, index): Subtask => ({
        id: step.id,
        taskId: task.id,
        title: step.title.trim(),
        estimatedMinutes: step.estimatedMinutes,
        energyLevel: step.energyLevel,
        stepOrder: index + 1,
        isCompleted: false,
      }));
      const saved = savedTask ?? await onApplySubtasks(task.id, checklist);
      if (!saved) {
        setSaveError(t("Chưa lưu được các bước. Nội dung bạn đã chỉnh vẫn ở đây. Bạn có thể thử lại.", "Could not save the steps. Your edits are still here. Try again."));
        return;
      }
      setSavedTask(saved);
      const first = saved.subtasks.find((step) => step.stepOrder === 1);
      if (action === 'start' && (!first || !await onStartFocus(saved.id, first))) {
        setSaveError(t("Đã lưu các bước. Bạn có thể thử bắt đầu lại.", "Steps saved. Try starting again."));
        return;
      }
      onClose();
    } finally {
      saving.current = false;
      setIsApplying(false);
    }
  };

  if (!task) return null;

  const canSubmit = valid && !isApplying && !isLoading;
  return (
    <Modal visible={visible} transparent animationType="none"
      onRequestClose={() => { if (!saving.current) onClose(); }}>
      <KeyboardAvoidingView style={styles.overlay} behavior={Platform.OS === 'ios' ? 'padding' : 'height'}>
        <SafeAreaView style={styles.sheet} edges={['top', 'bottom', 'left', 'right']}>
          <View style={styles.header}>
            <ScreenHeader title={t('Chia việc thành các bước', 'Break down task')}
              onClose={() => { if (!saving.current) onClose(); }} />
            <Text style={styles.muted}>{t('Orbit lọc các định dạng thông tin riêng tư phổ biến trước khi gửi Google. Tránh đưa dữ liệu nhạy cảm vào yêu cầu.', 'Orbit filters common private information formats before sending content to Google. Avoid including sensitive data.')}</Text>
            <Text style={styles.taskName} numberOfLines={3}>{task.title}</Text>
          </View>

          <ScrollView style={styles.scroll} contentContainerStyle={styles.body} keyboardShouldPersistTaps="handled">
            {isLoading ? (
              <>
                <Text style={styles.muted} accessibilityLiveRegion="polite">{t("Đang chia việc…", "Planning your steps…")}</Text>
                {[0, 1, 2].map((item) => <View key={item} style={styles.skeleton} />)}
              </>
            ) : (
              <>
                {starter && !!starter.title.trim() && (
                  <View style={styles.preview}>
                    <View style={styles.previewText}>
                      <Text style={styles.previewLabel}>{t(`Bước đầu tiên · ${starter.estimatedMinutes} phút`, `First step · ${starter.estimatedMinutes} min`)}</Text>
                      <Text style={styles.previewTitle}>{starter.title.trim()}</Text>
                    </View>
                    <OrbitMark size={32} />
                  </View>
                )}
                {isFallback && <Text style={styles.muted}>{t('Gợi ý nhanh', 'Quick suggestions')}</Text>}
                <View style={styles.listHeading}>
                  <Text style={styles.listTitle}>{t('Các bước nhỏ')}</Text>
                  <Text style={styles.muted}>{t(`${selected.length}/${steps.length} đã chọn`, `${selected.length}/${steps.length} selected`)}</Text>
                </View>
                {steps.map((step, index) => (
                  <View key={step.id} style={[styles.step, step.id === starter?.id && styles.starterRow]}>
                    <TouchableOpacity style={styles.checkTarget} onPress={() => toggleSelect(step.id)}
                      disabled={isApplying} accessibilityRole="checkbox"
                      accessibilityState={{ checked: step.isSelected, disabled: isApplying }}
                      accessibilityLabel={t(`Chọn bước · ${step.title}`, `Select step · ${step.title}`)}>
                      <View style={[styles.box, step.isSelected && styles.boxChecked]}>
                        {step.isSelected && <Text style={styles.check}>✓</Text>}
                      </View>
                    </TouchableOpacity>
                    <View style={styles.editor}>
                      <TextInput multiline value={step.title} onChangeText={(value) => updateTitle(step.id, value)}
                        placeholder={t("Tên bước", "Step name")} placeholderTextColor={colors.muted} editable={!isApplying}
                        accessibilityLabel={t(`Sửa bước ${index + 1}`, `Edit step ${index + 1}`)} maxLength={255}
                        style={[styles.input, !step.isSelected && styles.unselected]} />
                      <Text style={styles.stepLabel}>{step.id === starter?.id ? starter.estimatedMinutes : step.estimatedMinutes} {t('phút', 'min')}</Text>
                    </View>
                  </View>
                ))}
              </>
            )}
          </ScrollView>

          <View style={styles.footer}>
            {blockedBy && <Text style={styles.muted} numberOfLines={2}>
              {t(`Đang làm “${blockedBy.title}”`, `In progress: “${blockedBy.title}”`)}
            </Text>}
            {validation && !isLoading && <Text style={styles.feedback} accessibilityLiveRegion="polite">{validation}</Text>}
            {saveError && <Text style={styles.feedback} accessibilityLiveRegion="polite">{saveError}</Text>}
            {confirmAction ? (
              <>
                <Text style={styles.feedback} accessibilityLiveRegion="polite">{t("Thay các bước sẽ đặt lại tiến độ đã tick.", "Replacing these steps will reset checklist progress.")}</Text>
                <ActionButton label={t("Thay các bước", "Replace steps")} onPress={() => void handleApply(confirmAction, true)} />
                <ActionButton label={t("Giữ các bước cũ", "Keep existing steps")} variant="quiet" onPress={() => setConfirmAction(null)} />
              </>
            ) : (
              <>
                {blockedBy && <ActionButton label={t('Tiếp tục việc đang làm')} disabled={isApplying}
                  onPress={async () => { if (await onStartFocus(blockedBy.id)) onClose(); }} />}
                {!blockedBy && <ActionButton label={isApplying ? t("Đang lưu…", "Saving…") : t('Bắt đầu bước này')}
                  disabled={!canSubmit} onPress={() => void handleApply('start')} />}
                <ActionButton label={t("Lưu để làm sau", "Save for later")} variant="quiet" disabled={!canSubmit}
                  onPress={() => void handleApply('save')} />
              </>
            )}
          </View>
        </SafeAreaView>
      </KeyboardAvoidingView>
    </Modal>
  );
};

const styles = StyleSheet.create({
  overlay: { flex: 1, justifyContent: 'flex-end', backgroundColor: colors.scrim },
  sheet: { maxHeight: '96%', backgroundColor: colors.surface, borderTopLeftRadius: 24, borderTopRightRadius: 24 },
  header: { paddingHorizontal: 16, paddingTop: 8, paddingBottom: 8 },
  taskName: { color: colors.text, fontSize: 17, lineHeight: 24, fontWeight: '600' },
  muted: { color: colors.muted, fontSize: 14, lineHeight: 20 },
  scroll: { flexGrow: 0, flexShrink: 1 },
  body: { paddingHorizontal: 16, paddingVertical: 8, gap: 8 },
  preview: { backgroundColor: colors.canvas, padding: 14, borderRadius: 14, borderLeftWidth: 3, borderLeftColor: colors.accent, flexDirection: 'row', alignItems: 'flex-start', gap: 12 },
  previewText: { flex: 1, gap: 6 },
  previewLabel: { color: colors.accent, fontSize: 13, fontWeight: '700', lineHeight: 19 },
  previewTitle: { color: colors.text, fontSize: 17, lineHeight: 24, fontWeight: '700' },
  listHeading: { flexDirection: 'row', justifyContent: 'space-between', flexWrap: 'wrap', gap: 8, marginTop: 4 },
  listTitle: { color: colors.text, fontSize: 15, lineHeight: 21, fontWeight: '700' },
  step: { flexDirection: 'row', alignItems: 'flex-start', gap: 8, borderWidth: 1, borderColor: colors.border,
    borderRadius: 12, paddingVertical: 4, paddingRight: 8 },
  starterRow: { backgroundColor: colors.canvas, borderColor: colors.outline },
  checkTarget: { width: 44, height: 44, alignItems: 'center', justifyContent: 'center' },
  box: { width: 22, height: 22, borderRadius: 5, borderWidth: 1, borderColor: colors.muted, alignItems: 'center', justifyContent: 'center' },
  boxChecked: { backgroundColor: colors.accent, borderColor: colors.accent },
  check: { color: colors.accentInk, fontSize: 14, fontWeight: '700' },
  editor: { flex: 1 },
  input: { minHeight: 44, color: colors.text, fontSize: 15, lineHeight: 21, paddingVertical: 8 },
  unselected: { color: colors.muted, textDecorationLine: 'line-through' },
  stepLabel: { color: colors.muted, fontSize: 13, lineHeight: 18 },
  footer: { borderTopWidth: 1, borderColor: colors.border, paddingHorizontal: 16, paddingVertical: 8, gap: 8 },
  feedback: { color: colors.warning, fontSize: 14, lineHeight: 20 },
  skeleton: { height: 44, borderRadius: 10, backgroundColor: colors.border },
});
