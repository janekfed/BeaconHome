package com.example.blebeacondetector

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object BeaconDiagnostics {
    private const val MAX_BYTES = 192_000L
    @Synchronized fun log(context: Context, message: String) {
        try {
            val file = File(context.filesDir, "beacon_log_v12.txt")
            if (file.length() > MAX_BYTES) {
                val keep = file.readLines().takeLast(400)
                file.writeText(keep.joinToString("\n", postfix = "\n"))
            }
            val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            file.appendText("$time | $message\n")
        } catch (_: Exception) { /* diagnostic I/O must not stop monitoring */ }
    }
    @Synchronized fun read(context: Context): String =
        try { File(context.filesDir, "beacon_log_v12.txt").readText() }
        catch (_: Exception) { "Brak zapisów diagnostycznych." }
}
