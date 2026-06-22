package net.rec0de.papertag

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.util.Log
import androidx.annotation.RequiresPermission
import net.rec0de.papertag.bitmage.ByteOrder
import net.rec0de.papertag.bitmage.fromBytes
import net.rec0de.papertag.bitmage.fromHex
import net.rec0de.papertag.bitmage.fromIndex
import net.rec0de.papertag.bitmage.hex
import net.rec0de.papertag.bitmage.toBytes
import net.rec0de.papertag.bitmage.untilIndex
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID


class BLEDisplay(private val device: BluetoothDevice, private val context: Context) {

    private var gatt: BluetoothGatt? = null
    private var commandCharacteristic: BluetoothGattCharacteristic? = null
    private var imageTransferCharacteristic: BluetoothGattCharacteristic? = null

    private val type = Int.fromBytes(byteArrayOf(AppState.manufacturerData[0], AppState.manufacturerData[4]), ByteOrder.LITTLE)

    var imgBuf = byteArrayOf()

    private var blockSize: Int? = null
    private var sending = false

    private var pushImageOnConnect: SavedImage? = null
    private var successCallback: ((success: Boolean) -> Unit)? = null

    companion object {

        private val a = listOf("Abandoned", "Aching", "Admirable", "Agonizing", "Amazing", "Ancient", "Anxious", "Artificial", "Awful", "Beautiful", "Bitter", "Bleak", "Blue", "Brave", "Bright", "Brilliant", "Broken",  "Calm", "Candid", "Cautious", "Cheerful", "Cold", "Colorful", "Complex", "Crazy", "Creepy", "Crooked", "Cute", "Dangerous", "Daring", "Dark", "Dazzling", "Dead", "Deadly", "Dirty", "Distant", "Dramatic", "Dreamy", "Electric", "Elegant", "Empty", "Enchanted", "Enormous", "Evil", "Fearful", "Fearless", "Filthy", "Flamboyant", "Flawed", "Flawless", "Flowery", "Fluid", "Fragrant", "Gloomy", "Golden", "Gorgeous", "Gray", "Grim", "Grotesque", "Gruesome", "Hidden", "Hideous", "Hollow", "Horrible", "Humble", "Impossible", "Infamous", "Infinite", "Jaded", "Kaleidoscopic", "Lavish", "Light", "Liquid", "Lone", "Lost", "Lucky", "Lustrous", "Mad", "Menacing", "Mysterious", "Naked", "Natural", "Neon", "Nervous", "Nocturnal", "Noisy", "Ordinary", "Pale", "Peaceful", "Perfect", "Piercing", "Pink", "Pretty", "Purple", "Puzzling", "Quiet", "Radiant", "Rare", "Real", "Reckless", "Red", "Rotten", "Royal", "Sacred", "Secret", "Shady", "Shameless", "Shiny", "Shy", "Silent", "Sinful", "Soft", "Somber", "Stormy", "Strange", "Subtle", "Surreal", "Sweet", "Terrible", "Tiny", "Translucent", "True", "Turquoise", "Vibrant", "Vicious", "Violent", "Weird", "Wise")
        private val b = listOf("Bird", "Crackle", "Death", "Discovery", "Evening", "Everything", "Face", "Flower", "Ghost",  "Kiss", "Light", "Machine", "Monster", "Moon", "Myth", "Nightmare", "Noise", "Nothing", "Oracle", "Question", "Rain", "Road", "Sign", "Sky", "Storm", "Thing", "Tower",  "Vision", "Voice", "Window", "World", "Wound")

        fun friendlyName(deviceName: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val hash = digest.digest(deviceName.toByteArray())

            val wordOne = a[hash[0].toInt() and 0x7f]
            val wordTwo = b[hash[1].toInt() and 0x0f]
            return "$wordOne $wordTwo"
        }
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun connect() {
        Log.d("BLEDisplay", "connecting to display type $type")
        gatt = device.connectGatt(context, false, bluetoothGattCallback)
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun connectAndPush(image: SavedImage, callback: ((success: Boolean) -> Unit)) {
        pushImageOnConnect = image
        successCallback = callback
        connect()
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun disconnect() {
        gatt?.disconnect()
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun pushImage(bufBlack: ByteArray, bufRed: ByteArray) {
        imgBuf = bufBlack + bufRed
        requestBlockSize()
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun requestBlockSize() {
        if(commandCharacteristic != null) {
            Log.d("BLEDisplay", "requesting block size")
            gatt?.writeCharacteristic(commandCharacteristic!!, "01".fromHex(), BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        }
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun setImageSize(byteSize: Int) {
        if(commandCharacteristic != null) {
            Log.d("BLEDisplay", "setting image size: $byteSize B")
            val payload = byteArrayOf(2) + byteSize.toBytes(ByteOrder.LITTLE) + byteArrayOf(1)
            gatt?.writeCharacteristic(commandCharacteristic!!, payload, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        }
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun sendImage() {
        if(commandCharacteristic != null && blockSize != null && !sending) {
            Log.d("BLEDisplay", "entering image transfer mode")
            gatt?.writeCharacteristic(commandCharacteristic!!, byteArrayOf(3), BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
        }
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun sendImageBlocks(bytes: ByteArray) {
        if(imageTransferCharacteristic != null && blockSize != null && !sending) {
            sending = true
            Thread {
                var i = 0
                var remaining = bytes
                while(remaining.isNotEmpty()) {
                    val block = if(remaining.size > blockSize!!-4) {
                        val tosend = remaining.untilIndex(blockSize!!-4)
                        remaining = remaining.fromIndex(blockSize!!-4)
                        tosend
                    }
                    else {
                        val tosend = remaining
                        remaining = byteArrayOf()
                        tosend
                    }

                    val payload = i.toBytes(ByteOrder.LITTLE) + block
                    Log.d("BLEDisplay", "sending image block $i ${payload.hex()}")
                    gatt?.writeCharacteristic(imageTransferCharacteristic!!, payload, BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE)
                    Thread.sleep(20)
                    i += 1
                }

                sending = false
                if(successCallback != null)
                    successCallback!!(true)
            }.start()
        }
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    fun handleNotify(value: ByteArray) {
        val opcode = value[0].toInt()

        when(opcode) {
            1 -> {
                val bs = Int.fromBytes(value.fromIndex(1), ByteOrder.LITTLE)
                Log.d("BLEDisplay", "got block size $bs B")
                blockSize = bs
                setImageSize(imgBuf.size)
            }
            2 -> {
                Log.d("BLEDisplay", "got img size ack")
                sendImage()
            }
            5 -> {
                Log.d("BLEDisplay", "got img transfer state ${value.fromIndex(1).hex()}")
                if(value[1].toInt() == 0)
                    sendImageBlocks(imgBuf)
            }
        }
    }

    private val bluetoothGattCallback = object : BluetoothGattCallback() {
        @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
        override fun onConnectionStateChange(gatt: BluetoothGatt?, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                connectedCallback()
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                disconnectedCallback()
            }
        }

        @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            Log.d("BLEDisplay", "got notification ${characteristic.uuid} ${characteristic.value.hex()}")
            handleNotify(characteristic.value)
        }

        override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
            super.onCharacteristicRead(gatt, characteristic, value, status)
            Log.d("BLEDisplay", "read characteristic ${characteristic.uuid} got bytes ${value.hex()}")
        }

        @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
        override fun onServicesDiscovered(gatt: BluetoothGatt?, status: Int) {
            val services = gatt!!.services.joinToString(" "){ it.uuid.toString() }
            Log.d("BLEDisplay", "Discovered services: $services")

            val service = gatt.getService(UUID.fromString("0000fef0-0000-1000-8000-00805f9b34fb"))
            commandCharacteristic = service.getCharacteristic(UUID.fromString("0000FEF1-0000-1000-8000-00805F9B34FB"))
            imageTransferCharacteristic = service.getCharacteristic(UUID.fromString("0000FEF2-0000-1000-8000-00805F9B34FB"))

            gatt.setCharacteristicNotification(commandCharacteristic!!, true);

            val descriptor: BluetoothGattDescriptor = commandCharacteristic!!.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
            gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)

            Thread {
                Thread.sleep(500)
                connectionReady()
            }.start()
        }

        override fun onMtuChanged(gatt: BluetoothGatt?, mtu: Int, status: Int) {
            super.onMtuChanged(gatt, mtu, status)
            Log.d("BLEDisplay", "MTU changed to $mtu status $status")
        }
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    private fun connectionReady() {
        Log.d("BLEDisplay", "connection ready")
        val img = pushImageOnConnect
        if(img != null) {
            val dithered = Ditherer.dither(img)
            val bufs = Ditherer.renderBWR(dithered)
            Log.d("BLEDisplay", "pushing processed image")
            pushImage(bufs.first, bufs.second)
        }
    }

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    private fun connectedCallback() {
        Log.d("BLEDisplay", "Device connected!")
        gatt!!.requestMtu(517)
        gatt!!.discoverServices()
    }

    private fun disconnectedCallback() {
        Log.d("BLEDisplay", "Device disconnected!")
    }
}