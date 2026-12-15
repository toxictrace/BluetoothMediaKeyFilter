package dev.toxictrace.btmediakeyfilter;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

public final class SelectionProvider extends ContentProvider {
    public static final String AUTHORITY = "dev.toxictrace.btmediakeyfilter.provider";
    public static final Uri URI = Uri.parse("content://" + AUTHORITY + "/selection");
    public static final String PREFS = "filter_settings";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_ADDRESS = "selected_address";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        if (getContext() == null) return null;
        var prefs = getContext().getSharedPreferences(PREFS, 0);
        MatrixCursor cursor = new MatrixCursor(new String[]{"enabled", "address"});
        cursor.addRow(new Object[]{
                prefs.getBoolean(KEY_ENABLED, false) ? 1 : 0,
                prefs.getString(KEY_ADDRESS, "")
        });
        return cursor;
    }

    @Override public String getType(Uri uri) { return "vnd.android.cursor.item/vnd.btmediakeyfilter.selection"; }
    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] selectionArgs) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) { throw new UnsupportedOperationException(); }
}
