chmod +x gradlew
./gradlew installDebug installDebugAndroidTest || exit 1
adb shell settings put global hide_error_dialogs 1
sleep 75; adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS
adb logcat -c
adb shell am instrument -w hu.csalad.golvaros.test/androidx.test.runner.AndroidJUnitRunner | tee inst.txt
adb shell am instrument -w hu.csalad.golvaros.test/androidx.test.runner.AndroidJUnitRunner | tee -a inst.txt
adb shell am instrument -w hu.csalad.golvaros.test/androidx.test.runner.AndroidJUnitRunner | tee -a inst.txt
mkdir -p shots
adb pull /sdcard/Android/data/hu.csalad.golvaros/files shots/ || true
adb logcat -d | grep -E "STADION|chromium|AndroidRuntime" | tail -80 > shots/log.txt
cp inst.txt shots/
