package com.example.blebeacondetector

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Private endpoint for BluetoothLeScanner's explicit mutable PendingIntent. */
class BeaconScanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "pl.janekfed.beacondetector.SCAN_RESULT") {
            BeaconScanService.deliver(intent)
        }
    }
}
