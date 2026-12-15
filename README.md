# Bluetooth Media Key Filter

LSPosed prototype for blocking AVRCP media-key events from one selected paired Bluetooth device.

## Current behavior

- The app lists paired Bluetooth devices with names and MAC addresses.
- The user selects one device and enables or disables filtering.
- LSPosed hooks `com.android.bluetooth.avrcp.AvrcpTargetService.sendMediaKeyEvent(int, boolean)`.
- The hook reads the active A2DP device and suppresses the event when its address matches the selection.
- A2DP audio and HFP are not modified by this hook.

## Important limitation

The AOSP Java callback `sendMediaKeyEvent(int, boolean)` does not receive the originating Bluetooth device address. The service obtains the active A2DP device separately. This prototype therefore filters by the active A2DP device, not by a source address carried by the AVRCP event.

With multipoint or multiple simultaneously connected AVRCP devices, the active A2DP device may not uniquely identify the sender. Do not treat this prototype as verified for that case.

The class name and method signature can differ between Android builds. The target is the AOSP `com.android.bluetooth` implementation. Confirm the hook installation in LSPosed logs before testing.

## Build

- Android Studio with JDK 17
- Android SDK Platform 36
- Gradle 8.9 or compatible wrapper
- Build `:app:assembleDebug`

Install the APK, enable it in LSPosed, select `com.android.bluetooth` in module scope, then reboot Bluetooth or reboot the phone.

## Safety

If the hook fails, it logs the error and leaves Bluetooth behavior unchanged. Disabling the module in LSPosed restores the original behavior.
