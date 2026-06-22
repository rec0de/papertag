package net.rec0de.papertag

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.SeekBar
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.graphics.drawable.toDrawable


class ViewImageActivity : AppCompatActivity() {

    private var isUpdating = false
    private var changedSinceUpdate = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_view_image)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val whitePointSlider = findViewById<SeekBar>(R.id.sliderWhitePoint)
        whitePointSlider.setOnSeekBarChangeListener(WhitePointListener())

        val blackPointSlider = findViewById<SeekBar>(R.id.sliderBlackPoint)
        blackPointSlider.setOnSeekBarChangeListener(BlackPointListener())

        val saturationSlider = findViewById<SeekBar>(R.id.sliderSaturation)
        saturationSlider.setOnSeekBarChangeListener(SaturationListener())

        val deleteButton = findViewById<Button>(R.id.btnDelete)

        if(intent.hasExtra("savedImg")) {
            image = SavedImage.read(intent.getStringExtra("savedImg")!!)
            uuid = intent.getStringExtra("uuid")
            whitePointSlider.progress = image.whitePoint
            blackPointSlider.progress = image.blackPoint
            saturationSlider.progress = image.chromaAdjust
            updateView()

            deleteButton.visibility = View.VISIBLE
            deleteButton.setOnClickListener {
                Storage.deleteImage(this, uuid!!)
                this.finish()
            }
        }
        else if(AppState.bitmap != null) {
            image = SavedImage(AppState.bitmap!!)
            whitePointSlider.progress = image.whitePoint
            blackPointSlider.progress = image.blackPoint
            saturationSlider.progress = image.chromaAdjust
            updateView()
        }

        val btnSave = findViewById<Button>(R.id.btnSave)
        btnSave.setOnClickListener {
            if(uuid == null)
                Storage.saveImage(this, image)
            else
                Storage.saveImage(this, image, uuid!!)
            this.finish()
        }

        val btnFlash = findViewById<Button>(R.id.btnFlash)
        btnFlash.setOnClickListener {
            val myIntent = Intent(this, FlashActivity::class.java)
            myIntent.putExtra("savedImg", image.serialize())
            this.startActivity(myIntent)
        }
    }

    private inner class WhitePointListener: SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(p0: SeekBar?, progress: Int, p2: Boolean) {
            image.whitePoint = progress
            updateView()
        }

        override fun onStartTrackingTouch(p0: SeekBar?) {}
        override fun onStopTrackingTouch(p0: SeekBar?) {}
    }

    private inner class BlackPointListener: SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(p0: SeekBar?, progress: Int, p2: Boolean) {
            image.blackPoint = progress
            updateView()
        }

        override fun onStartTrackingTouch(p0: SeekBar?) {}
        override fun onStopTrackingTouch(p0: SeekBar?) {}
    }

    private inner class SaturationListener: SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(p0: SeekBar?, progress: Int, p2: Boolean) {
            image.chromaAdjust = progress
            updateView()
        }

        override fun onStartTrackingTouch(p0: SeekBar?) {}
        override fun onStopTrackingTouch(p0: SeekBar?) {}
    }

    private lateinit var image: SavedImage
    private var uuid: String? = null

    private fun updateView() {
        if(isUpdating) {
            changedSinceUpdate = true
            return
        }

        isUpdating = true
        Thread {
            val bitmap = Ditherer.dither(image)
            val drawable = bitmap.toDrawable(getResources())
            drawable.isFilterBitmap = false

            runOnUiThread {
                val img = findViewById<ImageView>(R.id.imgDitheredPreview)
                img.setImageDrawable(drawable)
            }
            isUpdating = false
            if(changedSinceUpdate) {
                changedSinceUpdate = false
                updateView()
            }
        }.start()
    }
}