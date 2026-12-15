# Bluetooth Media Key Filter

LSPosed module for filtering control commands from one selected paired Bluetooth headset.

## App workflow

1. Select a paired Bluetooth headset.
2. Confirm filtering.
3. Use the phone normally.

The app does not provide separate media-key and volume filters.

## Filtering behavior

- Filters AVRCP media-key events for the selected Bluetooth device.
- Blocks incoming AVRCP absolute-volume updates when the selected device is the active A2DP device.
- Sends the current phone media-stream volume back to the headset after a blocked AVRCP volume update.
- Filters selected HFP control events while allowing the explicitly whitelisted connection, audio-state, and codec-negotiation events.
- Does not change the phone's media-stream volume when an incoming headset volume update is blocked.

The AVRCP volume hook identifies the device through the active A2DP device because the hooked `setVolume(int)` method does not receive a device argument.

## Compatibility

The hooks depend on the Bluetooth service implementation in the installed Android build. The tested Evolution X build exposes the expected AVRCP service methods. Other builds may use different class names or method signatures.

Check LSPosed logs after enabling the module. A failed hook is logged and does not confirm filtering.

## Build

- JDK 17
- Android SDK Platform 36
- Gradle 8.11.1
- Build task: `gradle :app:assembleDebug`

Enable the module in LSPosed and select `com.android.bluetooth` in module scope. Reboot Bluetooth or reboot the phone after changing module scope.

## Safety

Disabling filtering in the app stops the module from applying the selected-device rules. Disabling the module in LSPosed restores the original Bluetooth behavior.
