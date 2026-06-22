package org.signal.imageeditor.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Parcelable
import android.provider.MediaStore
import android.util.Log
import android.view.Menu
import android.view.MenuItem
import android.view.View.GONE
import android.view.View.VISIBLE
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import net.rec0de.papertag.R
import org.signal.imageeditor.app.renderers.UrlRenderer
import org.signal.imageeditor.core.ImageEditorView
import org.signal.imageeditor.core.ImageEditorView.TapListener
import org.signal.imageeditor.core.Renderer
import org.signal.imageeditor.core.RendererContext.Invalidate
import org.signal.imageeditor.core.RendererContext.TypefaceProvider
import org.signal.imageeditor.core.UndoRedoStackListener
import org.signal.imageeditor.core.model.EditorElement
import org.signal.imageeditor.core.model.EditorElement.FindElementPredicate
import org.signal.imageeditor.core.model.EditorModel
import org.signal.imageeditor.core.renderers.MultiLineTextRenderer
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import androidx.core.net.toUri
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.floatingactionbutton.FloatingActionButton
import net.rec0de.papertag.AppState
import net.rec0de.papertag.Ditherer
import net.rec0de.papertag.MainActivity
import net.rec0de.papertag.ViewImageActivity
import net.rec0de.papertag.bitmage.hex
import org.signal.imageeditor.app.renderers.UriRenderer

class ImageEditorMainActivity : AppCompatActivity() {
    private lateinit var imageEditorView: ImageEditorView

    private val typefaceProvider =
        TypefaceProvider { context: Context?, renderer: Renderer?, invalidate: Invalidate? ->
            Typeface.Builder("")
                .setFallback("sans-serif")
                .setWeight(900)
                .build()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.ie_main_activity)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        imageEditorView = findViewById(R.id.image_editor)
        imageEditorView.setTypefaceProvider(typefaceProvider)

        val model: EditorModel? = if(intent?.action == Intent.ACTION_SEND && intent.type?.startsWith("image/") == true) {
            val uri = intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            val model = EditorModel.createForWallpaperEditing(AppState.width.toFloat()/ AppState.height, 0x00000000)
            val image = EditorElement(UriRenderer(uri))
            image.flags.setSelectable(false).persist()
            model.addElement(image)
            model
        }
        else
            initialModel()

        val confirmBtn = findViewById<FloatingActionButton>(R.id.btnConfirm)
        confirmBtn.setOnClickListener {
            if(imageEditorView.model.isCropping)
                imageEditorView.model.doneCrop()

            val bitmap = imageEditorView.model.render(this, typefaceProvider)
            AppState.bitmap = Ditherer.scale(bitmap, AppState.height, AppState.width)

            val myIntent = Intent(this, ViewImageActivity::class.java)
            this.startActivity(myIntent)
        }

        imageEditorView.model = model

        imageEditorView.setTapListener(object : TapListener {
            override fun onEntityDown(editorElement: EditorElement?) {
                Log.d("ALAN", "Entity down $editorElement")
            }

            override fun onEntitySingleTap(editorElement: EditorElement?) {
                Log.d("ALAN", "Entity single tapped $editorElement")
            }

            override fun onEntityDoubleTap(editorElement: EditorElement) {
                Log.d("ALAN", "Entity double tapped $editorElement")
                if (editorElement.renderer is MultiLineTextRenderer) {
                    imageEditorView.startTextEditing(editorElement)
                } else {
                    imageEditorView.deleteElement(editorElement)
                }
            }
        })
    }

    public override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable("MODEL", imageEditorView.model)
    }

    companion object {
        private const val TAG = "IEMainActivity"

        private fun initialModel(): EditorModel {
            val model = EditorModel.create(-0x1000000)

            val image =
                EditorElement(UrlRenderer("https://cdn.aarp.net/content/dam/aarp/home-and-family/your-home/2018/06/1140-house-inheriting.imgcache.rev68c065601779c5d76b913cf9ec3a977e.jpg"))
            image.flags.setSelectable(false).persist()
            model.addElement(image)

            val elementH = EditorElement(
                MultiLineTextRenderer(
                    "Hello, World!",
                    -0xffff01,
                    MultiLineTextRenderer.Mode.REGULAR
                )
            )
            //elementH.getLocalMatrix().postScale(0.2f, 0.2f);
            model.addElement(elementH)

            return model
        }
    }
}