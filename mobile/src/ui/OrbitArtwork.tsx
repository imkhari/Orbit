import React from 'react';
import { LinearGradient } from 'expo-linear-gradient';
import { StyleSheet, View } from 'react-native';
import { colors } from './theme';

const decorations = {
  accessible: false,
  accessibilityElementsHidden: true,
  importantForAccessibility: 'no-hide-descendants' as const,
  pointerEvents: 'none' as const,
};

export function OrbitMark({ size = 44, backdrop = false }: { size?: number; backdrop?: boolean }) {
  const inner = size * 0.67;
  const dot = backdrop ? 7 : size * 0.15;
  const ringColor = backdrop ? '#579ACB66' : colors.outline;
  return (
    <View {...decorations}
      style={[styles.mark, { width: size, height: size, borderRadius: size / 2, borderColor: ringColor }]}>
      <View style={{ width: inner, height: inner, borderRadius: inner / 2, borderWidth: 1, borderColor: ringColor }} />
      <View style={[styles.dot, { width: dot, height: dot, borderRadius: dot / 2,
        right: size * (backdrop ? 0.77 : 0), top: size * (backdrop ? 0.9 : 0.21) - (backdrop ? dot / 2 : 0) }]} />
    </View>
  );
}

const backdrops = {
  main: { height: 252, size: 276, top: -148, right: -53, color: '#1C3652', middle: '#152840', opacity: 0.94 },
  entry: { height: 188, size: 214, top: -101, right: -47, color: '#1C3652', middle: '#162C46', opacity: 0.98 },
  subtle: { height: 126, size: 204, top: -125, right: -54, color: '#192D46', middle: '#142036', opacity: 0.69 },
};

export function OrbitBackdrop({ variant = 'main' }: { variant?: keyof typeof backdrops }) {
  const { height, size, top, right, color, middle, opacity } = backdrops[variant];
  return (
    <View {...decorations} style={[styles.backdrop, { height }]}>
      <LinearGradient colors={[color, middle, colors.canvas]} locations={[0, 0.46, 1]}
        start={{ x: 1, y: 0 }} end={{ x: 1, y: 1 }} style={StyleSheet.absoluteFill} />
      <View style={[styles.orbit, { top, right, opacity }]}>
        <OrbitMark size={size} backdrop />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  mark: { flexShrink: 0, alignItems: 'center', justifyContent: 'center', borderWidth: 1 },
  dot: { position: 'absolute', backgroundColor: colors.accent },
  backdrop: { position: 'absolute', top: 0, left: 0, right: 0, overflow: 'hidden' },
  orbit: { position: 'absolute' },
});
