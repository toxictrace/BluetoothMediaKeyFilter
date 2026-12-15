package dev.toxictrace.btmediakeyfilter;

import android.app.AndroidAppHelper;
import android.app.Application;
import android.bluetooth.BluetoothAdapter;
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
        hookAbsoluteVolume(lpparam);
        hookVolumeControl(lpparam);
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

    private static void hookAbsoluteVolume(XC_LoadPackage.LoadPackageParam lpparam) {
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
                                if (isSelected(device, "AVRCP active-device volume")) {
                                    param.setResult(null);
                                }
                            } catch (Throwable t) {
                                XposedBridge.log(
                                        "BTMediaKeyFilter: active-device volume check failed: " + t);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked AVRCP active-device volume");

            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.avrcp.AvrcpTargetService",
                    lpparam.classLoader,
                    "sendVolumeChanged",
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            try {
                                BluetoothDevice device = (BluetoothDevice) XposedHelpers.callMethod(
                                        param.thisObject, "getA2dpActiveDevice");
                                if (isSelected(device, "outgoing AVRCP absolute volume")) {
                                    param.setResult(null);
                                }
                            } catch (Throwable t) {
                                XposedBridge.log(
                                        "BTMediaKeyFilter: outgoing AVRCP volume check failed: " + t);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked outgoing AVRCP volume");

            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.avrcp.AvrcpVolumeManager",
                    lpparam.classLoader,
                    "setVolume",
                    BluetoothDevice.class,
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            BluetoothDevice device = (BluetoothDevice) param.args[0];
                            if (isSelected(device, "AVRCP volume")) {
                                param.setResult(null);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked AVRCP per-device volume");

            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.hfp.HeadsetNativeInterface",
                    lpparam.classLoader,
                    "setVolume",
                    BluetoothDevice.class,
                    int.class,
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            BluetoothDevice device = (BluetoothDevice) param.args[0];
                            if (isSelected(device, "HFP device volume")) {
                                param.setResult(null);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked HFP per-device volume");

            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.hfp.HeadsetStateMachine",
                    lpparam.classLoader,
                    "processVolumeEvent",
                    int.class,
                    int.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            BluetoothDevice device = (BluetoothDevice) XposedHelpers.getObjectField(
                                    param.thisObject, "mDevice");
                            if (isSelected(device, "HFP incoming SCO volume")) {
                                param.setResult(null);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked HFP incoming SCO volume");
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: volume hook failed: " + t);
        }
    }

    private static void hookVolumeControl(XC_LoadPackage.LoadPackageParam lpparam) {
        try {
            XposedHelpers.findAndHookMethod(
                    "com.android.bluetooth.vc.VolumeControlService",
                    lpparam.classLoader,
                    "handleVolumeControlChanged",
                    BluetoothDevice.class,
                    int.class,
                    int.class,
                    boolean.class,
                    boolean.class,
                    new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            BluetoothDevice device = (BluetoothDevice) param.args[0];
                            if (device != null) {
                                if (isSelected(device, "LE Audio VCP volume")) {
                                    param.setResult(null);
                                }
                                return;
                            }

                            int groupId = (Integer) param.args[1];
                            if (isSelectedGroup(param.thisObject, groupId)) {
                                XposedBridge.log(
                                        "BTMediaKeyFilter: blocked LE Audio VCP group volume "
                                                + groupId);
                                param.setResult(null);
                            }
                        }
                    });
            XposedBridge.log("BTMediaKeyFilter: hooked LE Audio VCP volume");
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: VCP volume hook failed: " + t);
        }
    }

    private static boolean isSelectedGroup(Object volumeControlService, int groupId) {
        if (groupId < 0) return false;

        String selectedAddress = getSelectedAddress();
        if (selectedAddress == null) return false;

        try {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) return false;

            BluetoothDevice selectedDevice = adapter.getRemoteDevice(selectedAddress);
            Object factory = XposedHelpers.getObjectField(volumeControlService, "mFactory");
            Object leAudioService = XposedHelpers.callMethod(factory, "getLeAudioService");
            if (leAudioService == null) return false;

            int selectedGroupId =
                    (Integer) XposedHelpers.callMethod(
                            leAudioService, "getGroupId", selectedDevice);
            return selectedGroupId == groupId;
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: VCP group check failed: " + t);
            return false;
        }
    }

    private static String getSelectedAddress() {
        try {
            Application application = AndroidAppHelper.currentApplication();
            if (application == null) return null;

            Cursor cursor = null;
            try {
                cursor = application.getContentResolver().query(
                        SETTINGS_URI, null, null, null, null);
                if (cursor == null || !cursor.moveToFirst()) return null;

                boolean enabled =
                        cursor.getInt(cursor.getColumnIndexOrThrow("enabled")) == 1;
                String address =
                        cursor.getString(cursor.getColumnIndexOrThrow("address"));
                return enabled && address != null ? address.trim() : null;
            } finally {
                if (cursor != null) cursor.close();
            }
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: selected-address read failed: " + t);
            return null;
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
