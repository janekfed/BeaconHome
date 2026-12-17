package com.example.blebeacondetector

import android.Manifest
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.blebeacondetector.ui.theme.BLEBeaconDetectorTheme
import java.text.SimpleDateFormat
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import java.util.*

data class BeaconInfo(
    val uuid: String,
    val major: Int,
    val minor: Int,
    val rssi: Int,
    val lastSeen: Long,
    val visible: Boolean,
    val status: String
) {
    val key: String
        get() = "$uuid|$major|$minor"
}

class MainActivity : ComponentActivity() {

    private val beacons = mutableStateListOf<BeaconInfo>()
    private var selectedBeaconKey by mutableStateOf<String?>(null)
    private var enterToleranceSeconds by mutableStateOf("1")
    private var exitToleranceSeconds by mutableStateOf("60")
    private var notificationsEnabled by mutableStateOf(false)
    private var lowLatencyScanEnabled by mutableStateOf(true)
    private var showDiscovery by mutableStateOf(false)
    private var discoveryStartedAt by mutableLongStateOf(0L)
    private var monitoringRequested by mutableStateOf(false)
    private var showLog by mutableStateOf(false)
    private var logText by mutableStateOf("")

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            requestBackgroundLocationPermission()
            loadSelectedBeacon()
            startBeaconService()
        }

    private val backgroundLocationLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            startBeaconService()
        }

    private val beaconReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val uuid = intent?.getStringExtra("uuid") ?: return
            val major = intent.getIntExtra("major", -1)
            val minor = intent.getIntExtra("minor", -1)
            val rssi = intent.getIntExtra("rssi", -999)
            val lastSeen = intent.getLongExtra("lastSeen", System.currentTimeMillis())

            val visible = intent.getBooleanExtra("visible", false)

            val status = intent.getStringExtra("status") ?: if (visible) "PRESENT" else "WAITING"
            val beacon = BeaconInfo(uuid, major, minor, rssi, lastSeen, visible, status)
            val index = beacons.indexOfFirst { it.key == beacon.key }

            if (index >= 0) {
                beacons[index] = beacon
            } else {
                beacons.add(beacon)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        registerReceiverCompat()
        loadSelectedBeacon()
        loadTolerance()
        loadNotificationSetting()
        loadScanModeSetting()
        requestPermissions()
        requestBatteryOptimizationExemption()

        setContent {
            BLEBeaconDetectorTheme {
                val selected = beacons.firstOrNull { it.key == selectedBeaconKey }
                val discoveryResults = beacons.filter {
                    it.key != selectedBeaconKey && it.lastSeen >= discoveryStartedAt
                }.sortedByDescending { it.rssi }
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Detektor Beacon BLE", style = MaterialTheme.typography.headlineSmall)
                        SelectedBeaconStatus(selectedBeaconKey, selected, monitoringRequested)
                        OutlinedButton(onClick = {
                            logText = BeaconDiagnostics.read(this@MainActivity)
                            showLog = true
                        }, modifier = Modifier.fillMaxWidth()) { Text("Dziennik diagnostyczny") }
                        if (showLog) {
                            AlertDialog(
                                onDismissRequest = { showLog = false },
                                title = { Text("Dziennik diagnostyczny") },
                                text = {
                                    Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                                        Text(logText.lineSequence().toList().takeLast(180).joinToString("\n"),
                                            style = MaterialTheme.typography.bodySmall)
                                    }
                                },
                                confirmButton = {
                                    TextButton(onClick = {
                                        val text = BeaconDiagnostics.read(this@MainActivity)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text)
                                        }
                                        startActivity(Intent.createChooser(share, "Udostępnij dziennik"))
                                    }) { Text("Udostępnij") }
                                },
                                dismissButton = {
                                    Row {
                                        TextButton(onClick = { logText = BeaconDiagnostics.read(this@MainActivity) }) { Text("Odśwież") }
                                        TextButton(onClick = { showLog = false }) { Text("Zamknij") }
                                    }
                                }
                            )
                        }

                        // The selected status remains above the scrollable settings/discovery area.
                        Column(
                            modifier = Modifier.weight(1f).fillMaxWidth()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { startBeaconService() }, modifier = Modifier.weight(1f)) {
                                    Text("Uruchom")
                                }
                                OutlinedButton(onClick = { stopBeaconService() }, modifier = Modifier.weight(1f)) {
                                    Text("Zatrzymaj")
                                }
                            }
                            HorizontalDivider()
                            Text("Ustawienia", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = enterToleranceSeconds,
                                onValueChange = { value ->
                                    enterToleranceSeconds = value.filter { it.isDigit() }.take(8)
                                    enterToleranceSeconds.toLongOrNull()?.let { seconds ->
                                        getSharedPreferences("beacon_prefs", MODE_PRIVATE).edit()
                                            .putLong("enter_tolerance_ms", seconds.coerceAtLeast(1L) * 1000L).apply()
                                        if (monitoringRequested) startBeaconService()
                                    }
                                },
                                label = { Text("Potwierdzenie obecności (s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = exitToleranceSeconds,
                                onValueChange = { value ->
                                    exitToleranceSeconds = value.filter { it.isDigit() }.take(8)
                                    exitToleranceSeconds.toLongOrNull()?.let { seconds ->
                                        getSharedPreferences("beacon_prefs", MODE_PRIVATE).edit()
                                            .putLong("exit_tolerance_ms", seconds.coerceAtLeast(1L) * 1000L).apply()
                                        if (monitoringRequested) startBeaconService()
                                    }
                                },
                                label = { Text("Potwierdzenie utraty sygnału (s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            ToggleSetting("Powiadomienia o zmianie zasięgu", notificationsEnabled) { enabled ->
                                notificationsEnabled = enabled
                                getSharedPreferences("beacon_prefs", MODE_PRIVATE).edit()
                                    .putBoolean("notifications_enabled", enabled).apply()
                                if (monitoringRequested) startBeaconService()
                            }
                            ToggleSetting("Szybkie skanowanie (większe zużycie baterii)", lowLatencyScanEnabled) { enabled ->
                                lowLatencyScanEnabled = enabled
                                getSharedPreferences("beacon_prefs", MODE_PRIVATE).edit()
                                    .putBoolean("low_latency_scan_enabled", enabled).apply()
                                if (monitoringRequested) startBeaconService()
                            }
                            HorizontalDivider()
                            OutlinedButton(
                                onClick = {
                                    if (showDiscovery) showDiscovery = false
                                    else startDiscoveryScan()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (showDiscovery) "Ukryj listę urządzeń" else if (selectedBeaconKey == null) "Wybierz beacon" else "Zmień beacon") }
                            if (showDiscovery) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Text("Wykryte urządzenia: ${discoveryResults.size}")
                                    TextButton(onClick = { startDiscoveryScan() }) { Text("Skanuj ponownie") }
                                }
                                if (discoveryResults.isEmpty()) Text("Oczekiwanie na wyniki skanowania…", style = MaterialTheme.typography.bodySmall)
                                discoveryResults.forEach { beacon ->
                                    BeaconCard(beacon = beacon, onSelect = { saveSelectedBeacon(beacon) })
                                }
                                if (selectedBeaconKey != null) {
                                    TextButton(onClick = { clearSelectedBeacon() }) { Text("Usuń wybór") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun saveSelectedBeacon(beacon: BeaconInfo) {
        selectedBeaconKey = beacon.key
        showDiscovery = false

        getSharedPreferences("beacon_prefs", MODE_PRIVATE)
            .edit()
            .putString("selected_uuid", beacon.uuid)
            .putInt("selected_major", beacon.major)
            .putInt("selected_minor", beacon.minor)
            .apply()

        startBeaconService()
    }

    private fun startDiscoveryScan() {
        discoveryStartedAt = System.currentTimeMillis()
        beacons.removeAll { it.key != selectedBeaconKey }
        showDiscovery = true
        monitoringRequested = true
        val intent = Intent(this, BeaconScanService::class.java).apply {
            action = "DISCOVERY_SCAN"
        }

        ContextCompat.startForegroundService(this, intent)
    }

    private fun loadTolerance() {
        val prefs = getSharedPreferences("beacon_prefs", MODE_PRIVATE)

        val enterMillis = prefs.getLong("enter_tolerance_ms", 1_000L)
        val exitMillis = prefs.getLong("exit_tolerance_ms", 60_000L)

        enterToleranceSeconds = (enterMillis / 1000L).toString()
        exitToleranceSeconds = (exitMillis / 1000L).toString()
    }

    private fun loadNotificationSetting() {
        val prefs = getSharedPreferences("beacon_prefs", MODE_PRIVATE)
        notificationsEnabled = prefs.getBoolean("notifications_enabled", false)
    }

    private fun loadScanModeSetting() {
        val prefs = getSharedPreferences("beacon_prefs", MODE_PRIVATE)
        lowLatencyScanEnabled = prefs.getBoolean("low_latency_scan_enabled", true)
    }

    private fun clearSelectedBeacon() {
        selectedBeaconKey = null

        getSharedPreferences("beacon_prefs", MODE_PRIVATE)
            .edit()
            .remove("selected_uuid")
            .remove("selected_major")
            .remove("selected_minor")
            .apply()

        startBeaconService()
    }

    private fun loadSelectedBeacon() {
        val prefs = getSharedPreferences("beacon_prefs", MODE_PRIVATE)
        val uuid = prefs.getString("selected_uuid", null)
        val major = prefs.getInt("selected_major", -1)
        val minor = prefs.getInt("selected_minor", -1)

        selectedBeaconKey = if (uuid != null && major >= 0 && minor >= 0) {
            "$uuid|$major|$minor"
        } else {
            null
        }
    }

    private fun requestPermissions() {
        val permissions = mutableListOf<String>()

        permissions += Manifest.permission.ACCESS_COARSE_LOCATION
        permissions += Manifest.permission.ACCESS_FINE_LOCATION

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            permissions += Manifest.permission.BLUETOOTH_SCAN
            permissions += Manifest.permission.BLUETOOTH_CONNECT
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions += Manifest.permission.POST_NOTIFICATIONS
        }

        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun requestBackgroundLocationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val fineGranted =
                checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

            val backgroundGranted =
                checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED

            if (fineGranted && !backgroundGranted) {
                backgroundLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
        }
    }

    private fun requestBatteryOptimizationExemption() {
        val powerManager = getSystemService(POWER_SERVICE) as PowerManager

        if (!powerManager.isIgnoringBatteryOptimizations(packageName)) {
            val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }
    }

    private fun startBeaconService() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return
        monitoringRequested = true
        ContextCompat.startForegroundService(
            this,
            Intent(this, BeaconScanService::class.java)
        )
    }

    private fun stopBeaconService() {
        monitoringRequested = false
        val intent = Intent(this, BeaconScanService::class.java).apply {
            action = "STOP_SERVICE"
        }

        ContextCompat.startForegroundService(this, intent)
    }

    private fun registerReceiverCompat() {
        val filter = IntentFilter("BEACON_FOUND")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(beaconReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(beaconReceiver, filter)
        }
    }

    override fun onDestroy() {
        unregisterReceiver(beaconReceiver)
        super.onDestroy()
    }
}

@Composable
private fun SelectedBeaconStatus(key: String?, beacon: BeaconInfo?, monitoringRequested: Boolean) {
    val confirmedVisible = key != null && beacon?.status == "PRESENT" && monitoringRequested
    val confirmedMissing = key != null && beacon?.status == "ABSENT" && monitoringRequested
    val status = when {
        key == null -> "NIE WYBRANO BEACONA"
        !monitoringRequested -> "MONITOROWANIE ZATRZYMANE"
        beacon?.status == "ERROR" -> "BŁĄD SKANOWANIA"
        beacon?.status == "GAP" -> "CHWILOWY BRAK SYGNAŁU"
        confirmedVisible -> "W ZASIĘGU"
        confirmedMissing -> "POZA ZASIĘGIEM"
        else -> "OCZEKIWANIE NA SYGNAŁ"
    }
    val dark = isSystemInDarkTheme()
    val statusColor = when {
        confirmedVisible -> if (dark) Color(0xFF81C784) else Color(0xFF1B5E20)
        confirmedMissing -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val displayName = if (key == "e2c56db5-dffb-48d2-b060-d0f5a71096e0|5|6")
        "PureSounds Beacon" else "Wybrany beacon"
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (key == null) "Nadajnik" else displayName, style = MaterialTheme.typography.titleMedium)
            Text(status, style = MaterialTheme.typography.headlineSmall, color = statusColor)
            if (beacon != null && beacon.lastSeen > 0L) {
                Text("Ostatnia siła sygnału: ${beacon.rssi} dBm")
                Text("Ostatnie wykrycie: ${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(beacon.lastSeen))}",
                    style = MaterialTheme.typography.bodySmall)
            }
            if (key != null && displayName != "PureSounds Beacon") {
                Text(key.substringBefore('|'), style = MaterialTheme.typography.bodySmall)
                Text("Major: ${key.split('|').getOrNull(1) ?: "–"} • Minor: ${key.split('|').getOrNull(2) ?: "–"}",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ToggleSetting(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun BeaconCard(beacon: BeaconInfo, onSelect: () -> Unit) {
    val formatter = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("UUID: ${beacon.uuid}", style = MaterialTheme.typography.bodySmall)
            Text("Major: ${beacon.major} | Minor: ${beacon.minor}")
            Text("Siła sygnału: ${beacon.rssi} dBm")
            Text("Ostatnie wykrycie: ${formatter.format(Date(beacon.lastSeen))}")
            Button(onClick = onSelect, modifier = Modifier.fillMaxWidth()) { Text("Wybierz ten beacon") }
        }
    }
}
