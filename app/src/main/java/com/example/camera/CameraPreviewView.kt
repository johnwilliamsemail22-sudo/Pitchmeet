package com.example.camera

import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.TextSecondary

private const val TAG = "CameraPreviewView"

@Composable
fun CameraPreviewView(
    useFrontCamera: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var cameraUnavailable by remember { mutableStateOf(false) }

    val previewView = remember {
        try {
            PreviewView(context).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to create PreviewView", e)
            cameraUnavailable = true
            null
        }
    }

    if (cameraUnavailable || previewView == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianSurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "You",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
            )
        }
        return
    }

    DisposableEffect(lifecycleOwner, useFrontCamera, previewView) {
        var isDisposed = false
        var providerRef: ProcessCameraProvider? = null

        val cameraProviderFuture = try {
            ProcessCameraProvider.getInstance(context)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed to obtain ProcessCameraProvider", e)
            cameraUnavailable = true
            null
        }

        if (cameraProviderFuture != null) {
            val executor = ContextCompat.getMainExecutor(context)
            cameraProviderFuture.addListener({
                if (isDisposed || !lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                    return@addListener
                }
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    providerRef = cameraProvider
                    val preferredSelector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val cameraSelector = when {
                        cameraProvider.hasCamera(preferredSelector) -> preferredSelector
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                        cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                        else -> {
                            Log.w(TAG, "No cameras available on this device.")
                            cameraUnavailable = true
                            return@addListener
                        }
                    }

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, cameraSelector, preview)
                } catch (e: Throwable) {
                    Log.e(TAG, "Failed to bind CameraX preview", e)
                    cameraUnavailable = true
                }
            }, executor)
        }

        onDispose {
            isDisposed = true
            try {
                providerRef?.unbindAll()
            } catch (e: Exception) {
                Log.w(TAG, "Error unbinding CameraX", e)
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}
