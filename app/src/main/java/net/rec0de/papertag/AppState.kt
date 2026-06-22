package net.rec0de.papertag

import android.bluetooth.BluetoothDevice
import android.graphics.Bitmap

object AppState {
    var bleDevice: BluetoothDevice? = null
    var deviceName: String = ""
    var manufacturerData: ByteArray = byteArrayOf()

    var height: Int = 296
    var width: Int = 128
    var bitmap: Bitmap? = null
}