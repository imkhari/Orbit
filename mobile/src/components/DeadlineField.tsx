import React, { useState } from 'react';
import { Keyboard, Modal, Platform, StyleSheet, Text, View } from 'react-native';
import DateTimePicker, { DateTimePickerAndroid } from '@react-native-community/datetimepicker';
import { SafeAreaView } from 'react-native-safe-area-context';
import { ActionButton, ScreenHeader } from '../ui/Controls';
import { useLocale } from '../ui/locale';
import { colors } from '../ui/theme';

export function DeadlineField({ value, onChange, disabled }: {
  value: string | null;
  onChange: (value: string | null) => void;
  disabled: boolean;
}) {
  const t = useLocale();
  const [selection, setSelection] = useState<Date | null>(null);
  const date = value ? new Date(value) : new Date();
  const choose = () => {
    Keyboard.dismiss();
    if (Platform.OS !== 'android') {
      setSelection(date);
      return;
    }
    const cancel = { label: t('Hủy') };
    DateTimePickerAndroid.open({
      value: date,
      mode: 'date',
      positiveButton: { label: t('Chọn giờ', 'Choose time') },
      negativeButton: cancel,
      onValueChange: (_event, day) => DateTimePickerAndroid.open({
        value: day,
        mode: 'time',
        is24Hour: true,
        positiveButton: { label: t('Áp dụng', 'Apply') },
        negativeButton: cancel,
        onValueChange: (_event, time) => {
          const deadline = new Date(day);
          deadline.setHours(time.getHours(), time.getMinutes(), 0, 0);
          onChange(deadline.toISOString());
        },
      }),
    });
  };

  return (
    <View style={styles.field}>
      <Text style={styles.label}>{t('Ngày hẹn', 'Deadline')}</Text>
      {Platform.OS === 'web' ? React.createElement('input', {
        type: 'datetime-local',
        disabled,
        value: value ? new Date(date.getTime() - date.getTimezoneOffset() * 60000).toISOString().slice(0, 16) : '',
        'aria-label': t('Ngày hẹn theo giờ trên máy', 'Deadline in local time'),
        onChange: (event: { currentTarget: { value: string } }) => {
          const date = new Date(event.currentTarget.value);
          if (!event.currentTarget.value) onChange(null);
          else if (Number.isFinite(date.getTime())) onChange(date.toISOString());
        },
        style: { minHeight: 46, paddingInline: 12, borderRadius: 10, border: `1px solid ${colors.outline}`,
          color: colors.text, backgroundColor: colors.canvas, colorScheme: 'dark', fontSize: 16, boxSizing: 'border-box' },
      }) : (
        <ActionButton variant="secondary" disabled={disabled}
          label={value ? date.toLocaleString(t('vi-VN', 'en-US'), { dateStyle: 'medium', timeStyle: 'short' })
            : t('Chọn ngày và giờ', 'Choose date and time')}
          onPress={choose} />
      )}
      {value && <ActionButton variant="quiet" label={t('Bỏ ngày hẹn', 'Clear deadline')}
        disabled={disabled} onPress={() => onChange(null)} />}
      {Platform.OS === 'ios' && selection && <Modal visible transparent onRequestClose={() => setSelection(null)}>
        <View style={styles.overlay}>
          <SafeAreaView edges={['bottom', 'left', 'right']} style={styles.sheet}>
            <ScreenHeader title={t('Chọn ngày và giờ', 'Choose date and time')} onClose={() => setSelection(null)} />
            <DateTimePicker value={selection} mode="datetime" display="spinner" themeVariant="dark"
              locale={t('vi-VN', 'en-US')} onValueChange={(_event, picked) => setSelection(picked)} />
            <ActionButton label={t('Áp dụng', 'Apply')} onPress={() => {
              const deadline = new Date(selection);
              deadline.setSeconds(0, 0);
              onChange(deadline.toISOString());
              setSelection(null);
            }} />
            <ActionButton label={t('Hủy')} variant="quiet" onPress={() => setSelection(null)} />
          </SafeAreaView>
        </View>
      </Modal>}
    </View>
  );
}

const styles = StyleSheet.create({
  field: { gap: 8 },
  label: { color: colors.muted, fontSize: 14, fontWeight: '600' },
  overlay: { flex: 1, justifyContent: 'flex-end', backgroundColor: 'rgba(2, 6, 23, 0.72)' },
  sheet: { padding: 16, gap: 8, borderTopLeftRadius: 18, borderTopRightRadius: 18, backgroundColor: colors.surface },
});
