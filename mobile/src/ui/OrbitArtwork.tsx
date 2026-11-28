import React from 'react';
import { StyleSheet, View } from 'react-native';
import { colors } from './theme';

export function OrbitMark({ size = 44 }: { size?: number }) {
  const inner = size * 0.67;
  const dot = size * 0.15;
  return (
    <View pointerEvents="none" accessibilityElementsHidden importantForAccessibility="no-hide-descendants"
      style={[styles.mark, { width: size, height: size, borderRadius: size / 2 }]}>
      <View style={[styles.inner, { width: inner, height: inner, borderRadius: inner / 2 }]} />
      <View style={[styles.dot, { width: dot, height: dot, borderRadius: dot / 2, right: 0, top: size * 0.21 }]} />
    </View>
  );
}

export function OrbitBackdrop() {
  return (
    <View pointerEvents="none" accessibilityElementsHidden importantForAccessibility="no-hide-descendants"
      style={styles.backdrop}>
      <View style={styles.outerArc} />
      <View style={styles.innerArc} />
    </View>
  );
}

const styles = StyleSheet.create({
  mark: { flexShrink: 0, alignItems: 'center', justifyContent: 'center', borderWidth: 1, borderColor: colors.outline },
  inner: { borderWidth: 1, borderColor: colors.outline },
  dot: { position: 'absolute', backgroundColor: colors.accent },
  backdrop: { position: 'absolute', top: 0, left: 0, right: 0, height: 270, overflow: 'hidden' },
  outerArc: { position: 'absolute', top: -216, right: -98, width: 470, height: 470, borderRadius: 235,
    borderWidth: 1, borderColor: '#38BDF824', backgroundColor: '#38BDF80A' },
  innerArc: { position: 'absolute', top: -180, right: -62, width: 398, height: 398, borderRadius: 199,
    borderWidth: 1, borderColor: '#38BDF817', backgroundColor: '#38BDF806' },
});
