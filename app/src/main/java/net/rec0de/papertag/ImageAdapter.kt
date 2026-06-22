package net.rec0de.papertag

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.annotation.RequiresPermission
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView


class ImageAdapter(val images: List<Pair<String,SavedImage>>) : RecyclerView.Adapter<ImageAdapter.ItemViewHolder>() {

    class ItemViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val img: ImageView = view.findViewById(R.id.imgPreview)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ItemViewHolder {
        // create a new view
        val adapterLayout = LayoutInflater.from(parent.context)
            .inflate(R.layout.image_item, parent, false)
        return ItemViewHolder(adapterLayout)
    }

    override fun getItemCount() = images.size

    @RequiresPermission(Manifest.permission.BLUETOOTH_CONNECT)
    override fun onBindViewHolder(holder: ItemViewHolder, position: Int) {
        val (uuid, item) = images[position]

        val dithered = Ditherer.dither(item)

        holder.img.setImageBitmap(dithered)

        holder.img.setOnClickListener {
            val myIntent = Intent(holder.itemView.context, ViewImageActivity::class.java)
            myIntent.putExtra("savedImg", item.serialize())
            myIntent.putExtra("uuid", uuid)
            holder.itemView.context.startActivity(myIntent)
        }
    }
}