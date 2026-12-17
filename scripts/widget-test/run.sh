#!/usr/bin/env bash
# Run only on an empty CI emulator. Never install a test host on a user's device.
set -euo pipefail
[[ "${GITHUB_ACTIONS:-}" == true && "${1:-}" =~ ^(29|36)$ ]] || exit 2
api="$1"
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$ANDROID_HOME/build-tools/36.0.0:$PATH"
cmdtools="$(dirname "$(find "$ANDROID_HOME/cmdline-tools" -type f -name sdkmanager | sort -V | tail -1)")"
src="$PWD/scripts/widget-test"
work="$(mktemp -d)"
cd "$work"
export ANDROID_USER_HOME="$work/.android"
export ANDROID_EMULATOR_HOME="$ANDROID_USER_HOME"
export ANDROID_AVD_HOME="$ANDROID_USER_HOME/avd"
mkdir -p "$ANDROID_AVD_HOME"
image="system-images;android-$api;google_apis;x86_64"
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
sudo udevadm control --reload-rules
sudo udevadm trigger --name-match=kvm
yes | "$cmdtools/sdkmanager" --licenses >/dev/null || true
"$cmdtools/sdkmanager" "platforms;android-36" "build-tools;36.0.0" "platform-tools" emulator "$image"
echo no | "$cmdtools/avdmanager" create avd -n ci -k "$image" --device pixel_5 --force
# Recent cmdline-tools may write ci.ini under ~/.config/.android instead.
if [[ ! -s "$ANDROID_AVD_HOME/ci.ini" ]]; then
    ini="$(find "$work" "$HOME" -name ci.ini -type f -print -quit)"
    [[ -n "$ini" ]] || { echo 'Missing AVD descriptor'; exit 1; }
    export ANDROID_AVD_HOME="$(dirname "$ini")"
fi
emulator -list-avds | grep -Fx ci
adb start-server
emulator -avd ci -no-window -no-snapshot -no-boot-anim -no-audio -gpu swiftshader_indirect -cores 2 -memory 2304 >emulator.log 2>&1 &
emu=$!
cleanup() {
  if [[ $? != 0 ]]; then
    tail -8 emulator.log
    timeout 6 adb shell dumpsys appwidget | grep -E 'hucallblocker|hu.szujo.widgettest' | tail -22 || true
    timeout 6 adb shell dumpsys activity broadcasts | grep -E 'APPWIDGET|ProtectionWidget' | tail -32 || true
    timeout 6 adb logcat -d | grep -E 'hu.szujo.hucallblocker|AppWidgetService|WidgetHost|denial' | tail -50 || true
    timeout 10 adb logcat -d -s HUWidgetTest HUWidget AppWidgetHostView RemoteViews AndroidRuntime | tail -100 || true
  fi
  kill "$emu" || true
}
trap cleanup EXIT
android="$ANDROID_HOME/platforms/android-36/android.jar"
mkdir classes
javac --release 11 -encoding UTF-8 -cp "$android" -d classes "$src"/*.java
d8 --min-api 29 --lib "$android" --output . classes/hu/szujo/widgettest/*.class
aapt2 link -I "$android" --manifest "$src/AndroidManifest.xml" -o host.apk
zip -q host.apk classes.dex
# Fresh, disposable, emulator-only signing key for both packages.
keytool -genkeypair -noprompt -keystore ci.jks -alias ci -storepass android -keypass android \
    -dname "CN=Emulator" -keyalg RSA -keysize 2048 -validity 2
apksigner sign --ks ci.jks --ks-pass pass:android --ks-key-alias ci host.apk
curl -fsSL --retry 3 https://github.com/google/bundletool/releases/download/1.18.3/bundletool-all-1.18.3.jar -o bundletool.jar
echo "a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29  bundletool.jar" | sha256sum -c -
kill -0 "$emu"
timeout 240 bash -c 'adb wait-for-device; until [[ "$(adb shell getprop sys.boot_completed | tr -d "\r")" == 1 ]]; do sleep 3; done'
adb shell input keyevent 82
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0
java -jar bundletool.jar build-apks --connected-device --bundle="$GITHUB_WORKSPACE/app-release.aab" \
    --ks=ci.jks --ks-key-alias=ci --ks-pass=pass:android --key-pass=pass:android --output=release.apks
java -jar bundletool.jar install-apks --apks=release.apks
adb install --no-incremental host.apk
adb shell am start -W -n hu.szujo.hucallblocker/.MainActivity
adb shell appwidget grantbind --package hu.szujo.widgettest --user 0
timeout 100 adb shell am instrument -w hu.szujo.widgettest/.WidgetHostTest | tee output.log
grep -q 'PASS-ALL-FOUR' output.log
trial="$(find "$GITHUB_WORKSPACE/trial" -name '*.apk' -print -quit)"
apksigner verify --verbose "$trial"
adb install --no-incremental "$trial"
adb shell am start -W -n hu.szujo.hucallblocker.widgetcheck/hu.szujo.hucallblocker.WidgetCheckActivity
timeout 100 adb shell am instrument -w -e trial yes hu.szujo.widgettest/.WidgetHostTest | tee trial.log
grep -q 'PASS-ALL-FOUR' trial.log
adb shell appwidget revokebind --package hu.szujo.widgettest --user 0
adb logcat -d -s HUWidgetTest HUWidget
if [[ "$api" == 36 ]]; then
    adb shell am start -W -n hu.szujo.hucallblocker/.MainActivity
    timeout 140 adb shell am instrument -w hu.szujo.widgettest/.PinTest | tee pin.log
    adb logcat -d -s HUWidgetTest HUWidget
    grep -q 'PASS-PIN' pin.log
fi
