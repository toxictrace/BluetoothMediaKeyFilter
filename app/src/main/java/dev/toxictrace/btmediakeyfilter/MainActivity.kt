package dev.toxictrace.btmediakeyfilter

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

private const val PREF_PENDING_ADDRESS = "pending_address"

private data class PairedDevice(
    val name: String,
    val address: String
)

class MainActivity : ComponentActivity() {
    private val preferences by lazy {
        getSharedPreferences(SelectionProvider.PREFS, MODE_PRIVATE)
    }

    private var pairedDevices by mutableStateOf<List<PairedDevice>>(emptyList())
    private var selectedAddress by mutableStateOf("")
    private var activeAddress by mutableStateOf("")
    private var filteringEnabled by mutableStateOf(false)
    private var hasBluetoothPermission by mutableStateOf(false)
    private var showConfirmation by mutableStateOf(false)
    private var errorMessage by mutableStateOf<String?>(null)
    private var themeMode by mutableStateOf("system")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        activeAddress = preferences.getString(SelectionProvider.KEY_ADDRESS, "").orEmpty()
        selectedAddress = preferences.getString(PREF_PENDING_ADDRESS, activeAddress).orEmpty()
        filteringEnabled = preferences.getBoolean(SelectionProvider.KEY_ENABLED, false)
        themeMode = preferences.getString("theme_mode", "system") ?: "system"

        setContent {
            BtFilterTheme(themeMode) {
                FilterScreen(
                    devices = pairedDevices,
                    selectedAddress = selectedAddress,
                    activeAddress = activeAddress,
                    filteringEnabled = filteringEnabled,
                    errorMessage = errorMessage,
                    onSelectDevice = ::selectDevice,
                    onRefresh = ::refreshDevices,
                    onMainAction = ::handleMainAction,
                    onConfirm = ::confirmFiltering,
                    onDismissConfirmation = { showConfirmation = false },
                    showConfirmation = showConfirmation,
                    themeMode = themeMode,
                    onThemeModeChange = ::persistThemeMode
                )
            }
        }

        ensureBluetoothPermission()
    }

    override fun onResume() {
        super.onResume()
        if (hasBluetoothPermission) refreshDevices()
    }

    private fun ensureBluetoothPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 41)
        } else {
            hasBluetoothPermission = true
            refreshDevices()
        }
    }

    @SuppressLint("MissingPermission")
    private fun refreshDevices() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            hasBluetoothPermission = false
            return
        }

        try {
            val adapter = BluetoothAdapter.getDefaultAdapter()
            pairedDevices = adapter?.bondedDevices
                ?.map { device ->
                    PairedDevice(
                        name = device.name?.takeIf { it.isNotBlank() } ?: "Без названия",
                        address = device.address
                    )
                }
                ?.sortedBy { it.name.lowercase() }
                .orEmpty()
            hasBluetoothPermission = true
            errorMessage = if (adapter == null) "Bluetooth-адаптер не найден." else null
        } catch (_: SecurityException) {
            hasBluetoothPermission = false
            errorMessage = "Нет разрешения на доступ к Bluetooth."
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 41) {
            hasBluetoothPermission =
                grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
            if (hasBluetoothPermission) {
                refreshDevices()
            } else {
                errorMessage = "Разрешение Bluetooth необходимо для списка устройств."
            }
        }
    }

    private fun persistThemeMode(mode: String) {
        themeMode = mode
        preferences.edit().putString("theme_mode", mode).apply()
    }

    private fun selectDevice(device: PairedDevice) {
        selectedAddress = device.address
        preferences.edit().putString(PREF_PENDING_ADDRESS, device.address).apply()
    }

    private fun handleMainAction() {
        if (filteringEnabled && selectedAddress.equals(activeAddress, ignoreCase = true)) {
            preferences.edit().putBoolean(SelectionProvider.KEY_ENABLED, false).apply()
            filteringEnabled = false
            contentResolver.notifyChange(SelectionProvider.URI, null)
        } else {
            showConfirmation = true
        }
    }

    private fun confirmFiltering() {
        if (selectedAddress.isBlank()) return
        preferences.edit()
            .putString(SelectionProvider.KEY_ADDRESS, selectedAddress)
            .putString(PREF_PENDING_ADDRESS, selectedAddress)
            .putBoolean(SelectionProvider.KEY_ENABLED, true)
            .apply()
        activeAddress = selectedAddress
        filteringEnabled = true
        showConfirmation = false
        contentResolver.notifyChange(SelectionProvider.URI, null)
    }
}

@Composable
private fun BtFilterTheme(themeMode: String, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        if (dark) darkColorScheme() else lightColorScheme()
    }
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterScreen(
    devices: List<PairedDevice>,
    selectedAddress: String,
    activeAddress: String,
    filteringEnabled: Boolean,
    errorMessage: String?,
    onSelectDevice: (PairedDevice) -> Unit,
    onRefresh: () -> Unit,
    onMainAction: () -> Unit,
    onConfirm: () -> Unit,
    onDismissConfirmation: () -> Unit,
    showConfirmation: Boolean,
    themeMode: String,
    onThemeModeChange: (String) -> Unit
) {
    val selectedDevice = devices.firstOrNull {
        it.address.equals(selectedAddress, ignoreCase = true)
    }
    val activeDevice = devices.firstOrNull {
        it.address.equals(activeAddress, ignoreCase = true)
    }
    val pendingChange = filteringEnabled &&
        !selectedAddress.equals(activeAddress, ignoreCase = true)
    val buttonText = when {
        filteringEnabled && !pendingChange -> "Отключить фильтрацию"
        pendingChange -> "Применить к выбранной гарнитуре"
        else -> "Включить фильтрацию"
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("BT Filter", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Управление гарнитурой",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Box {
                        var showThemeMenu by remember { mutableStateOf(false) }
                        IconButton(onClick = { showThemeMenu = true }) {
                            Icon(Icons.Filled.Palette, contentDescription = "Тема оформления")
                        }
                        DropdownMenu(
                            expanded = showThemeMenu,
                            onDismissRequest = { showThemeMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Как в системе") },
                                onClick = {
                                    onThemeModeChange("system")
                                    showThemeMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Светлая") },
                                onClick = {
                                    onThemeModeChange("light")
                                    showThemeMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Тёмная") },
                                onClick = {
                                    onThemeModeChange("dark")
                                    showThemeMenu = false
                                }
                            )
                        }
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Обновить список")
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 16.dp)
                ) {
                    Button(
                        onClick = onMainAction,
                        enabled = selectedAddress.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors()
                    ) {
                        Text(buttonText, style = MaterialTheme.typography.labelLarge)
                    }
                    Text(
                        text = when {
                            filteringEnabled && !pendingChange ->
                                "Фильтрация работает для выбранной гарнитуры"
                            pendingChange ->
                                "Текущая фильтрация продолжает работать до подтверждения"
                            else -> "Изменения вступят в силу после подтверждения"
                        },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    ) { insets ->
        Column(
            modifier = Modifier.fillMaxSize().padding(insets)
        ) {
            StatusCard(
                enabled = filteringEnabled,
                pendingChange = pendingChange,
                activeName = activeDevice?.name,
                selectedName = selectedDevice?.name,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        "Твои устройства",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Выбери гарнитуру, для которой нужно отключить команды кнопок.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Сопряжённые устройства",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        devices.size.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (errorMessage != null) {
                item {
                    Text(
                        errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (devices.isEmpty()) {
                item { EmptyDevices() }
            } else {
                items(devices, key = { it.address }) { device ->
                    val selected = device.address.equals(selectedAddress, ignoreCase = true)
                    DeviceRow(
                        device = device,
                        selected = selected,
                        onClick = { onSelectDevice(device) }
                    )
                }
            }
            }
        }
    }

    if (showConfirmation) {
        AlertDialog(
            onDismissRequest = onDismissConfirmation,
            icon = { Icon(Icons.Filled.Shield, contentDescription = null) },
            title = { Text("Включить фильтрацию?") },
            text = {
                Text(
                    "Команды кнопок выбранной гарнитуры будут блокироваться. " +
                        "Воспроизведение и регулировка громкости кнопками телефона сохраняются."
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirm) { Text("Подтвердить") }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirmation) { Text("Отмена") }
            }
        )
    }
}

@Composable
private fun StatusCard(
    enabled: Boolean,
    pendingChange: Boolean,
    activeName: String?,
    selectedName: String?,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val title = when {
        enabled && pendingChange -> "Фильтрация активна"
        enabled -> "Фильтрация включена"
        selectedName != null -> "Гарнитура выбрана"
        else -> "Выбери гарнитуру"
    }
    val description = when {
        enabled && pendingChange ->
            "Сейчас фильтруется: ${activeName ?: "сохранённое устройство"}. " +
                "Подтверди выбор новой гарнитуры."
        enabled ->
            "Команды выбранной гарнитуры блокируются. " +
                "Громкость телефона остаётся доступной."
        selectedName != null ->
            "Подтверди включение фильтрации для $selectedName."
        else ->
            "Фильтрация будет применяться только к одному выбранному устройству."
    }
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) colors.primaryContainer else colors.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (enabled) colors.primary else colors.secondaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    if (enabled) Icons.Filled.CheckCircle else Icons.Filled.Shield,
                    contentDescription = null,
                    tint = if (enabled) colors.onPrimary else colors.onSecondaryContainer,
                    modifier = Modifier.padding(10.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (enabled) colors.onPrimaryContainer else colors.onSurface
                )
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) colors.onPrimaryContainer else colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: PairedDevice,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) colors.secondaryContainer else colors.surfaceContainerLow,
        border = if (selected) null else androidx.compose.foundation.BorderStroke(
            1.dp,
            colors.outlineVariant.copy(alpha = 0.55f)
        )
    ) {
        ListItem(
            headlineContent = {
                Text(
                    device.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium
                )
            },
            supportingContent = {
                Text(device.address, style = MaterialTheme.typography.bodySmall)
            },
            leadingContent = {
                Icon(
                    Icons.Filled.Headphones,
                    contentDescription = null,
                    tint = if (selected) colors.onSecondaryContainer else colors.primary,
                    modifier = Modifier.size(26.dp)
                )
            },
            trailingContent = {
                RadioButton(selected = selected, onClick = null)
            },
            colors = ListItemDefaults.colors(
                containerColor = Color.Transparent
            )
        )
    }
}

@Composable
private fun EmptyDevices() {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Filled.Bluetooth,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(42.dp)
        )
        Text(
            "Нет сопряжённых устройств",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            "Подключи гарнитуру в настройках Bluetooth телефона. Затем обнови список.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
