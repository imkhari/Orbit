import { Platform } from 'react-native';
import * as Haptics from 'expo-haptics';
import { useSettingsStore } from '../store/useSettingsStore';

export { ImpactFeedbackStyle, NotificationFeedbackType } from 'expo-haptics';

const isEnabled = () => Platform.OS !== 'web' && useSettingsStore.getState().hapticFeedbackEnabled;

export function triggerImpact(style: Haptics.ImpactFeedbackStyle): void {
  if (!isEnabled()) return;
  void Haptics.impactAsync(style).catch(() => undefined);
}

export function triggerNotification(type: Haptics.NotificationFeedbackType): void {
  if (!isEnabled()) return;
  void Haptics.notificationAsync(type).catch(() => undefined);
}
