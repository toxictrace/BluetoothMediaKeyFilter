package dev.toxictrace.btmediakeyfilter;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int REQUEST_BT = 10;
    private android.content.SharedPreferences prefs;
    private RadioGroup devicesGroup;
    private CheckBox enabledBox;
    private final List<BluetoothDevice> devices = new ArrayList<>();

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences(SelectionProvider.PREFS, MODE_PRIVATE);
        buildLayout();
        if (Build.VERSION.SDK_INT >= 31 &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQUEST_BT);
        } else {
            loadDevices();
        }
    }

    private void buildLayout() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(18);
        content.setPadding(pad, pad, pad, pad);
        scroll.addView(content);

        TextView title = new TextView(this);
        title.setText("Bluetooth Media Key Filter");
        title.setTextSize(22);
        title.setPadding(0, 0, 0, dp(8));
        content.addView(title);

        TextView description = new TextView(this);
        description.setText("Выберите сопряжённое устройство. Для него будут блокироваться команды AVRCP Play/Pause и другие медиакоманды.");
        description.setTextSize(14);
        content.addView(description);

        enabledBox = new CheckBox(this);
        enabledBox.setText("Включить блокировку для выбранного устройства");
        enabledBox.setChecked(prefs.getBoolean(SelectionProvider.KEY_ENABLED, false));
        enabledBox.setPadding(0, dp(12), 0, dp(8));
        content.addView(enabledBox);

        TextView devicesTitle = new TextView(this);
        devicesTitle.setText("Сопряжённые устройства");
        devicesTitle.setTextSize(18);
        devicesTitle.setPadding(0, dp(12), 0, dp(6));
        content.addView(devicesTitle);

        devicesGroup = new RadioGroup(this);
        devicesGroup.setOrientation(RadioGroup.VERTICAL);
        content.addView(devicesGroup);

        Button refresh = new Button(this);
        refresh.setText("Обновить список");
        refresh.setOnClickListener(v -> loadDevices());
        content.addView(refresh);

        Button save = new Button(this);
        save.setText("Сохранить");
        save.setOnClickListener(v -> saveSelection());
        content.addView(save);

        TextView note = new TextView(this);
        note.setText("Примечание: фильтр использует активное A2DP-устройство. При одновременной работе нескольких AVRCP-устройств выбор источника команды может быть неоднозначным.");
        note.setTextSize(12);
        note.setPadding(0, dp(14), 0, 0);
        content.addView(note);

        setContentView(scroll);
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
            devices.sort(Comparator.comparing(
                    d -> safeName(d).toLowerCase(Locale.ROOT)));

            String selected = prefs.getString(SelectionProvider.KEY_ADDRESS, "");
            int checkedId = -1;
            for (BluetoothDevice device : devices) {
                RadioButton row = new RadioButton(this);
                row.setId(View.generateViewId());
                row.setText(safeName(device) + "\n" + device.getAddress());
                row.setTextSize(14);
                row.setPadding(0, dp(7), 0, dp(7));
                devicesGroup.addView(row);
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
            enabledBox.setChecked(false);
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
                .putBoolean(SelectionProvider.KEY_ENABLED, enabledBox.isChecked())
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

    private void showMessage(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
