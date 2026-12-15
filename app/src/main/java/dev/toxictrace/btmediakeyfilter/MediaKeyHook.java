package dev.toxictrace.btmediakeyfilter;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.bluetooth.BluetoothDevice;
import android.media.AudioManager;
import android.os.SystemClock;
import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.util.Locale;

public final class MediaKeyHook implements IXposedHookLoadPackage {
    private static final String TARGET_PACKAGE = "com.android.bluetooth";
    private static final Uri SETTINGS_URI =
            Uri.parse("content://dev.toxictrace.btmediakeyfilter.provider/selection");
    private static long sLastRestore;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET_PACKAGE.equals(lpparam.packageName)) return;

        hookMediaKeys(lpparam);
        hookIncomingAvrcpVolume(lpparam);
        hookIncomingHfpEvents(lpparam);
    }

    private static void hookMediaKeys(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.avrcp.AvrcpTargetService",
                    lpparam.classLoader,
                    "sendMediaKeyEvent",
                    BluetoothDevice.class,
                    int.class,
                    boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            BluetoothDevice device = (BluetoothDevice) param.args[0];
                            if (isSelected(device, "AVRCP media key")) {
                                param.setResult(null);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked AVRCP media keys");
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: media-key hook failed: " + t);
        }
    }

    private static void hookIncomingAvrcpVolume(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.avrcp.AvrcpTargetService",
                    lpparam.classLoader,
                    "setVolume",
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                BluetoothDevice device = (BluetoothDevice) XposedHelpers.callMethod(
                                        param.thisObject, "getA2dpActiveDevice");
                                if (isSelected(device, "incoming AVRCP absolute volume")) {
                                    param.setResult(null);
                                    restoreHeadsetVolume(param.thisObject, device);
                                }
                            } catch (Throwable t) {
                                XposedBridge.log(
                                        "BTMediaKeyFilter: incoming AVRCP volume filter failed: " + t);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked incoming AVRCP absolute volume");
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: incoming AVRCP volume hook failed: " + t);
        }
    }

    private static synchronized void restoreHeadsetVolume(Object service, BluetoothDevice device) {
        long now = SystemClock.uptimeMillis();
        if (now - sLastRestore < 500) return;
        sLastRestore = now;
        try {
            Application app = AndroidAppHelper.currentApplication();
            if (app == null || device == null) return;
            AudioManager audio = app.getSystemService(AudioManager.class);
            if (audio == null) return;
            int max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            if (max <= 0) return;
            int current = audio.getStreamVolume(AudioManager.STREAM_MUSIC);
            int avrcpVolume = Math.round(current * 127f / max);
            Object volumeManager = XposedHelpers.getObjectField(service, "mVolumeManager");
            Object nativeInterface = XposedHelpers.getObjectField(volumeManager, "mNativeInterface");
            XposedHelpers.callMethod(nativeInterface, "sendVolumeChanged", device, avrcpVolume);
            XposedBridge.log("BTMediaKeyFilter: restored phone volume " + current + "/" + max
                    + " as AVRCP " + avrcpVolume + " to " + device.getAddress());
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: volume restore failed: " + t);
        }
    }

    private static void hookIncomingHfpEvents(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            Class<?> eventClass = XposedHelpers.findClass(
                    "com.android.bluetooth.hfp.HeadsetStackEvent",
                    lpparam.classLoader);

            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.hfp.HeadsetService",
                    lpparam.classLoader,
                    "messageFromNative",
                    eventClass,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                Object event = param.args[0];
                                BluetoothDevice device = (BluetoothDevice)
                                        XposedHelpers.getObjectField(event, "device");
                                int eventType = XposedHelpers.getIntField(event, "type");

                                // Keep HFP connection, audio-state and codec-negotiation events.
                                if (eventType == 1 || eventType == 2
                                        || eventType == 17 || eventType == 21) {
                                    return;
                                }

                                if (isSelected(device, "incoming HFP control event " + eventType)) {
                                    param.setResult(null);
                                }
                            } catch (Throwable t) {
                                XposedBridge.log(
                                        "BTMediaKeyFilter: incoming HFP event filter failed: " + t);
                            }
                        }
                    });

            XposedBridge.log("BTMediaKeyFilter: hooked incoming HFP control events");
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: incoming HFP event hook failed: " + t);
        }
    }

    private static boolean isSelected(BluetoothDevice device, String command) {
        if (device == null) return false;

        String address = device.getAddress();
        if (address == null) return false;
        address = address.toUpperCase(Locale.ROOT);

        try {
            Application application = AndroidAppHelper.currentApplication();
            if (application == null) {
                XposedBridge.log("BTMediaKeyFilter: application context unavailable");
                return false;
            }

            ContentResolver resolver = application.getContentResolver();
            Cursor cursor = null;
            try {
                cursor = resolver.query(SETTINGS_URI, null, null, null, null);
                if (cursor == null || !cursor.moveToFirst()) return false;

                boolean enabled =
                        cursor.getInt(cursor.getColumnIndexOrThrow("enabled")) == 1;
                String selectedAddress =
                        cursor.getString(cursor.getColumnIndexOrThrow("address"));

                if (enabled && selectedAddress != null
                        && selectedAddress.trim().equalsIgnoreCase(address)) {
                    XposedBridge.log(
                            "BTMediaKeyFilter: blocked " + command + " for " + address);
                    return true;
                }
                return false;
            } finally {
                if (cursor != null) cursor.close();
            }
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: selection check failed: " + t);
            return false;
        }
    }
}
