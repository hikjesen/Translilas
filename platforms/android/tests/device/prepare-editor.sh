#!/usr/bin/env bash
# 只负责专用 AVD 安装与首次词库准备，默认套件与阶段专项共用。
set -euo pipefail
repo_root=$(cd "$(dirname "$0")/../../../.." && pwd)
cd "$repo_root"
android_sdk=${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}
adb="$android_sdk/platform-tools/adb"
serial=${1:-emulator-5580}
[[ "$serial" == emulator-* ]] || { echo "Only the dedicated emulator is supported" >&2; exit 1; }
avd_name=$("$adb" -s "$serial" emu avd name | tr -d '\r' | head -1)
[[ "$avd_name" == msime-client-test || "$avd_name" == msime-client-test-api* ]] || { echo "Refusing a non-test AVD" >&2; exit 1; }
[[ $("$adb" -s "$serial" shell getprop sys.boot_completed | tr -d '\r') == 1 ]] || { echo "Test AVD has not booted" >&2; exit 1; }
bash platforms/android/tests/device/build-editor.sh
"$adb" -s "$serial" install --no-incremental -r target/android/msime-android.apk
"$adb" -s "$serial" install --no-incremental -r target/android/editor-test.apk
"$adb" -s "$serial" install --no-incremental -r target/android/first-frame-editor.apk
mkdir -p target/android/device-test
xml="$repo_root/target/android/device-test/window.xml"
dump() {
  "$adb" -s "$serial" shell uiautomator dump /data/local/tmp/msime-test-window.xml >/dev/null \
    && "$adb" -s "$serial" pull /data/local/tmp/msime-test-window.xml "$xml" >/dev/null 2>&1
}
# 点 $xml 这份 dump 里的目标，不另取 dump；目标不在里面时返回 1，由调用方决定是否重试。
tap() {
  bounds=$(xmllint --xpath "string(($1)[1]/@bounds)" "$xml")
  [[ "$bounds" =~ ^\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]$ ]] || return 1
  "$adb" -s "$serial" shell input tap "$(( (BASH_REMATCH[1] + BASH_REMATCH[3]) / 2 ))" "$(( (BASH_REMATCH[2] + BASH_REMATCH[4]) / 2 ))"
}
# 首次启动由宿主准备内置词库；启动页淡出后还有引导页。
# 等「试用键盘」出现、准备提示与启动页消失，并连续两轮稳定，再接受输入验收。
"$adb" -s "$serial" shell am start -W -n app.msime.android/app.msime.android.home.HomeActivity >/dev/null
ready=false
settled=0
system_anr_waits=0
for attempt in $(seq 1 60); do
  # 应用刚启动、窗口还在切换时，uiautomator 偶尔报 `ERROR: null root node returned by UiTestAutomationBridge.` 并以非零退出；set -e 下这一次失败会让整个冒烟在第一条用例之前退出（API 35 上出现过）。轮询里把它当作这一拍还没就绪。
  if ! dump; then settled=0; sleep 1; continue; fi
  # GitHub AVD 冷启动曾由 System UI、Phone 的 ANR 弹窗挡住引导页。
  # 只等待这两个系统进程，最多两次并保留原窗口；产品 ANR 不在此处放行。
  if [[ $(xmllint --xpath 'boolean(//node[@resource-id="android:id/aerr_wait"] and //node[@resource-id="android:id/alertTitle" and (contains(@text,"System UI") or contains(@text,"Phone"))])' "$xml") == true ]]; then
    (( system_anr_waits < 2 )) || { echo "System bootstrap ANR did not recover" >&2; exit 1; }
    system_anr_waits=$((system_anr_waits + 1))
    mkdir -p target/android/phase1
    cp "$xml" "target/android/phase1/system-bootstrap-anr-$system_anr_waits.xml"
    echo "Waiting for a recorded system bootstrap ANR ($system_anr_waits/2)"
    tap '//node[@resource-id="android:id/aerr_wait"]' || true
    settled=0
    sleep 1
    continue
  fi
  if [[ $(xmllint --xpath 'boolean(//node[contains(@text,"词库准备失败")])' "$xml") == true ]]; then echo "Device bootstrap failed" >&2; exit 1; fi
  if [[ $(xmllint --xpath 'boolean(//node[contains(@resource-id,":id/onboarding_skip")])' "$xml") == true ]]; then
    settled=0
    # 用这一拍刚读到的 dump 去点：tap 原先会另取一份 dump，引导页在两次 dump 之间可能正在打开或关闭，另取的那份偶尔是空的（null root），找不到按钮就让整个冒烟在第一条用例之前退出（API 28 上出现过）。这一拍点不到就当作还没就绪，下一拍再看。
    tap '//node[contains(@resource-id,":id/onboarding_skip")]' || true
    sleep 1
    continue
  fi
  if [[ $(xmllint --xpath 'boolean(//node[contains(@text,"试用键盘")])' "$xml") == true \
     && $(xmllint --xpath 'boolean(//node[contains(@text,"正在准备词库")])' "$xml") == false \
     && $(xmllint --xpath 'boolean(//node[contains(@resource-id,":id/home_intro")])' "$xml") == false ]]; then
    settled=$((settled + 1))
    if (( settled >= 2 )); then ready=true; break; fi
  else
    settled=0
  fi
  sleep 1
done
[[ "$ready" == true ]] || { echo "Device bootstrap timed out" >&2; exit 1; }
