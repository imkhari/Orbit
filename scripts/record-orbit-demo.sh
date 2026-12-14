#!/usr/bin/env bash
# Run manually after installing the preview APK on an isolated Android emulator.
# This script records pixels only; interact with Orbit yourself during recording.
set -euo pipefail
if [[ $# -ne 2 || "$1" != emulator-* ]]; then
  echo 'Usage: bash scripts/record-orbit-demo.sh emulator-5556 /absolute/path/orbit-demo.mp4' >&2
  exit 1
fi
orbit_serial="$1"
orbit_output="$2"
orbit_adb="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Library/Android/sdk}}/platform-tools/adb"
[[ -x "$orbit_adb" ]] || { echo 'Android SDK adb is required.' >&2; exit 1; }
[[ ! -e "$orbit_output" ]] || { echo 'Output already exists; choose a new filename.' >&2; exit 1; }
[[ "$orbit_output" = /* && "$orbit_output" = *.mp4 ]] || { echo 'Use an absolute .mp4 output path.' >&2; exit 1; }
"$orbit_adb" -s "$orbit_serial" get-state >/dev/null
case "$("$orbit_adb" -s "$orbit_serial" shell pm path com.orbit.adhd)" in
  package:*) ;;
  *) echo 'Install the standalone Orbit APK on the selected emulator first.' >&2; exit 1 ;;
esac
orbit_remote="/sdcard/orbit-demo-$(date +%Y%m%d-%H%M%S).mp4"
mkdir -p -- "$(dirname -- "$orbit_output")"
echo 'Recording 180 seconds. Use a demo account; keep secrets and personal data off screen.'
echo 'Perform the demo flow manually in the emulator. This recording has no narration.'
"$orbit_adb" -s "$orbit_serial" shell screenrecord --time-limit 180 --bit-rate 4000000 "$orbit_remote"
"$orbit_adb" -s "$orbit_serial" pull "$orbit_remote" "$orbit_output"
[[ -s "$orbit_output" ]] || { echo 'Recording was not produced.' >&2; exit 1; }
echo "Saved: $orbit_output"
echo 'Watch the full video before sharing. Device copy is retained for recovery.'
