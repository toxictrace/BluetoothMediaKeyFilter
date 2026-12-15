package dev.toxictrace.btmediakeyfilter;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.bluetooth.BluetoothDevice;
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

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!TARGET_PACKAGE.equals(lpparam.packageName)) return;

        hookMediaKeys(lpparam);
        hookIncomingAvrcpVolume(lpparam);
        hookIncomingHfpVolume(lpparam);
        hookVoiceRecognition(lpparam);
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

    private static void hookIncomingHfpVolume(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.hfp.HeadsetNativeInterface",
                    lpparam.classLoader,
                    "onVolumeChanged",
                    int.class,
                    int.class,
                    byte[].class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                BluetoothDevice device = (BluetoothDevice) XposedHelpers.callMethod(
                                        param.thisObject, "getDevice", param.args[2]);
                                if (isSelected(device, "incoming HFP volume button")) {
                                    param.setResult(null);
                                }
                            } catch (Throwable t) {
                                XposedBridge.log(
                                        "BTMediaKeyFilter: incoming HFP volume filter failed: " + t);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked incoming HFP volume button");
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: incoming HFP volume hook failed: " + t);
        }
    }

    private static void hookVoiceRecognition(XC_LoadPackage.LoadPackageParam lpparam) {
        hookVoiceMethod(lpparam, "startVoiceRecognitionByHeadset");
        hookVoiceMethod(lpparam, "startVoiceRecognition");
    }

    private static void hookVoiceMethod(
            XC_LoadPackage.LoadPackageParam lpparam, String methodName) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.hfp.HeadsetService",
                    lpparam.classLoader,
                    methodName,
                    BluetoothDevice.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            BluetoothDevice device = (BluetoothDevice) param.args[0];
                            if (isSelected(device, "HFP voice recognition")) {
                                param.setResult(false);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked HeadsetService." + methodName);
        } catch (Throwable t) {
            XposedBridge.log(
                    "BTMediaKeyFilter: voice-recognition hook failed for "
                            + methodName + ": " + t);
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
