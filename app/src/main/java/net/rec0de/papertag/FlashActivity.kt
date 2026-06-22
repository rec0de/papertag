package net.rec0de.papertag

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.util.Log
import android.view.View
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresPermission
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.RecyclerView
import java.util.Collections
import kotlin.collections.set

class FlashActivity : AppCompatActivity() {

    private var scanning = false
    private val SCAN_PERIOD: Long = 2000

    private val foundTags = mutableMapOf<String, ScanResult>()
    lateinit var img: SavedImage

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_flash)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        if(intent.hasExtra("savedImg")) {
            img = SavedImage.read(intent.getStringExtra("savedImg")!!)
            Log.d("FlashActivity", "got saved image $img")
        }
        else
            throw Exception("FlashActivity expects saved image extra")

        setupBluetooth()
    }

    fun setupBluetooth() {
        requestBluetoothPermissions()

        if(checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED)
            return

        val bluetoothManager: BluetoothManager = getSystemService(BluetoothManager::class.java)
        val bluetoothAdapter = bluetoothManager.adapter
        val bluetoothLeScanner = bluetoothAdapter.bluetoothLeScanner

        if (!bluetoothAdapter.isEnabled) {
            throw Exception("Bluetooth unavailable")
        }

        if (!scanning) { // Stops scanning after a pre-defined scan period.
            val scanFilter = ScanFilter.Builder()
                //.setServiceUuid(ParcelUuid(UUID.fromString("00010203-0405-0607-0809-0a0b0c0d1912")))
                .build()

            val scanSettings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()

            Handler(this.mainLooper).postDelayed({ scanning = false; bluetoothLeScanner.stopScan(leScanCallback) }, SCAN_PERIOD)
            scanning = true
            bluetoothLeScanner.startScan(Collections.singletonList(scanFilter), scanSettings, leScanCallback)
        } else {
            scanning = false
            bluetoothLeScanner.stopScan(leScanCallback)
        }
    }

    private fun requestBluetoothPermissions() {
        val permissions = arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)

        val deniedPermissions = permissions.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }

        if (deniedPermissions.isNotEmpty()) {
            requestPermissionLauncher.launch(deniedPermissions.toTypedArray())
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        setupBluetooth()
    }

    private val leScanCallback: ScanCallback = object : ScanCallback() {
        @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            super.onScanResult(callbackType, result)
            if(!result.device.address.startsWith("FF:FF"))
                return

            Log.d("BLETag", "found device ${result.device.address} ${result.device.name}")
            foundTags[BLEDisplay.friendlyName(result.device.name)] = result

            val list = findViewById<RecyclerView>(R.id.lstDevices)
            list.swapAdapter(DeviceAdapter(foundTags.toList(), this@FlashActivity), true)
        }
    }
}