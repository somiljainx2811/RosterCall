package com.somil.rostercall

import android.Manifest
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as GSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.Executors
import kotlin.math.max

fun Context.activity(): ComponentActivity {
    var c: Context = this
    while (c is ContextWrapper) { if (c is ComponentActivity) return c; c = c.baseContext }
    error("No ComponentActivity")
}

/** Shows [content] once the camera permission is granted, otherwise asks for it. */
@Composable fun CameraGate(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
    if (granted) { content(); return }
    Panel {
        T("Camera access", 18, bold = true)
        T("RosterCall needs the camera to recognise and register faces. Frames are analysed on this phone and never uploaded.", 13, muted())
        Button({ launcher.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
        if (asked) {
            T("If nothing happens, allow the camera for RosterCall in the system settings.", 12, muted())
            TextButton({ ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null))) }) {
                Text("Open app settings")
            }
        }
    }
}

/**
 * Live camera preview. [onFrame] gets an upright, un-mirrored bitmap at most every [minGapMs] on a background thread.
 * Frames that arrive while [onFrame] is still running are dropped.
 */
@Composable fun CameraPreview(front: Boolean, modifier: Modifier = Modifier, minGapMs: Long = 200, onFrame: (Bitmap) -> Unit) {
    val ctx = LocalContext.current
    val owner = ctx.activity() as LifecycleOwner
    val frame by rememberUpdatedState(onFrame)
    val view = remember {
        PreviewView(ctx).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    DisposableEffect(front) {
        val executor = Executors.newSingleThreadExecutor()
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            val provider = future.get()
            val ratio = AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
            val previewSel = ResolutionSelector.Builder().setAspectRatioStrategy(ratio).build()
            val analysisSel = ResolutionSelector.Builder().setAspectRatioStrategy(ratio)
                .setResolutionStrategy(ResolutionStrategy(Size(960, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build()
            val preview = Preview.Builder().setResolutionSelector(previewSel).build().also { it.setSurfaceProvider(view.surfaceProvider) }
            val analysis = ImageAnalysis.Builder().setResolutionSelector(analysisSel)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            var last = 0L
            analysis.setAnalyzer(executor) { proxy ->
                try {
                    val now = SystemClock.elapsedRealtime()
                    if (now - last >= minGapMs) {
                        last = now
                        val raw = proxy.toBitmap()
                        val deg = proxy.imageInfo.rotationDegrees
                        val bmp = if (deg == 0) raw
                        else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(deg.toFloat()) }, true)
                        frame(bmp)
                    }
                } catch (t: Throwable) {
                    Log.w("RosterCall", "frame failed", t)
                } finally {
                    proxy.close()
                }
            }
            val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(owner, selector, preview, analysis)
            }.onFailure { Log.w("RosterCall", "camera bind failed", it) }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose {
            runCatching { future.get().unbindAll() }
            executor.shutdown()
        }
    }
    AndroidView({ view }, modifier)
}

/** Draws face boxes (and names) over a FILL_CENTER preview. [fw]x[fh] is the size of the analysed bitmap. */
@Composable fun FaceOverlay(hits: List<FaceEngine.Hit>, fw: Int, fh: Int, front: Boolean) {
    val measurer = rememberTextMeasurer()
    val ok = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) {
        if (fw <= 0 || fh <= 0) return@Canvas
        val sc = max(size.width / fw, size.height / fh)
        val dx = (size.width - fw * sc) / 2f
        val dy = (size.height - fh * sc) / 2f
        for (h in hits) {
            var l = h.box.left * sc + dx
            var r = h.box.right * sc + dx
            if (front) { val nl = size.width - r; r = size.width - l; l = nl }   // front preview is mirrored
            val t = h.box.top * sc + dy
            val b = h.box.bottom * sc + dy
            val col = if (h.name == "Unknown") Bad else ok
            drawRoundRect(col, Offset(l, t), GSize(r - l, b - t), CornerRadius(14f, 14f), style = Stroke(width = 4f))
            if (h.name.isEmpty()) continue
            val label = if (h.name == "Unknown") "Unknown" else "${prettyName(h.name)}  ${(h.sim * 100).toInt()}%"
            val layout = measurer.measure(label, TextStyle(color = Color(0xFF0F1713), fontSize = 12.sp))
            val bw = layout.size.width + 20f
            val bh = layout.size.height + 10f
            val top = minOf(b, size.height - bh)
            drawRect(col, Offset(l, top), GSize(bw, bh))
            drawText(layout, topLeft = Offset(l + 10f, top + 5f))
        }
    }
}
