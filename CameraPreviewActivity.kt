package com.optomaster.myra

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat

/**
 * Visible camera preview only. The user opens this screen and chooses front/back.
 * No background capture, automatic recording, or face identification is performed.
 */
class CameraPreviewActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private var front = false
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) bindCamera() else finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.BLACK)
        }
        val header = TextView(this).apply {
            text = "MYRA CAMERA • LIVE PREVIEW"
            setTextColor(android.graphics.Color.WHITE)
            textSize = 16f
            setPadding(18, 16, 18, 16)
        }
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val switch = Button(this).apply {
            text = "Switch Front / Back"
            setOnClickListener { front = !front; bindCamera() }
        }
        val close = Button(this).apply {
            text = "Close Camera"
            setOnClickListener { finish() }
        }
        controls.addView(switch, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(close, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(header)
        root.addView(previewView, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(controls)
        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            bindCamera()
        } else permission.launch(Manifest.permission.CAMERA)
    }

    private fun bindCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(this, selector, preview)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        runCatching { ProcessCameraProvider.getInstance(this).get().unbindAll() }
        super.onDestroy()
    }
}
