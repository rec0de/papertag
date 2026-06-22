package net.rec0de.papertag

import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.get
import androidx.core.graphics.set
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import androidx.core.graphics.createBitmap
import kotlin.math.abs
import kotlin.math.floor

object Ditherer {

    fun scale(bitmap: Bitmap, targetHeight: Int, targetWidth: Int): Bitmap {
        val smallBitmap = createBitmap(targetWidth, targetHeight)

        val sourceWidth = bitmap.width
        val sourceHeight = bitmap.height

        for (y in 0 until targetHeight) {
            for(x in 0 until targetWidth) {
                val sx = ((x.toDouble() / targetWidth) * sourceWidth).roundToInt()
                val sy = ((y.toDouble() / targetHeight) * sourceHeight).roundToInt()

                val px = bitmap[sx, sy]
                smallBitmap[x, y] = px
            }
        }

        return smallBitmap
    }

    fun dither(img: SavedImage): Bitmap {

        val bitmap = img.bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val width = bitmap.width
        val height = bitmap.height

        colorAdjust(bitmap, img.whitePoint, img.blackPoint, img.chromaAdjust)

        for (y in 0 until height) {
            for(x in 0 until width) {

                val px = bitmap[x, y]
                val quantized = nearestPaletteColor(px)
                bitmap[x, y] = quantized or 0xff000000.toInt()
                val error = quantizationError(px, quantized)

                if(x != width-1)
                    diffuseError(bitmap, x+1, y, error, 7, 16);

                if(y != height-1) {
                    diffuseError(bitmap, x, y+1, error, 5, 16);

                    if(x != width-1)
                        diffuseError(bitmap, x+1, y+1, error, 1, 16);
                    if(x != 0)
                        diffuseError(bitmap, x-1, y+1, error, 3, 16);
                }
            }
        }

        return bitmap
    }

    private fun colorAdjust(bitmap: Bitmap, whitePoint: Int, blackPoint: Int, saturation: Int) {
        val width = bitmap.width
        val height = bitmap.height

        val effectiveSaturation = ((saturation.toFloat() / 8) + 1)

        for (y in 0 until height) {
            for(x in 0 until width) {

                // contrast adjust
                val color = bitmap[x, y]
                var r = min((max(((color shr 16) and 0xff) - blackPoint, 0).toFloat() / (whitePoint-blackPoint))*255, 255.0f).roundToInt()
                var g = min((max(((color shr 8) and 0xff) - blackPoint, 0).toFloat() / (whitePoint-blackPoint))*255, 255.0f).roundToInt()
                var b = min((max((color and 0xff) - blackPoint, 0).toFloat() / (whitePoint-blackPoint))*255, 255.0f).roundToInt()

                // saturation
                if(effectiveSaturation != 1.0f) {
                    var (h, s, v) = rgbToHSV(r, g, b)
                    s *= effectiveSaturation
                    s = min(1.0f, s)
                    val (nr, ng, nb) = hsvToRGB(h, s, v)
                    r = nr
                    g = ng
                    b = nb
                }

                val packed = (r shl 16) or (g shl 8) or b or 0xff000000.toInt()
                bitmap[x, y] = packed
            }
        }
    }

    private fun rgbToHSV(r: Int, g: Int, b: Int): Triple<Float, Float, Float> {
        val rf = r.toFloat() / 255
        val gf = g.toFloat() / 255
        val bf = b.toFloat() / 255

        val xmax = max(rf, max(gf, bf))
        val xmin = min(rf, min(gf, bf))

        val v = xmax
        val c = xmax - xmin

        val s = if(v == 0.0f) 0.0f else c/v
        val h = when {
            c == 0.0f -> 0.0f
            v == rf -> ((gf-bf)/c) % 6.0f
            v == gf -> ((bf-rf)/c) + 2.0f
            else -> ((rf-gf)/c) + 4.0f
        }

        return Triple((h/6.0f), s, v)
    }

    private fun hsvToRGB(h: Float, s: Float, v: Float): Triple<Int, Int, Int> {

        val i = h * 6.0
        val c = (v * s).toDouble()
        val x = (c * (1 - abs((i % 2) - 1)))
        val m = v - c

        val (rf, gf, bf) = when((floor(i) % 6).roundToInt()) {
            0 -> Triple(c, x, 0.0)
            1 -> Triple(x, c, 0.0)
            2 -> Triple(0.0, c, x)
            3 -> Triple(0.0, x, c)
            4 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }

        return Triple(((rf+m)*255).roundToInt(), ((gf+m)*255).roundToInt(), ((bf+m)*255).roundToInt())
    }

    fun renderBWR(bitmap: Bitmap): Pair<ByteArray, ByteArray> {
        val width = bitmap.width
        val height = bitmap.height

        val bwBuf = ByteArray((height*width)/8)
        val rBuf = ByteArray((height*width)/8)

        for (y in 0 until height) {
            for(x in 0 until width) {
                val px = bitmap[x, y] and 0xffffff
                val idx = (y * width + x) / 8
                val bit = (y * width + x) % 8

                if(px == 0xffffff)
                    bwBuf[idx] = (bwBuf[idx].toInt() or (0x80 shr bit)).toByte()
                else if(px == 0xff0000)
                    rBuf[idx] = (rBuf[idx].toInt() or (0x80 shr bit)).toByte()
            }
        }

        return Pair(bwBuf, rBuf)
    }

    private fun quantizationError(source: Int, quantized: Int): Triple<Int, Int, Int> {
        val rE = ((source shr 16) and 0xff) - ((quantized shr 16) and 0xff)
        val gE = ((source shr 8) and 0xff) - ((quantized shr 8) and 0xff)
        val bE = (source and 0xff) - (quantized and 0xff)

        return Triple(rE, gE, bE)
    }

    private fun nearestPaletteColor(color: Int): Int {
        val b = color and 0xff
        val g = (color shr 8) and 0xff
        val r = (color shr 16) and 0xff

        val blackError = r + g + b
        val whiteError = (255-r) + (255-g) + (255-b)
        val redError = (255-r) + g + b

        return when {
            blackError < whiteError && blackError < redError -> 0x000000
            redError < whiteError && redError < blackError -> 0xff0000
            else -> 0xffffff
        }
    }

    private fun diffuseError(bitmap: Bitmap, x: Int, y: Int, error: Triple<Int, Int, Int>, weight: Int, base: Int) {
        val pixel = bitmap[x, y]

        val b = pixel and 0xff
        val g = (pixel shr 8) and 0xff
        val r = (pixel shr 16) and 0xff

        val newR = clippedAdd(r, ((error.first.toDouble() / base) * weight).roundToInt())
        val newG = clippedAdd(g, ((error.second.toDouble() / base) * weight).roundToInt())
        val newB = clippedAdd(b, ((error.third.toDouble() / base) * weight).roundToInt())

        bitmap[x, y] = Color.rgb(newR, newG, newB)
    }

    private fun clippedAdd(base: Int, bias: Int): Int = max(min(base + bias, 255), 0)
}