package net.rec0de.papertag

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import net.rec0de.papertag.bitmage.fromIndex
import net.rec0de.papertag.bitmage.untilIndex
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer


class SavedImage(val height: Int, val width: Int, val bitmap: Bitmap, var whitePoint: Int, var chromaAdjust: Int, var blackPoint: Int) {


    companion object {
        const val TAG = "SavedImage"

        fun read(string: String): SavedImage {
            val bytes = Base64.decode(string, Base64.DEFAULT)
            val header = ByteBuffer.wrap(bytes.untilIndex(7))
            val bitmapBytes = bytes.fromIndex(7)

            val height = header.getShort(0).toInt()
            val width = header.getShort(2).toInt()
            val whitePoint = header.get(4).toUByte().toInt()
            val chromaAdjust = header.get(5).toInt()
            val blackPoint = header.get(6).toUByte().toInt()

            val bitmap = BitmapFactory.decodeByteArray(bitmapBytes, 0, bitmapBytes.size)

            return SavedImage(height, width, bitmap, whitePoint, chromaAdjust, blackPoint)
        }
    }

    constructor(bitmap: Bitmap): this(bitmap.height, bitmap.width, bitmap, 255, 0, 0)

    fun serialize(): String {
        val header = ByteBuffer.allocate(7)
        header.putShort(height.toShort())
        header.putShort(width.toShort())
        header.put(whitePoint.toUByte().toByte())
        header.put(chromaAdjust.toByte())
        header.put(blackPoint.toUByte().toByte())

        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)

        val buf = header.array() + out.toByteArray()
        Log.d(TAG, "Compressed $height x $width image to ${buf.size} B")
        return Base64.encode(buf, Base64.DEFAULT).decodeToString()
    }

    override fun toString() = "${width}x${height} whitePoint $whitePoint blackPoint $blackPoint buf: ${bitmap.width}x${bitmap.height}"
}