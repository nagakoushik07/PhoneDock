package com.example.phonedock

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import androidx.compose.ui.graphics.Color as ComposeColor
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max
import kotlin.math.roundToInt

// Holds the Home picture and its cutout. Both are saved, so the cutout is made only once.
class Wallpaper(private val context: Context, private val scope: CoroutineScope) {
    var background by mutableStateOf<Bitmap?>(null)
        private set
    var cutout by mutableStateOf<Bitmap?>(null)
        private set
    var accent by mutableStateOf<ComposeColor?>(null)
        private set
    var glass by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
        private set

    private val prefs = context.getSharedPreferences("dock", Context.MODE_PRIVATE)

    init { glass = prefs.getBoolean("glass", true) }

    fun setGlass(value: Boolean) {
        glass = value
        prefs.edit().putBoolean("glass", value).apply()
    }

    // Average color of the picture, favoring the more colorful parts
    private fun accentOf(bitmap: Bitmap): ComposeColor {
        val small = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        val hsv = FloatArray(3)
        var r = 0.0; var g = 0.0; var b = 0.0; var total = 0.0
        for (y in 0 until small.height) for (x in 0 until small.width) {
            val p = small.getPixel(x, y)
            android.graphics.Color.colorToHSV(p, hsv)
            val weight = hsv[1] * hsv[2] + 0.01
            r += android.graphics.Color.red(p) * weight
            g += android.graphics.Color.green(p) * weight
            b += android.graphics.Color.blue(p) * weight
            total += weight
        }
        val average = android.graphics.Color.rgb(
            (r / total).toInt(), (g / total).toInt(), (b / total).toInt())
        android.graphics.Color.colorToHSV(average, hsv)
        // Gray pictures stay gray, colorful ones get a clear color
        if (hsv[1] > 0.15f) hsv[1] = hsv[1].coerceAtLeast(0.45f)
        hsv[2] = hsv[2].coerceIn(0.35f, 0.85f)
        return ComposeColor(android.graphics.Color.HSVToColor(hsv))
    }

    private fun backgroundFile(id: String) = File(context.filesDir, "bg_$id.jpg")
    private fun cutoutFile(id: String) = File(context.filesDir, "fg_$id.png")

    init {
        val id = prefs.getString("pictureId", null)
        if (id != null) {
            work("Could not load the saved picture") {
                val pair = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(backgroundFile(id).path) to
                        BitmapFactory.decodeFile(cutoutFile(id).path)
                }
                background = pair.first
                cutout = pair.second
                pair.first?.let { accent = withContext(Dispatchers.Default) { accentOf(it) } }
            }
        }
    }

    private fun work(failure: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = failure
            } finally {
                busy = false
            }
        }
    }

    fun choose(uri: Uri) = work("Could not open that picture. Try another one.") {
        message = "Opening picture..."
        val id = System.currentTimeMillis().toString()
        val picture = withContext(Dispatchers.IO) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            // Large photos are scaled down to save memory
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > 1920) {
                    val ratio = 1920f / longest
                    decoder.setTargetSize(
                        max(1, (info.size.width * ratio).roundToInt()),
                        max(1, (info.size.height * ratio).roundToInt())
                    )
                }
            }.copy(Bitmap.Config.ARGB_8888, false)
            backgroundFile(id).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it)
            }
            bitmap
        }
        background = picture
        cutout = null
        accent = withContext(Dispatchers.Default) { accentOf(picture) }
        prefs.edit().putString("pictureId", id).apply()
        deleteOthers(id)
        makeCutout(picture, id)
    }

    // Turns the picture and its cutout together, so they stay lined up
    fun rotate() {
        val picture = background ?: return
        val subject = cutout
        work("Could not rotate the picture") {
            val id = System.currentTimeMillis().toString()
            val turned = withContext(Dispatchers.IO) {
                val newPicture = quarterTurn(picture)
                backgroundFile(id).outputStream().use {
                    newPicture.compress(Bitmap.CompressFormat.JPEG, 95, it)
                }
                val newSubject = subject?.let { quarterTurn(it) }
                if (newSubject != null) {
                    cutoutFile(id).outputStream().use {
                        newSubject.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
                newPicture to newSubject
            }
            background = turned.first
            cutout = turned.second
            prefs.edit().putString("pictureId", id).apply()
            deleteOthers(id)
            message = "Picture rotated"
        }
    }

    private fun quarterTurn(bitmap: Bitmap): Bitmap {
        val turn = Matrix().apply { postRotate(90f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, turn, true)
    }

    fun retryCutout() {
        val picture = background ?: return
        val id = prefs.getString("pictureId", null) ?: return
        work("Cutout failed") { makeCutout(picture, id) }
    }

    fun remove() {
        if (busy) return
        background = null
        cutout = null
        accent = null
        message = ""
        prefs.edit().remove("pictureId").apply()
        deleteOthers(null)
    }

    private fun deleteOthers(keep: String?) {
        context.filesDir.listFiles()?.forEach {
            val ours = it.name.startsWith("bg_") || it.name.startsWith("fg_")
            if (ours && (keep == null || !it.name.contains(keep))) it.delete()
        }
    }

    private suspend fun makeCutout(picture: Bitmap, id: String) {
        message = "Finding the subject..."
        val result = try {
            segment(picture)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = "Cutout not ready. Connect to the internet, wait a minute, " +
                "then tap Retry cutout."
            return
        }
        val usable = result != null && result.width == picture.width &&
            result.height == picture.height &&
            withContext(Dispatchers.Default) { hasSubject(result) }
        if (result == null || !usable) {
            message = "No subject found. Retry, or try a clearer picture."
            return
        }
        withContext(Dispatchers.IO) {
            cutoutFile(id).outputStream().use {
                result.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        cutout = result
        message = "Depth cutout ready"
    }

    private suspend fun segment(picture: Bitmap): Bitmap? {
        val options = SubjectSegmenterOptions.Builder().enableForegroundBitmap().build()
        val segmenter = SubjectSegmentation.getClient(options)
        try {
            return suspendCancellableCoroutine { waiting ->
                segmenter.process(InputImage.fromBitmap(picture, 0))
                    .addOnSuccessListener { waiting.resume(it.foregroundBitmap) }
                    .addOnFailureListener { waiting.resumeWithException(it) }
            }
        } finally {
            segmenter.close()
        }
    }

    // True if the cutout has any clearly visible pixels
    private fun hasSubject(bitmap: Bitmap): Boolean {
        for (y in 0 until bitmap.height step 8) {
            for (x in 0 until bitmap.width step 8) {
                if ((bitmap.getPixel(x, y) ushr 24) > 128) return true
            }
        }
        return false
    }
}
