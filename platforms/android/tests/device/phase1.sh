#!/usr/bin/env bash
# 独立专项入口，不通过跳过默认套件的大量项目拼接结果。
set -euo pipefail
repo_root=$(cd "$(dirname "$0")/../../../.." && pwd)
cd "$repo_root"
android_sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}
adb="$android_sdk/platform-tools/adb"
serial=${1:-emulator-5580}
[[ $("$adb" -s "$serial" shell getprop ro.build.version.sdk | tr -d '\r') == 35 ]] \
  || { echo "阶段专项只接受 API 35 专用 AVD" >&2; exit 1; }
MSIME_ANDROID_PHASE1_TESTS=1 bash platforms/android/tests/device/prepare-editor.sh "$serial"
"$adb" -s "$serial" shell ime enable app.msime.android/.MSIMEInputService
"$adb" -s "$serial" shell ime set app.msime.android/.MSIMEInputService
"$adb" -s "$serial" shell am force-stop app.msime.android.test
"$adb" -s "$serial" shell am start -W -n app.msime.android/app.msime.android.home.HomeActivity >/dev/null
report=target/android/phase1
mkdir -p "$report"
git rev-parse HEAD > "$report/commit.txt"
sha256sum target/android/msime-android.apk target/android/editor-test.apk > "$report/SHA256SUMS"
# 三项分别运行并全部作为通过条件；一项失败仍收集其余两项证据。
failed=0
for phase in delete candidates english; do
  "$adb" -s "$serial" shell am force-stop app.msime.android
  "$adb" -s "$serial" shell am start -W -n app.msime.android/app.msime.android.home.HomeActivity >/dev/null
  if ! "$adb" -s "$serial" shell am instrument --no-restart -w -e phase "$phase" \
    app.msime.android.test/app.msime.android.test.Phase1InputDeviceSmoke 2>&1 | tee "$report/instrumentation-$phase.txt"; then failed=1; fi
  if ! grep -q "MSIME_DEVICE_SMOKE_PASSED: phase1 $phase:" "$report/instrumentation-$phase.txt"; then failed=1; fi
done
cat "$report/instrumentation-delete.txt" "$report/instrumentation-candidates.txt" \
  "$report/instrumentation-english.txt" > "$report/instrumentation.txt"
[[ "$failed" == 0 ]] || { echo "阶段一专项验收未通过" >&2; exit 1; }
printf '阶段一专项通过；API 35；提交 %s\n' "$(git rev-parse HEAD)" > "$report/result.txt"
