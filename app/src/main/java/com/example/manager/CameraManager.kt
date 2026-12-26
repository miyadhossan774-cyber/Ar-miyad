package com.example.manager

import android.content.Context
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer

/**
 * Manages CameraX rear camera lifecycle, streaming state observation,
 * and safe fallback signaling when camera hardware is missing or busy.
 */
class CameraManager(private val context: Context) {
    private var cameraProvider: ProcessCameraProvider? = null
    private var streamObserver: Observer<PreviewView.StreamState>? = null
    private var observedPreviewView: PreviewView? = null

    fun hasRearCameraHardware(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    fun hasCameraPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun bindRearCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        onStreamStateChanged: (Boolean) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!hasCameraPermission()) {
            onError("Camera permission not granted.")
            return
        }
        if (!hasRearCameraHardware()) {
            onError("No rear camera hardware detected.")
            return
        }

        previewView.implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        previewView.scaleType = PreviewView.ScaleType.FILL_CENTER

        detachStreamObserver()
        val observer = Observer<PreviewView.StreamState> { state ->
            onStreamStateChanged(state == PreviewView.StreamState.STREAMING)
        }
        observedPreviewView = previewView
        streamObserver = observer
        previewView.previewStreamState.observe(lifecycleOwner, observer)

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                        CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        onError("No available camera lens on this device.")
                        return@addListener
                    }
                }

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
            } catch (ex: Exception) {
                onError(ex.localizedMessage ?: "Failed to initialize CameraX rear preview.")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun unbindAll() {
        detachStreamObserver()
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
            // Safe cleanup if provider was already torn down
        }
    }

    private fun detachStreamObserver() {
        val observer = streamObserver
        val view = observedPreviewView
        if (observer != null && view != null) {
            view.previewStreamState.removeObserver(observer)
        }
        streamObserver = null
        observedPreviewView = null
    }
}
