package com.somil.rostercall

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import org.json.JSONArray
import org.json.JSONObject
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max

/**
 * Detect (ML Kit) -> align on the eyes to the standard 112x112 face template -> embed (MobileFaceNet, 192-d)
 * -> compare by cosine similarity. Everything runs on the device; nothing is uploaded.
 */
class FaceEngine(ctx: Context) {
    /** [box] is in the coordinates of the bitmap that was analysed. name is "" for "a face, not matched". */
    data class Hit(val box: Rect, val name: String, val sim: Float)

    private fun options(accurate: Boolean) = FaceDetectorOptions.Builder()
        .setPerformanceMode(if (accurate) FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE else FaceDetectorOptions.PERFORMANCE_MODE_FAST)
        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
        .setMinFaceSize(0.1f)
        .build()

    private val liveDetector = FaceDetection.getClient(options(false))
    private val photoDetector = FaceDetection.getClient(options(true))

    private val interpreter: Interpreter
    private val input = ByteBuffer.allocateDirect(SIZE * SIZE * 3 * 4).order(ByteOrder.nativeOrder())
    private val pixels = IntArray(SIZE * SIZE)
    private val output = Array(1) { FloatArray(DIM) }

    init {
        val bytes = ctx.assets.open(MODEL).use { it.readBytes() }
        val buf = ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder())
        buf.put(bytes); buf.rewind()
        interpreter = Interpreter(buf, Interpreter.Options().setNumThreads(2))
    }

    /** Blocking. Call from a background thread. */
    fun detect(bmp: Bitmap, accurate: Boolean = false): List<Face> =
        Tasks.await((if (accurate) photoDetector else liveDetector).process(InputImage.fromBitmap(bmp, 0)))

    /** Eyes to fixed positions in a 112x112 crop (the usual ArcFace/MobileFaceNet template). Falls back to the face box. */
    private fun align(src: Bitmap, f: Face): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val m = Matrix()
        val l = f.getLandmark(FaceLandmark.LEFT_EYE)?.position
        val r = f.getLandmark(FaceLandmark.RIGHT_EYE)?.position
        if (l != null && r != null && abs(l.x - r.x) > 4f) {
            val a = if (l.x <= r.x) l else r
            val b = if (l.x <= r.x) r else l
            val angle = Math.toDegrees(atan2((b.y - a.y).toDouble(), (b.x - a.x).toDouble())).toFloat()
            val scale = EYE_DIST / hypot(b.x - a.x, b.y - a.y)
            m.postTranslate(-(a.x + b.x) / 2f, -(a.y + b.y) / 2f)
            m.postRotate(-angle)
            m.postScale(scale, scale)
            m.postTranslate(EYE_MID_X, EYE_MID_Y)
        } else {
            val bb = f.boundingBox
            val scale = SIZE / (max(bb.width(), bb.height()) * 1.2f)
            m.postTranslate(-bb.exactCenterX(), -bb.exactCenterY())
            m.postScale(scale, scale)
            m.postTranslate(SIZE / 2f, SIZE / 2f)
        }
        Canvas(out).drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    @Synchronized fun embed(src: Bitmap, f: Face): FloatArray {
        val a = align(src, f)
        a.getPixels(pixels, 0, SIZE, 0, 0, SIZE, SIZE)
        a.recycle()
        input.rewind()
        for (p in pixels) {
            input.putFloat((((p shr 16) and 0xFF) - 128f) / 128f)
            input.putFloat((((p shr 8) and 0xFF) - 128f) / 128f)
            input.putFloat(((p and 0xFF) - 128f) / 128f)
        }
        input.rewind()
        interpreter.run(input, output)
        return l2(output[0].copyOf())
    }

    fun recognize(bmp: Bitmap, gallery: Gallery, threshold: Float): List<Hit> =
        detect(bmp).take(8).map { f ->
            val m = gallery.match(embed(bmp, f))
            Hit(f.boundingBox, decide(m, threshold), m?.sim ?: 0f)
        }

    private fun encodeFile(f: File): FloatArray? {
        val b = loadBitmapFile(f) ?: return null
        val face = detect(b, accurate = true).maxByOrNull { it.boundingBox.width() * it.boundingBox.height() } ?: return null
        return embed(b, face)
    }

    /** Embeds every registered photo. Results are cached (by file name + modified time) in encodings.json. */
    fun loadGallery(store: Store): Gallery {
        val cacheFile = File(store.root, "encodings.json")
        val old = runCatching { JSONObject(cacheFile.readText()) }.getOrDefault(JSONObject())
        val fresh = JSONObject()
        val names = ArrayList<String>()
        val vecs = ArrayList<FloatArray>()
        for (person in store.people()) for (file in store.photos(person)) {
            val key = "$person/${file.name}:${file.lastModified()}:${file.length()}"
            val cached = old.optJSONArray(key)?.let { a -> FloatArray(a.length()) { a.getDouble(it).toFloat() } }
            val vec = cached ?: runCatching { encodeFile(file) }.getOrNull() ?: continue
            fresh.put(key, JSONArray().also { arr -> vec.forEach { arr.put(it.toDouble()) } })
            names.add(person); vecs.add(vec)
        }
        runCatching { cacheFile.writeText(fresh.toString()) }
        return Gallery(names, vecs)
    }

    companion object {
        const val MODEL = "mobilefacenet.tflite"
        const val SIZE = 112
        const val DIM = 192
        const val EYE_DIST = 35.2f   // template: eyes at (38.3, 51.7) and (73.5, 51.7)
        const val EYE_MID_X = 55.9f
        const val EYE_MID_Y = 51.7f
    }
}
