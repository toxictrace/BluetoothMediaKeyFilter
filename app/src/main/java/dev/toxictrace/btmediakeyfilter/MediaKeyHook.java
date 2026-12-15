package dev.toxictrace.btmediakeyfilter;

import android.bluetooth.BluetoothDevice;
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
                            try {
                                BluetoothDevice device = (BluetoothDevice) param.args[0];
                                if (device == null) return;

                                String address = device.getAddress();
                                if (address == null) return;
                                address = address.toUpperCase(Locale.ROOT);

                                Selection selection = readSelection(param.thisObject);
                                if (selection.enabled && !selection.address.isEmpty()
                                        && selection.address.equalsIgnoreCase(address)) {
                                    XposedBridge.log(
                                            "BTMediaKeyFilter: blocked AVRCP key for " + address);
                                    param.setResult(null);
                                }
                            } catch (Throwable t) {
                                XposedBridge.log("BTMediaKeyFilter: filter error: " + t);
                            }
                        }
                    });
            XposedBridge.log(
                    "BTMediaKeyFilter: hooked AvrcpTargetService.sendMediaKeyEvent(BluetoothDevice,int,boolean)");
        } catch (Throwable t) {
            XposedBridge.log("BTMediaKeyFilter: hook installation failed: " + t);
        }
    }

    private static Selection readSelection(Object service) {
        Object context = XposedHelpers.callMethod(service, "getApplicationContext");
        Object resolver = XposedHelpers.callMethod(context, "getContentResolver");
        Cursor cursor = null;
        try {
            cursor = ((android.content.ContentResolver) resolver).query(
                    SETTINGS_URI, null, null, null, null);
            if (cursor == null || !cursor.moveToFirst()) return Selection.DISABLED;
            boolean enabled = cursor.getInt(cursor.getColumnIndexOrThrow("enabled")) == 1;
            String address = cursor.getString(cursor.getColumnIndexOrThrow("address"));
            return new Selection(enabled, address == null ? "" : address.trim());
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    private static final class Selection {
        static final Selection DISABLED = new Selection(false, "");
        final boolean enabled;
        final String address;

        Selection(boolean enabled, String address) {
            this.enabled = enabled;
            this.address = address;
        }
    }
}
