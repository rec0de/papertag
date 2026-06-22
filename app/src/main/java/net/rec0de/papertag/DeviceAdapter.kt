package net.rec0de.papertag

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.le.ScanResult
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresPermission
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView


class DeviceAdapter(val devices: List<Pair<String, ScanResult>>, private val parent: FlashActivity) : RecyclerView.Adapter<DeviceAdapter.ItemViewHolder>() {

    class ItemViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.labelDeviceName)
        val card: CardView = view.findViewById(R.id.deviceItem)
        val spinner: ProgressBar = view.findViewById(R.id.progressBar)
        val success: TextView = view.findViewById(R.id.labelSuccess)
        var display: BLEDisplay? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemViewHolder {
        // create a new view
        val adapterLayout = LayoutInflater.from(parent.context)
            .inflate(R.layout.device_item, parent, false)
        return ItemViewHolder(adapterLayout)
    }

    override fun getItemCount() = devices.size

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    override fun onBindViewHolder(holder: ItemViewHolder, position: Int) {
        val item = devices[position]
        holder.name.text = item.first

        if(holder.display != null)
            holder.display?.disconnect()

        holder.card.setOnClickListener {
            holder.spinner.visibility = View.VISIBLE
            AppState.deviceName = item.first
            AppState.bleDevice = item.second.device
            AppState.manufacturerData = item.second.scanRecord!!.getManufacturerSpecificData(20563) ?: byteArrayOf()

            if(ContextCompat.checkSelfPermission(holder.itemView.context,Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
                throw Exception("missing permission")

            holder.display = BLEDisplay(item.second.device, holder.itemView.context)
            Thread {
                holder.display!!.connectAndPush(parent.img) { success ->
                    parent.runOnUiThread {
                        if (success)
                            holder.success.text = "✅"
                        else
                            holder.success.text = "❌"
                        holder.spinner.visibility = View.GONE
                        holder.success.visibility = View.VISIBLE
                    }

                    Handler(Looper.getMainLooper()).postDelayed({
                        parent.finish()
                    }, 600);
                }
            }.start()
        }
    }
}