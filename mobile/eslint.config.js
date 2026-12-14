const { defineConfig } = require('eslint/config');
const { fixupConfigRules } = require('@eslint/compat');
const expo = require('eslint-config-expo/flat');
module.exports = defineConfig([
  ...fixupConfigRules(expo),
  // Compiler adoption diagnostics are advisory for the existing Animated/effect-based UI.
  // Rules-of-hooks, exhaustive-deps and the remaining Expo checks stay enabled.
  { rules: { 'react-hooks/refs': 'warn', 'react-hooks/set-state-in-effect': 'warn', 'react-hooks/immutability': 'warn' } },
  { ignores: ['node_modules/**', '.expo/**', 'dist/**', 'android/**', 'ios/**'] },
]);
