package dev.toxictrace.btmediakeyfilter;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQUEST_BT = 10;
    private static final String KEY_THEME = "app_theme";
    private static final int THEME_SYSTEM = 0;
    private static final int THEME_LIGHT = 1;
    private static final int THEME_DARK = 2;
    private static final int THEME_AMOLED = 3;

    private android.content.SharedPreferences prefs;
    private RadioGroup devicesGroup;
    private Switch enabledSwitch;
    private final List<BluetoothDevice> devices = new ArrayList<>();

    private int background;
    private int surface;
    private int surfaceAlt;
    private int textPrimary;
    private int textSecondary;
    private int accent;
    private int outline;
    private int statusBar;
    private int navigationBar;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(SelectionProvider.PREFS, MODE_PRIVATE);
        applyPalette();
        setTheme(themeResource());
        configureSystemBars();
        buildLayout();

        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_BT);
        } else {
            loadDevices();
        }
    }

    private int themeResource() {
        int mode = prefs.getInt(KEY_THEME, THEME_SYSTEM);
        boolean systemDark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean dark = mode == THEME_DARK || mode == THEME_AMOLED
                || (mode == THEME_SYSTEM && systemDark);
        return dark ? R.style.AppTheme_Dark : R.style.AppTheme_Light;
    }

    private void applyPalette() {
        int mode = prefs.getInt(KEY_THEME, THEME_SYSTEM);
        boolean systemDark = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean dark = mode == THEME_DARK || mode == THEME_AMOLED
                || (mode == THEME_SYSTEM && systemDark);
        boolean amoled = mode == THEME_AMOLED;

        background = amoled ? 0xFF000000 : dark ? 0xFF111318 : 0xFFF5F6FA;
        surface = amoled ? 0xFF080808 : dark ? 0xFF1C2028 : 0xFFFFFFFF;
        surfaceAlt = amoled ? 0xFF121212 : dark ? 0xFF252B35 : 0xFFEDF0F7;
        textPrimary = dark ? 0xFFF1F3F9 : 0xFF191C24;
        textSecondary = dark ? 0xFFADB5C4 : 0xFF626B7A;
        accent = dark ? 0xFFB8C5FF : 0xFF4058B8;
        outline = dark ? 0xFF343B48 : 0xFFDDE2EB;
        statusBar = background;
        navigationBar = background;
    }

    private void configureSystemBars() {
        Window window = getWindow();
        window.setStatusBarColor(statusBar);
        window.setNavigationBarColor(navigationBar);
        int flags = 0;
        boolean lightBars = background == 0xFFF5F6FA;
        if (lightBars) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        window.getDecorView().setSystemUiVisibility(flags);
    }

    private void buildLayout() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(background);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(24), dp(20), dp(28));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView eyebrow = text("BLUETOOTH UTILITY", 11, accent, true);
        eyebrow.setLetterSpacing(0.12f);
        content.addView(eyebrow);

        TextView title = text("Media Key Filter", 28, textPrimary, true);
        LinearLayout.LayoutParams titleLp = params(-1, -2);
        titleLp.topMargin = dp(5);
        content.addView(title, titleLp);

        TextView subtitle = text("Управление командами Bluetooth-гарнитуры", 14, textSecondary, false);
        LinearLayout.LayoutParams subLp = params(-1, -2);
        subLp.topMargin = dp(5);
        subLp.bottomMargin = dp(22);
        content.addView(subtitle, subLp);

        LinearLayout statusCard = card();
        statusCard.setOrientation(LinearLayout.VERTICAL);
        statusCard.setPadding(dp(18), dp(17), dp(18), dp(17));
        content.addView(statusCard, params(-1, -2));

        LinearLayout statusRow = new LinearLayout(this);
        statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusCard.addView(statusRow);

        View statusDot = new View(this);
        statusDot.setBackground(circle(accent));
        statusRow.addView(statusDot, new LinearLayout.LayoutParams(dp(10), dp(10)));

        TextView statusTitle = text("Фильтрация команд", 16, textPrimary, true);
        LinearLayout.LayoutParams statusTitleLp = params(0, -2);
        statusTitleLp.weight = 1;
        statusTitleLp.leftMargin = dp(10);
        statusRow.addView(statusTitle, statusTitleLp);

        enabledSwitch = new Switch(this);
        enabledSwitch.setChecked(prefs.getBoolean(SelectionProvider.KEY_ENABLED, false));
        enabledSwitch.setButtonTintList(ColorStateList.valueOf(accent));
        statusRow.addView(enabledSwitch);

        TextView statusHint = text("Блокировка действует только для выбранного устройства.", 13, textSecondary, false);
        LinearLayout.LayoutParams hintLp = params(-1, -2);
        hintLp.topMargin = dp(10);
        statusCard.addView(statusHint, hintLp);

        sectionTitle(content, "Устройство", "Выберите сопряжённую Bluetooth-гарнитуру.");
        LinearLayout deviceCard = card();
        deviceCard.setPadding(dp(12), dp(8), dp(12), dp(8));
        content.addView(deviceCard, params(-1, -2));

        devicesGroup = new RadioGroup(this);
        devicesGroup.setOrientation(RadioGroup.VERTICAL);
        deviceCard.addView(devicesGroup, params(-1, -2));

        LinearLayout deviceActions = new LinearLayout(this);
        deviceActions.setOrientation(LinearLayout.HORIZONTAL);
        deviceActions.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionsLp = params(-1, -2);
        actionsLp.topMargin = dp(12);
        content.addView(deviceActions, actionsLp);

        TextView refresh = actionText("Обновить список", false);
        deviceActions.addView(refresh, new LinearLayout.LayoutParams(0, dp(48), 1));
        refresh.setOnClickListener(v -> loadDevices());

        TextView save = actionText("Сохранить", true);
        LinearLayout.LayoutParams saveLp = new LinearLayout.LayoutParams(0, dp(48), 1);
        saveLp.leftMargin = dp(10);
        deviceActions.addView(save, saveLp);
        save.setOnClickListener(v -> saveSelection());

        sectionTitle(content, "Оформление", "Выберите внешний вид приложения.");
        LinearLayout themeCard = card();
        themeCard.setPadding(dp(14), dp(14), dp(14), dp(14));
        content.addView(themeCard, params(-1, -2));

        RadioGroup themes = new RadioGroup(this);
        themes.setOrientation(RadioGroup.VERTICAL);
        themeCard.addView(themes, params(-1, -2));
        String[] labels = {"Системная тема", "Светлая", "Тёмная", "AMOLED"};
        int selectedTheme = prefs.getInt(KEY_THEME, THEME_SYSTEM);
        for (int i = 0; i < labels.length; i++) {
            final int theme = i;
            RadioButton option = new RadioButton(this);
            option.setId(1000 + i);
            option.setText(labels[i]);
            option.setTextSize(14);
            option.setTextColor(textPrimary);
            option.setButtonTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{accent, textSecondary}));
            option.setPadding(dp(2), dp(8), dp(2), dp(8));
            themes.addView(option, params(-1, -2));
            if (selectedTheme == i) themes.check(option.getId());
        }
        themes.setOnCheckedChangeListener((group, checkedId) -> {
            int mode = checkedId - 1000;
            if (mode >= THEME_SYSTEM && mode <= THEME_AMOLED
                    && mode != prefs.getInt(KEY_THEME, THEME_SYSTEM)) {
                prefs.edit().putInt(KEY_THEME, mode).apply();
                recreate();
            }
        });

        TextView footer = text("Изменения применяются только к выбранному Bluetooth-устройству.", 12, textSecondary, false);
        LinearLayout.LayoutParams footerLp = params(-1, -2);
        footerLp.topMargin = dp(20);
        footerLp.leftMargin = dp(2);
        content.addView(footer, footerLp);

        setContentView(scroll);
    }

    private void sectionTitle(LinearLayout parent, String title, String subtitle) {
        TextView heading = text(title, 18, textPrimary, true);
        LinearLayout.LayoutParams headingLp = params(-1, -2);
        headingLp.topMargin = dp(24);
        headingLp.bottomMargin = dp(4);
        parent.addView(heading, headingLp);
        TextView detail = text(subtitle, 13, textSecondary, false);
        LinearLayout.LayoutParams detailLp = params(-1, -2);
        detailLp.bottomMargin = dp(11);
        parent.addView(detail, detailLp);
    }

    private LinearLayout card() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackground(roundRect(surface, outline, dp(22)));
        return layout;
    }

    private TextView actionText(String value, boolean primary) {
        TextView view = text(value, 14, primary ? (background == 0xFFF5F6FA ? 0xFFFFFFFF : 0xFF101522) : accent, true);
        view.setGravity(Gravity.CENTER);
        view.setBackground(roundRect(primary ? accent : surfaceAlt, primary ? accent : outline, dp(16)));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private GradientDrawable roundRect(int color, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        if (stroke != color) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private GradientDrawable circle(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        return drawable;
    }

    private LinearLayout.LayoutParams params(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private void loadDevices() {
        devices.clear();
        devicesGroup.removeAllViews();

        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_BT);
            return;
        }

        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            showMessage("Bluetooth-адаптер не найден");
            return;
        }

        try {
            devices.addAll(adapter.getBondedDevices());
            devices.sort(Comparator.comparing(d -> safeName(d).toLowerCase(Locale.ROOT)));

            String selected = prefs.getString(SelectionProvider.KEY_ADDRESS, "");
            int checkedId = -1;
            for (BluetoothDevice device : devices) {
                RadioButton row = new RadioButton(this);
                row.setId(View.generateViewId());
                row.setText(safeName(device) + "\n" + device.getAddress());
                row.setTextSize(14);
                row.setTextColor(textPrimary);
                row.setLineSpacing(dp(2), 1f);
                row.setButtonTintList(new ColorStateList(
                        new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                        new int[]{accent, textSecondary}));
                row.setPadding(dp(8), dp(11), dp(8), dp(11));
                devicesGroup.addView(row, params(-1, -2));
                if (device.getAddress().equalsIgnoreCase(selected)) checkedId = row.getId();
            }
            if (checkedId != -1) devicesGroup.check(checkedId);
            if (devices.isEmpty()) showMessage("Сопряжённые устройства не найдены");
        } catch (SecurityException e) {
            showMessage("Нет разрешения Bluetooth Connect");
        }
    }

    private String safeName(BluetoothDevice device) {
        try {
            String name = device.getName();
            return name == null || name.isBlank() ? "Без названия" : name;
        } catch (SecurityException e) {
            return "Устройство Bluetooth";
        }
    }

    private void saveSelection() {
        int checkedId = devicesGroup.getCheckedRadioButtonId();
        if (checkedId == -1) {
            prefs.edit().putBoolean(SelectionProvider.KEY_ENABLED, false).apply();
            enabledSwitch.setChecked(false);
            showMessage("Выберите устройство");
            return;
        }

        int index = devicesGroup.indexOfChild(findViewById(checkedId));
        if (index < 0 || index >= devices.size()) {
            showMessage("Не удалось определить выбранное устройство");
            return;
        }

        BluetoothDevice selected = devices.get(index);
        prefs.edit()
                .putString(SelectionProvider.KEY_ADDRESS, selected.getAddress().toUpperCase(Locale.ROOT))
                .putBoolean(SelectionProvider.KEY_ENABLED, enabledSwitch.isChecked())
                .apply();
        getContentResolver().notifyChange(SelectionProvider.URI, null);
        showMessage("Настройки сохранены");
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BT) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadDevices();
            } else {
                showMessage("Разрешение Bluetooth Connect необходимо для списка устройств");
            }
        }
    }

    private void showMessage(String value) {
        Toast.makeText(this, value, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
