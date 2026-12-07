#!/usr/bin/env bash
set -euo pipefail
mkdir -p qa-output
app=ca.gbc.comp3074.p12.restaurantguide
runner=$app.test/androidx.test.runner.AndroidJUnitRunner
adb install app/build/outputs/apk/debug/app-debug.apk
adb install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
run_test() {
    local class="$1" output="$2"
    adb shell am instrument -w -e demoCapture true -e class "$app.ui.$class" "$runner" | tee "$output"
    grep -Eq '^OK \([1-9][0-9]* test[s]?\)' "$output"
}
adb shell screenrecord --time-limit 120 --bit-rate 2500000 /sdcard/Restaurant-Guide-Android.mp4 &
recorder=$!
finish_capture() {
    adb shell pkill -INT screenrecord || true
    wait "$recorder" || true
    adb pull /sdcard/Restaurant-Guide-Android.mp4 qa-output/Restaurant-Guide-Android.mp4
}
trap finish_capture EXIT
result=0
run_test RestaurantDemoCaptureTest qa-output/demo-test.txt || result=1
finish_capture
trap - EXIT
test -s qa-output/Restaurant-Guide-Android.mp4 || result=1
run_test RestaurantMapLookupTest qa-output/map-lookup-test.txt || result=1
run_test RestaurantMapPermissionTest qa-output/map-permission-test.txt || result=1
run_test RestaurantMapFlowTest qa-output/map-flow-test.txt || result=1
exit "$result"
