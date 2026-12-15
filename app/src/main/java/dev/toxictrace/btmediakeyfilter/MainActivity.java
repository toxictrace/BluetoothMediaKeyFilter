package dev.toxictrace.btmediakeyfilter;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQUEST_BT = 10;
    private static final String KEY_THEME = "app_theme";
    private static final int THEME_SYSTEM = 0, THEME_LIGHT = 1, THEME_DARK = 2, THEME_AMOLED = 3;
    private static final int PAGE_HOME = 0, PAGE_DEVICES = 1, PAGE_SETTINGS = 2;

    private android.content.SharedPreferences prefs;
    private final List<BluetoothDevice> devices = new ArrayList<>();
    private FrameLayout root;
    private LinearLayout pageHost;
    private int page = PAGE_HOME;
    private int background, surface, surfaceAlt, textPrimary, textSecondary, accent, outline;
    private int heroStart, heroEnd;
    private String[] themeNames = {"Системная", "Светлая", "Тёмная", "AMOLED"};

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(SelectionProvider.PREFS, MODE_PRIVATE);
        applyPalette();
        setTheme(themeResource());
        configureSystemBars();
        render(PAGE_HOME, false);
        ensureBluetoothPermission();
    }

    @Override protected void onResume() {
        super.onResume();
        if (prefs != null && page == PAGE_HOME) render(PAGE_HOME, false);
    }

    private int themeResource() {
        int mode = prefs.getInt(KEY_THEME, THEME_SYSTEM);
        boolean dark = mode == THEME_DARK || mode == THEME_AMOLED
                || (mode == THEME_SYSTEM && isSystemDark());
        return dark ? R.style.AppTheme_Dark : R.style.AppTheme_Light;
    }

    private boolean isSystemDark() {
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    private void applyPalette() {
        int mode = prefs.getInt(KEY_THEME, THEME_SYSTEM);
        boolean dark = mode == THEME_DARK || mode == THEME_AMOLED
                || (mode == THEME_SYSTEM && isSystemDark());
        boolean amoled = mode == THEME_AMOLED;
        background = amoled ? 0xFF000000 : dark ? 0xFF10131A : 0xFFF4F5F8;
        surface = amoled ? 0xFF090A0D : dark ? 0xFF1A202B : 0xFFFFFFFF;
        surfaceAlt = amoled ? 0xFF15171C : dark ? 0xFF252D3A : 0xFFE9EDF4;
        textPrimary = dark ? 0xFFF4F5F8 : 0xFF171B25;
        textSecondary = dark ? 0xFFA6AFBF : 0xFF687183;
        accent = dark ? 0xFFB7C7FF : 0xFF405CE6;
        outline = dark ? 0xFF303948 : 0xFFE1E5EC;
        heroStart = dark ? 0xFF25345D : 0xFF263FC0;
        heroEnd = dark ? 0xFF18233E : 0xFF526BEE;
    }

    private void configureSystemBars() {
        Window w = getWindow();
        w.setStatusBarColor(background);
        w.setNavigationBarColor(background);
        boolean light = background == 0xFFF4F5F8;
        int flags = light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0;
        if (Build.VERSION.SDK_INT >= 26 && light) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        w.getDecorView().setSystemUiVisibility(flags);
    }

    private void render(int targetPage, boolean animate) {
        page = targetPage;
        if (root == null) {
            root = new FrameLayout(this);
            root.setBackgroundColor(background);
            pageHost = new LinearLayout(this);
            pageHost.setOrientation(LinearLayout.VERTICAL);
            root.addView(pageHost, new FrameLayout.LayoutParams(-1, -1));
            setContentView(root);
        }
        pageHost.removeAllViews();
        View content;
        if (page == PAGE_HOME) content = homePage();
        else if (page == PAGE_DEVICES) content = devicesPage();
        else content = settingsPage();

        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(-1, 0, 1);
        pageHost.addView(content, contentLp);
        pageHost.addView(bottomBar());
        if (animate) {
            content.setAlpha(0f);
            content.setTranslationY(dp(12));
            content.animate().alpha(1f).translationY(0f).setDuration(240)
                    .setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    private View homePage() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        LinearLayout body = column();
        body.setPadding(dp(22), dp(22), dp(22), dp(26));
        scroll.addView(body);

        LinearLayout top = row();
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = label("BT  /  CONTROL", 11, accent, true);
        brand.setLetterSpacing(.16f);
        top.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        TextView settings = iconButton("⚙", "Настройки");
        top.addView(settings, new LinearLayout.LayoutParams(dp(46), dp(46)));
        settings.setOnClickListener(v -> render(PAGE_SETTINGS, true));
        body.addView(top);

        TextView heading = label("Тишина\nпо твоим правилам.", 31, textPrimary, true);
        heading.setLineSpacing(dp(1), 1f);
        LinearLayout.LayoutParams headingLp = lp(-1, -2);
        headingLp.topMargin = dp(26);
        body.addView(heading, headingLp);
        TextView intro = label("Контроль кнопок Bluetooth-гарнитуры", 14, textSecondary, false);
        LinearLayout.LayoutParams introLp = lp(-1, -2);
        introLp.topMargin = dp(9);
        introLp.bottomMargin = dp(24);
        body.addView(intro, introLp);

        LinearLayout hero = column();
        hero.setPadding(dp(20), dp(20), dp(20), dp(20));
        hero.setBackground(gradient(heroStart, heroEnd, dp(26)));
        LinearLayout.LayoutParams heroLp = lp(-1, -2);
        body.addView(hero, heroLp);

        LinearLayout heroTop = row();
        heroTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView stateLabel = label("ЗАЩИТА КОМАНД", 11, 0xFFDCE4FF, true);
        stateLabel.setLetterSpacing(.12f);
        heroTop.addView(stateLabel, new LinearLayout.LayoutParams(0, -2, 1));
        boolean enabled = prefs.getBoolean(SelectionProvider.KEY_ENABLED, false);
        TextView statePill = pill(enabled ? "АКТИВНА" : "ВЫКЛЮЧЕНА",
                enabled ? 0xFFBFF4D0 : 0xFFD9DEEF, 0x33202A50);
        heroTop.addView(statePill);
        hero.addView(heroTop);

        TextView heroTitle = label(enabled ? "Команды заблокированы" : "Управляй без помех",
                23, 0xFFFFFFFF, true);
        LinearLayout.LayoutParams heroTitleLp = lp(-1, -2);
        heroTitleLp.topMargin = dp(23);
        hero.addView(heroTitle, heroTitleLp);
        TextView heroCopy = label(enabled
                ? "Кнопки выбранной гарнитуры не управляют воспроизведением."
                : "Включи фильтр, чтобы отключить команды выбранной гарнитуры.",
                13, 0xFFDCE4FF, false);
        heroCopy.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams copyLp = lp(-1, -2);
        copyLp.topMargin = dp(7);
        hero.addView(heroCopy, copyLp);

        FilterToggle toggle = new FilterToggle(this, enabled);
        LinearLayout.LayoutParams toggleLp = lp(-1, dp(62));
        toggleLp.topMargin = dp(21);
        hero.addView(toggle, toggleLp);
        toggle.setOnClickListener(v -> {
            boolean next = !prefs.getBoolean(SelectionProvider.KEY_ENABLED, false);
            String address = prefs.getString(SelectionProvider.KEY_ADDRESS, "");
            if (next && address.isEmpty()) {
                showMessage("Сначала выбери гарнитуру");
                render(PAGE_DEVICES, true);
                return;
            }
            prefs.edit().putBoolean(SelectionProvider.KEY_ENABLED, next).apply();
            getContentResolver().notifyChange(SelectionProvider.URI, null);
            render(PAGE_HOME, true);
        });

        sectionHeader(body, "Подключённое устройство", "Именно для него действует фильтр.");
        String selectedAddress = prefs.getString(SelectionProvider.KEY_ADDRESS, "");
        BluetoothDevice selected = findDevice(selectedAddress);
        LinearLayout deviceCard = row();
        deviceCard.setGravity(Gravity.CENTER_VERTICAL);
        deviceCard.setPadding(dp(16), dp(15), dp(14), dp(15));
        deviceCard.setBackground(roundRect(surface, outline, dp(22)));
        body.addView(deviceCard, lp(-1, -2));
        TextView deviceGlyph = label("◉", 26, accent, true);
        deviceGlyph.setGravity(Gravity.CENTER);
        deviceCard.addView(deviceGlyph, new LinearLayout.LayoutParams(dp(48), dp(48)));
        LinearLayout deviceInfo = column();
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(0, -2, 1);
        infoLp.leftMargin = dp(12);
        deviceCard.addView(deviceInfo, infoLp);
        deviceInfo.addView(label(selected == null
                ? (selectedAddress.isEmpty() ? "Устройство не выбрано" : "Сохранённое устройство")
                : safeName(selected), 15, textPrimary, true));
        TextView address = label(selectedAddress.isEmpty() ? "Добавь гарнитуру" : selectedAddress,
                11, textSecondary, false);
        LinearLayout.LayoutParams addressLp = lp(-1, -2);
        addressLp.topMargin = dp(4);
        deviceInfo.addView(address, addressLp);
        TextView arrow = label("›", 28, textSecondary, false);
        deviceCard.addView(arrow);
        deviceCard.setOnClickListener(v -> render(PAGE_DEVICES, true));

        LinearLayout summary = row();
        summary.setPadding(dp(2), dp(20), dp(2), 0);
        body.addView(summary);
        summary.addView(metric("01", "Выбранное устройство"), new LinearLayout.LayoutParams(0, -2, 1));
        summary.addView(metric("02", "Фильтр команд"), new LinearLayout.LayoutParams(0, -2, 1));
        return scroll;
    }

    private View devicesPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = column();
        body.setPadding(dp(22), dp(24), dp(22), dp(28));
        scroll.addView(body);
        pageHeader(body, "Устройства", "Выбери гарнитуру, для которой нужен фильтр.");
        LinearLayout action = row();
        action.setGravity(Gravity.CENTER_VERTICAL);
        TextView count = label(devices.size() + " СОПРЯЖЁННЫХ", 11, textSecondary, true);
        count.setLetterSpacing(.1f);
        action.addView(count, new LinearLayout.LayoutParams(0, -2, 1));
        TextView refresh = smallAction("Обновить");
        action.addView(refresh);
        refresh.setOnClickListener(v -> loadDevicesIntoPage());
        LinearLayout.LayoutParams actionLp = lp(-1, -2);
        actionLp.topMargin = dp(24);
        actionLp.bottomMargin = dp(10);
        body.addView(action, actionLp);

        LinearLayout list = column();
        list.setBackground(roundRect(surface, outline, dp(22)));
        list.setClipToOutline(true);
        body.addView(list, lp(-1, -2));
        populateDeviceRows(list);

        TextView note = label("Выбор сохраняется сразу. Фильтр не затрагивает другие устройства.",
                12, textSecondary, false);
        note.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams noteLp = lp(-1, -2);
        noteLp.topMargin = dp(16);
        body.addView(note, noteLp);
        return scroll;
    }

    private void populateDeviceRows(LinearLayout list) {
        list.removeAllViews();
        if (devices.isEmpty()) {
            LinearLayout empty = column();
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(34), dp(24), dp(34));
            empty.addView(label("⌁", 34, accent, true));
            TextView title = label("Пока пусто", 17, textPrimary, true);
            LinearLayout.LayoutParams titleLp = lp(-1, -2);
            titleLp.topMargin = dp(10);
            title.setGravity(Gravity.CENTER);
            empty.addView(title, titleLp);
            TextView desc = label("Сначала подключи гарнитуру в настройках Bluetooth телефона.",
                    13, textSecondary, false);
            desc.setGravity(Gravity.CENTER);
            desc.setLineSpacing(dp(3), 1f);
            LinearLayout.LayoutParams descLp = lp(-1, -2);
            descLp.topMargin = dp(6);
            empty.addView(desc, descLp);
            list.addView(empty);
            return;
        }
        String selected = prefs.getString(SelectionProvider.KEY_ADDRESS, "");
        for (int i = 0; i < devices.size(); i++) {
            BluetoothDevice device = devices.get(i);
            boolean active = device.getAddress().equalsIgnoreCase(selected);
            LinearLayout item = row();
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(16), dp(14), dp(16), dp(14));
            list.addView(item, lp(-1, -2));
            TextView glyph = label("◉", 22, active ? accent : textSecondary, true);
            item.addView(glyph, new LinearLayout.LayoutParams(dp(38), dp(42)));
            LinearLayout details = column();
            LinearLayout.LayoutParams detailsLp = new LinearLayout.LayoutParams(0, -2, 1);
            detailsLp.leftMargin = dp(9);
            item.addView(details, detailsLp);
            details.addView(label(safeName(device), 14, textPrimary, true));
            TextView mac = label(device.getAddress(), 11, textSecondary, false);
            LinearLayout.LayoutParams macLp = lp(-1, -2);
            macLp.topMargin = dp(3);
            details.addView(mac, macLp);
            TextView marker = label(active ? "✓" : "○", 20, active ? accent : textSecondary, true);
            item.addView(marker);
            item.setOnClickListener(v -> {
                prefs.edit().putString(SelectionProvider.KEY_ADDRESS,
                        device.getAddress().toUpperCase(Locale.ROOT)).apply();
                getContentResolver().notifyChange(SelectionProvider.URI, null);
                render(PAGE_DEVICES, true);
            });
            if (i < devices.size() - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(outline);
                LinearLayout.LayoutParams dividerLp = lp(-1, dp(1));
                dividerLp.leftMargin = dp(16);
                dividerLp.rightMargin = dp(16);
                list.addView(divider, dividerLp);
            }
        }
    }

    private View settingsPage() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout body = column();
        body.setPadding(dp(22), dp(24), dp(22), dp(30));
        scroll.addView(body);
        pageHeader(body, "Настройки", "Настрой приложение под себя.");
        sectionHeader(body, "Внешний вид", "Тема интерфейса");
        LinearLayout themes = column();
        themes.setBackground(roundRect(surface, outline, dp(22)));
        themes.setClipToOutline(true);
        body.addView(themes, lp(-1, -2));
        int current = prefs.getInt(KEY_THEME, THEME_SYSTEM);
        String[] descriptions = {"Следовать настройкам Android", "Светлый фон и контрастный текст",
                "Тёмная палитра", "Чёрный фон для OLED-экранов"};
        for (int i = 0; i < themeNames.length; i++) {
            final int choice = i;
            LinearLayout item = row();
            item.setGravity(Gravity.CENTER_VERTICAL);
            item.setPadding(dp(16), dp(13), dp(16), dp(13));
            themes.addView(item, lp(-1, -2));
            LinearLayout texts = column();
            item.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
            texts.addView(label(themeNames[i], 14, textPrimary, true));
            TextView desc = label(descriptions[i], 11, textSecondary, false);
            LinearLayout.LayoutParams descLp = lp(-1, -2);
            descLp.topMargin = dp(3);
            texts.addView(desc, descLp);
            TextView check = label(current == i ? "●" : "○", 19,
                    current == i ? accent : textSecondary, true);
            item.addView(check);
            item.setOnClickListener(v -> {
                prefs.edit().putInt(KEY_THEME, choice).apply();
                applyPalette();
                configureSystemBars();
                render(PAGE_SETTINGS, true);
            });
            if (i < themeNames.length - 1) {
                View divider = new View(this);
                divider.setBackgroundColor(outline);
                LinearLayout.LayoutParams dividerLp = lp(-1, dp(1));
                dividerLp.leftMargin = dp(16);
                dividerLp.rightMargin = dp(16);
                themes.addView(divider, dividerLp);
            }
        }

        sectionHeader(body, "О фильтре", "Как работает приложение");
        LinearLayout info = column();
        info.setPadding(dp(18), dp(17), dp(18), dp(17));
        info.setBackground(roundRect(surface, outline, dp(22)));
        body.addView(info, lp(-1, -2));
        info.addView(label("Точечная фильтрация", 15, textPrimary, true));
        TextView copy = label("Фильтр блокирует команды выбранной Bluetooth-гарнитуры. "
                + "Аудиопоток и управление громкостью телефона сохраняются.", 13, textSecondary, false);
        copy.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams copyLp = lp(-1, -2);
        copyLp.topMargin = dp(8);
        info.addView(copy, copyLp);
        TextView version = label("BLUETOOTH MEDIA KEY FILTER  ·  0.1.0", 10, textSecondary, true);
        version.setLetterSpacing(.08f);
        LinearLayout.LayoutParams versionLp = lp(-1, -2);
        versionLp.topMargin = dp(22);
        body.addView(version, versionLp);
        return scroll;
    }

    private View bottomBar() {
        LinearLayout bar = row();
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(12), dp(9), dp(12), dp(10));
        bar.setBackgroundColor(surface);
        String[] names = {"Обзор", "Устройства", "Настройки"};
        String[] icons = {"⌂", "◉", "⚙"};
        int[] pages = {PAGE_HOME, PAGE_DEVICES, PAGE_SETTINGS};
        for (int i = 0; i < names.length; i++) {
            final int target = pages[i];
            boolean selected = page == target;
            LinearLayout item = column();
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(8), dp(5), dp(8), dp(4));
            bar.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
            TextView icon = label(icons[i], 20, selected ? accent : textSecondary, true);
            icon.setGravity(Gravity.CENTER);
            item.addView(icon);
            TextView name = label(names[i], 10, selected ? accent : textSecondary, selected);
            name.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams nameLp = lp(-1, -2);
            nameLp.topMargin = dp(2);
            item.addView(name, nameLp);
            item.setOnClickListener(v -> { if (page != target) render(target, true); });
        }
        return bar;
    }

    private void pageHeader(LinearLayout body, String title, String subtitle) {
        TextView eyebrow = label("BT  /  CONTROL", 10, accent, true);
        eyebrow.setLetterSpacing(.15f);
        body.addView(eyebrow);
        TextView heading = label(title, 30, textPrimary, true);
        LinearLayout.LayoutParams headingLp = lp(-1, -2);
        headingLp.topMargin = dp(13);
        body.addView(heading, headingLp);
        TextView sub = label(subtitle, 14, textSecondary, false);
        sub.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams subLp = lp(-1, -2);
        subLp.topMargin = dp(7);
        body.addView(sub, subLp);
    }

    private void sectionHeader(LinearLayout parent, String title, String subtitle) {
        TextView heading = label(title, 17, textPrimary, true);
        LinearLayout.LayoutParams headingLp = lp(-1, -2);
        headingLp.topMargin = dp(25);
        parent.addView(heading, headingLp);
        TextView sub = label(subtitle, 12, textSecondary, false);
        LinearLayout.LayoutParams subLp = lp(-1, -2);
        subLp.topMargin = dp(4);
        subLp.bottomMargin = dp(11);
        parent.addView(sub, subLp);
    }

    private View metric(String number, String caption) {
        LinearLayout box = column();
        TextView n = label(number, 11, accent, true);
        box.addView(n);
        TextView c = label(caption, 11, textSecondary, false);
        LinearLayout.LayoutParams cLp = lp(-1, -2);
        cLp.topMargin = dp(4);
        box.addView(c, cLp);
        return box;
    }

    private TextView iconButton(String glyph, String description) {
        TextView view = label(glyph, 21, textPrimary, false);
        view.setGravity(Gravity.CENTER);
        view.setContentDescription(description);
        view.setBackground(roundRect(surface, outline, dp(16)));
        return view;
    }

    private TextView smallAction(String value) {
        TextView view = label(value, 12, accent, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(14), dp(9), dp(14), dp(9));
        view.setBackground(roundRect(surfaceAlt, outline, dp(14)));
        return view;
    }

    private TextView pill(String value, int color, int fill) {
        TextView view = label(value, 9, color, true);
        view.setLetterSpacing(.08f);
        view.setPadding(dp(10), dp(7), dp(10), dp(7));
        view.setBackground(roundRect(fill, fill, dp(20)));
        return view;
    }

    private LinearLayout column() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        return v;
    }

    private LinearLayout row() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.HORIZONTAL);
        return v;
    }

    private TextView label(String value, int size, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextSize(size);
        v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        else v.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        return v;
    }

    private GradientDrawable roundRect(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        if (stroke != color) d.setStroke(dp(1), stroke);
        return d;
    }

    private GradientDrawable gradient(int start, int end, int radius) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{start, end});
        d.setCornerRadius(radius);
        return d;
    }

    private LinearLayout.LayoutParams lp(int width, int height) {
        return new LinearLayout.LayoutParams(width, height);
    }

    private BluetoothDevice findDevice(String address) {
        if (address == null || address.isEmpty()) return null;
        for (BluetoothDevice d : devices)
            if (d.getAddress().equalsIgnoreCase(address)) return d;
        return null;
    }

    private String safeName(BluetoothDevice device) {
        try {
            String name = device.getName();
            return name == null || name.trim().isEmpty() ? "Без названия" : name;
        } catch (SecurityException e) {
            return "Bluetooth-устройство";
        }
    }

    private void ensureBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_BT);
        } else {
            loadDevicesIntoPage();
        }
    }

    private void loadDevicesIntoPage() {
        devices.clear();
        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_BT);
            return;
        }
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            showMessage("Bluetooth-адаптер не найден");
            if (page == PAGE_DEVICES) render(PAGE_DEVICES, true);
            return;
        }
        try {
            devices.addAll(adapter.getBondedDevices());
            devices.sort(Comparator.comparing(d -> safeName(d).toLowerCase(Locale.ROOT)));
        } catch (SecurityException e) {
            showMessage("Нет разрешения Bluetooth Connect");
        }
        if (page == PAGE_DEVICES) render(PAGE_DEVICES, true);
    }

    private void showMessage(String value) {
        Toast.makeText(this, value, Toast.LENGTH_SHORT).show();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_BT) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadDevicesIntoPage();
            } else showMessage("Разрешение Bluetooth Connect необходимо для списка устройств");
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + .5f);
    }

    private final class FilterToggle extends View {
        private final Paint paint = new Paint(3);
        private boolean checked;
        private float position;
        FilterToggle(Activity context, boolean checked) {
            super(context);
            this.checked = checked;
            this.position = checked ? 1f : 0f;
            setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            setContentDescription(checked ? "Отключить фильтр" : "Включить фильтр");
            setFocusable(true);
            setClickable(true);
        }
        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float h = getHeight();
            float trackH = dp(48);
            float top = (h - trackH) / 2f;
            float left = dp(2), right = getWidth() - dp(2);
            paint.setColor(checked ? 0xFFDFE7FF : 0x22FFFFFF);
            canvas.drawRoundRect(left, top, right, top + trackH, dp(18), dp(18), paint);
            paint.setColor(checked ? 0xFF263F9E : 0xFFFFFFFF);
            float radius = dp(17);
            float thumbX = left + radius + dp(6) + position * (right - left - dp(2 * 17 + 12));
            canvas.drawCircle(thumbX, h / 2f, radius, paint);
            paint.setColor(checked ? 0xFF172B78 : 0xFF202A3E);
            paint.setTextSize(dp(14));
            paint.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            String text = checked ? "Фильтр включён" : "Включить фильтр";
            float textX = checked ? dp(58) : dp(18);
            canvas.drawText(text, textX, h / 2f + dp(5), paint);
        }
        @Override public boolean performClick() {
            super.performClick();
            checked = !checked;
            setContentDescription(checked ? "Отключить фильтр" : "Включить фильтр");
            ValueAnimator animator = ValueAnimator.ofFloat(position, checked ? 1f : 0f);
            animator.setDuration(220);
            animator.addUpdateListener(a -> { position = (float) a.getAnimatedValue(); invalidate(); });
            animator.start();
            return true;
        }
    }
}
