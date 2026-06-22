package net.rec0de.papertag

import android.annotation.SuppressLint
import android.content.Context
import java.util.UUID
import androidx.core.content.edit

@SuppressLint("StaticFieldLeak")
object Storage {

    fun getImageList(context: Context): List<Pair<String,SavedImage>> {
        val uuids = getKey(context, "uuids")?.split("|") ?: emptyList()
        return uuids.map { Pair(it, SavedImage.read(getKey(context, it)!!)) }
    }

    fun saveImage(context: Context, img: SavedImage) {
        val uuids = (getKey(context, "uuids")?.split("|") ?: emptyList()).toMutableList()
        val uuid = UUID.randomUUID().toString()
        uuids.add(uuid)
        setKey(context, "uuids", uuids.joinToString("|"))

        saveImage(context, img, uuid)
    }

    fun saveImage(context: Context, img: SavedImage, uuid: String) {
        val blob = img.serialize()
        setKey(context, uuid, blob)
    }

    fun deleteImage(context: Context, uuid: String) {
        val uuids = (getKey(context, "uuids")?.split("|") ?: emptyList()).toMutableList()
        uuids.remove(uuid)
        setKey(context, "uuids", uuids.joinToString("|"))

        context.getSharedPreferences("$appID.prefs", Context.MODE_PRIVATE).edit {
            remove(uuid)
        }
    }

    private const val appID = "net.rec0de.papertag"

    private fun getKey(context: Context, type: String): String? {
        return context.getSharedPreferences("$appID.prefs", Context.MODE_PRIVATE).getString(type, null)
    }

    private fun setKey(context: Context, type: String, value: String) {
        context.getSharedPreferences("$appID.prefs", Context.MODE_PRIVATE).edit {
            putString(type, value)
        }
    }
}