# Bluetooth Media Key Filter

LSPosed prototype for blocking AVRCP media-key events from one selected paired Bluetooth device.

## Current behavior

- The app lists paired Bluetooth devices with names and MAC addresses.
- The user selects one device and enables or disables filtering.
- LSPosed hooks `com.android.bluetooth.avrcp.AvrcpTargetService.sendMediaKeyEvent(BluetoothDevice, int, boolean)`.
- The hook reads the originating `BluetoothDevice` argument and suppresses the event when its address matches the selection.
- A2DP audio and HFP are not modified by this hook.

## Important limitation

The hook depends on the Bluetooth service method signature and class name used by the installed Android build. The tested Evolution X build exposes the method descriptor `(Landroid/bluetooth/BluetoothDevice;IZ)V`.

The hook installation must be confirmed in LSPosed logs before testing. Other Android builds may use a different implementation.

## Build

- Android Studio with JDK 17
- Android SDK Platform 36
- Gradle 8.9 or compatible wrapper
- Build `:app:assembleDebug`

Install the APK, enable it in LSPosed, select `com.android.bluetooth` in module scope, then reboot Bluetooth or reboot the phone.

## Safety

If the hook fails, it logs the error and leaves Bluetooth behavior unchanged. Disabling the module in LSPosed restores the original behavior.
