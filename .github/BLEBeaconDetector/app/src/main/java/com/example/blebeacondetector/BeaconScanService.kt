package com.example.blebeacondetector

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import java.nio.ByteBuffer
import java.util.UUID

/** Scan state, callbacks, preferences and transitions are serialized on the main looper. */
class BeaconScanService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val tracker = PresenceTracker()
    private var scanner: BluetoothLeScanner? = null
    private var callback: ScanCallback? = null
    private var running = false
    private var scanning = false
    private var scanStarted = 0L
    private var lastAny = 0L
    private var lastRestart = 0L
    private var nextRetry = 0L
    private var retryDelay = 15_000L
    private var lastSummary = 0L
    private var packets = 0
    private var selectedPackets = 0
    private var selectedUuid: String? = null
    private var selectedMajor = -1
    private var selectedMinor = -1
    private var enterMs = 1_000L
    private var exitMs = 60_000L
    private var fast = true
    private var eventNotifications = false
    private var discoveringUntil = 0L
    private var lastRssi: Int? = null
    private var lastWallSeen: Long? = null
    private var lastUiUpdate = 0L
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenOn: Boolean? = null
    private var error: String? = null
    private val power by lazy { getSystemService(POWER_SERVICE) as PowerManager }
    private val manager by lazy { getSystemService(BLUETOOTH_SERVICE) as BluetoothManager }
    private val key: String? get() = selectedUuid?.let { "$it|$selectedMajor|$selectedMinor" }
    private fun now() = SystemClock.elapsedRealtime()
    private fun gap() = if (fast) 5_000L else 20_000L
    private fun log(message: String) = BeaconDiagnostics.log(this, message)

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("beacon_channel", "Monitorowanie beacona", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, NotificationCompat.Builder(this, "beacon_channel")
            .setContentTitle("Monitorowanie beacona aktywne")
            .setContentText("Usługa detekcji BLE działa w tle")
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setOngoing(true).build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        try {
            wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BLEBeaconDetector::WakeLock")
            wakeLock?.setReferenceCounted(false)
            wakeLock?.acquire()
        } catch (e: Exception) { log("WAKE_LOCK: ${e.javaClass.simpleName}") }
        running = true
        tracker.reset(now())
        log("START usługi 1.2")
        handler.post(tick)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_SERVICE") {
            running = false
            log("STOP użytkownika")
            stopSelf()
            return START_NOT_STICKY
        }
        val oldKey = key
        val oldFast = fast
        val prefs = getSharedPreferences("beacon_prefs", MODE_PRIVATE)
        selectedUuid = prefs.getString("selected_uuid", null)
        selectedMajor = prefs.getInt("selected_major", -1)
        selectedMinor = prefs.getInt("selected_minor", -1)
        if (selectedMajor < 0 || selectedMinor < 0) selectedUuid = null
        enterMs = prefs.getLong("enter_tolerance_ms", 1_000L).coerceAtLeast(1_000L)
        exitMs = prefs.getLong("exit_tolerance_ms", 60_000L).coerceAtLeast(1_000L)
        fast = prefs.getBoolean("low_latency_scan_enabled", true)
        eventNotifications = prefs.getBoolean("notifications_enabled", false)
        val time = now()
        if (oldKey != key) {
            tracker.reset(time)
            lastRssi = null
            lastWallSeen = null
            if (!scanning) tracker.suspendObservation()
            log("WYBÓR ${key ?: "brak"}")
        }
        if (intent?.action == "DISCOVERY_SCAN") discoveringUntil = time + 30_000L
        log("USTAWIENIA wejście=${enterMs / 1000}s wyjście=${exitMs / 1000}s szybkie=$fast")
        if (oldFast != fast && scanning) restart("zmiana trybu", time)
        else if (!scanning && nextRetry == 0L && (key != null || discoveringUntil > time)) startScan(time)
        publishSelected()
        return START_STICKY
    }

    private fun permissionsOk(): Boolean =
        checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED &&
        checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    private fun bluetoothReady(): Boolean = try { permissionsOk() && manager.adapter?.isEnabled == true }
        catch (_: Exception) { false }

    private fun startScan(time: Long) {
        if (!running || (key == null && discoveringUntil <= time)) return
        if (!bluetoothReady()) {
            failed("Bluetooth wyłączony lub brak uprawnień", time)
            return
        }
        try {
            val localScanner = manager.adapter?.bluetoothLeScanner
            if (localScanner == null) { failed("Skaner niedostępny", time); return }
            // A non-empty hardware filter enables screen-off scanning; match selected UUID in software.
            val filter = ScanFilter.Builder()
                .setManufacturerData(0x004C, byteArrayOf(0x02, 0x15)).build()
            val settings = ScanSettings.Builder()
                .setScanMode(if (fast) ScanSettings.SCAN_MODE_LOW_LATENCY else ScanSettings.SCAN_MODE_LOW_POWER)
                .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
                .setReportDelay(0L).build()
            val localCallback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    handler.post { if (callback === this && running) process(result) }
                }
                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    handler.post { if (callback === this && running) results.forEach { process(it) } }
                }
                override fun onScanFailed(errorCode: Int) {
                    handler.post { if (callback === this && running) failed("Kod BLE $errorCode", now()) }
                }
            }
            scanner = localScanner
            callback = localCallback
            localScanner.startScan(listOf(filter), settings, localCallback)
            scanning = true
            scanStarted = time
            nextRetry = 0L
            error = null
            tracker.resumeObservation(time)
            log("SKAN start tryb=${if (fast) "szybki" else "oszczędny"}")
        } catch (e: Exception) { failed("Start skanowania: ${e.javaClass.simpleName}", time) }
    }

    private fun stopScan() {
        val old = callback
        callback = null
        try { if (old != null && permissionsOk()) scanner?.stopScan(old) } catch (_: Exception) {}
        scanner = null
        scanning = false
    }

    private fun failed(reason: String, time: Long) {
        stopScan()
        tracker.suspendObservation()
        error = reason
        nextRetry = time + retryDelay
        retryDelay = (retryDelay * 2).coerceAtMost(120_000L)
        log("BŁĄD $reason; próba ponownie za ${(nextRetry - time) / 1000}s; bez BEACON_LOST")
        publishSelected()
    }

    private fun restart(reason: String, time: Long) {
        lastRestart = time
        log("SKAN restart: $reason")
        stopScan()
        // A routine rescan is not an explicit scanner failure. Keep the absence timer.
        startScan(time)
    }

    private fun process(result: ScanResult) {
        val bytes = result.scanRecord?.getManufacturerSpecificData(0x004C) ?: return
        if (bytes.size < 23 || bytes[0] != 0x02.toByte() || bytes[1] != 0x15.toByte()) return
        val time = now()
        val at = result.timestampNanos / 1_000_000L
        // Discard buffered/stale observations instead of giving them a new timestamp.
        if (at < scanStarted || at > time || time - at > 10_000L) return
        val buf = ByteBuffer.wrap(bytes, 2, 16)
        val uuid = UUID(buf.getLong(), buf.getLong()).toString()
        val major = ((bytes[18].toInt() and 255) shl 8) or (bytes[19].toInt() and 255)
        val minor = ((bytes[20].toInt() and 255) shl 8) or (bytes[21].toInt() and 255)
        val observedKey = "$uuid|$major|$minor"
        lastAny = maxOf(lastAny, at)
        packets++
        retryDelay = 15_000L
        if (observedKey == key) {
            selectedPackets++
            tracker.see(at, gap())
            if (tracker.lastSeen == at) {
                lastRssi = result.rssi
                lastWallSeen = System.currentTimeMillis() - (time - at)
            }
            if (time - lastUiUpdate >= 1_000L) { lastUiUpdate = time; publishSelected() }
        } else if (discoveringUntil > time) {
            sendBeacon(uuid, major, minor, result.rssi, System.currentTimeMillis() - (time - at), "DISCOVERY")
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            val time = now()
            val interactive = power.isInteractive
            if (interactive != screenOn) {
                screenOn = interactive
                log("EKRAN ${if (interactive) "włączony" else "wygaszony"}")
            }
            if (scanning && !bluetoothReady()) failed("Bluetooth wyłączony lub brak uprawnień", time)
            if (!scanning && time >= nextRetry && (key != null || discoveringUntil > time)) startScan(time)
            if (scanning && key == null && discoveringUntil <= time) stopScan()
            if (scanning && key != null) {
                val transition = tracker.evaluate(time, enterMs, exitMs, gap())
                if (transition != null) {
                    val action = if (transition == PresenceTracker.State.PRESENT) "BEACON_VISIBLE" else "BEACON_LOST"
                    log("STAN $action; ostatni pakiet=${tracker.lastSeen?.let { (time - it) / 1000 }}s; RSSI=$lastRssi")
                    sendBroadcast(Intent(action).apply {
                        putExtra("source", "BLEBeaconDetector")
                        putExtra("timestamp", System.currentTimeMillis())
                    })
                    if (eventNotifications && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                        val nm = getSystemService(NotificationManager::class.java)
                        nm.notify(2, NotificationCompat.Builder(this@BeaconScanService, "beacon_channel")
                            .setContentTitle(if (transition == PresenceTracker.State.PRESENT) "Beacon w zasięgu" else "Beacon poza zasięgiem")
                            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth).setAutoCancel(true).build())
                    }
                }
                publishSelected()
                // Recover a stalled scanner, but avoid the original 30 s restart loop.
                if (time - maxOf(lastAny, scanStarted) >= 120_000L && time - lastRestart >= 120_000L) {
                    restart("brak jakichkolwiek pakietów iBeacon przez 120 s", time)
                }
            }
            if (time - lastSummary >= 30_000L) {
                lastSummary = time
                log("DIAG skan=$scanning ekran=$interactive pakiety=$packets wybrany=$selectedPackets wiek=${tracker.lastSeen?.let { (time - it) / 1000 }}s RSSI=$lastRssi stan=${tracker.state} błąd=${error ?: "-"}")
                packets = 0
                selectedPackets = 0
            }
            handler.postDelayed(this, 1_000L)
        }
    }

    private fun publishSelected() {
        val uuid = selectedUuid ?: return
        val time = now()
        val status = when {
            error != null -> "ERROR"
            !scanning -> "WAITING"
            tracker.state == PresenceTracker.State.UNKNOWN -> "WAITING"
            tracker.state == PresenceTracker.State.ABSENT -> "ABSENT"
            tracker.lastSeen?.let { time - it > gap() } != false -> "GAP"
            else -> "PRESENT"
        }
        sendBeacon(uuid, selectedMajor, selectedMinor, lastRssi ?: -999, lastWallSeen ?: 0L, status)
    }

    private fun sendBeacon(uuid: String, major: Int, minor: Int, rssi: Int, seen: Long, status: String) {
        sendBroadcast(Intent("BEACON_FOUND").apply {
            setPackage(packageName)
            putExtra("uuid", uuid)
            putExtra("major", major)
            putExtra("minor", minor)
            putExtra("rssi", rssi)
            putExtra("lastSeen", seen)
            putExtra("visible", status == "PRESENT" || status == "GAP")
            putExtra("status", status)
        })
    }

    override fun onDestroy() {
        running = false
        handler.removeCallbacksAndMessages(null)
        stopScan()
        try { if (wakeLock?.isHeld == true) wakeLock?.release() } catch (_: Exception) {}
        log("KONIEC usługi")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
