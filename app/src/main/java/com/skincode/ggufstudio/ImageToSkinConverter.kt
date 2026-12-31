package com.skincode.ggufstudio

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class FramingMode(val label: String) {
    FULL_BODY("Full Body"),
    HALF_BODY("Half Body / Selfie")
}

enum class EyeStyle(val label: String) {
    SLEEPY("Sleepy (-- --)"),
    SOFT("Soft Dark"),
    ANIME("Anime"),
    SHADES("Kacamata"),
    MASK("Masker")
}

object ImageToSkinConverter {

    private fun shade(color: Int, mul: Float): Int {
        val r = max(0, min(255, (Color.red(color) * mul).roundToInt()))
        val g = max(0, min(255, (Color.green(color) * mul).roundToInt()))
        val b = max(0, min(255, (Color.blue(color) * mul).roundToInt()))
        return Color.rgb(r, g, b)
    }

    private fun avgRegion(bmp: Bitmap, x0: Float, y0: Float, x1: Float, y1: Float, fallback: Int): Int {
        val sx0 = (bmp.width * x0).toInt().coerceIn(0, bmp.width - 1)
        val sy0 = (bmp.height * y0).toInt().coerceIn(0, bmp.height - 1)
        val sx1 = (bmp.width * x1).toInt().coerceIn(sx0 + 1, bmp.width)
        val sy1 = (bmp.height * y1).toInt().coerceIn(sy0 + 1, bmp.height)
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var count = 0L
        val stepX = max(1, (sx1 - sx0) / 16)
        val stepY = max(1, (sy1 - sy0) / 16)
        for (y in sy0 until sy1 step stepY) {
            for (x in sx0 until sx1 step stepX) {
                val p = bmp.getPixel(x, y)
                if (Color.alpha(p) < 128) continue
                rSum += Color.red(p)
                gSum += Color.green(p)
                bSum += Color.blue(p)
                count++
            }
        }
        return if (count == 0L) fallback else Color.rgb((rSum / count).toInt(), (gSum / count).toInt(), (bSum / count).toInt())
    }

    /**
     * Mengubah gambar referensi menjadi Bitmap 64x64 RGBA UV Minecraft
     * dengan proyeksi 360° + shading samping/belakang + telapak tangan warna kulit.
     */
    fun convert(
        src: Bitmap,
        framing: FramingMode,
        eyeStyle: EyeStyle
    ): Bitmap {
        val out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply { isAntiAlias = false; isFilterBitmap = false }

        fun rect(x: Int, y: Int, w: Int, h: Int, col: Int) {
            paint.color = col
            canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), paint)
        }

        val isHalf = framing == FramingMode.HALF_BODY
        val hairCol = avgRegion(src, 0.28f, 0.04f, 0.72f, 0.16f, Color.parseColor("#BFC4CC"))
        val skinCol = Color.parseColor("#F2E1D7")
        val torsoCol = if (isHalf) {
            avgRegion(src, 0.22f, 0.56f, 0.78f, 0.92f, Color.parseColor("#18191E"))
        } else {
            avgRegion(src, 0.26f, 0.28f, 0.74f, 0.56f, Color.parseColor("#18191E"))
        }
        val pantsCol = if (isHalf) {
            Color.parseColor("#22242B")
        } else {
            avgRegion(src, 0.28f, 0.60f, 0.72f, 0.88f, Color.parseColor("#22242B"))
        }
        val shoesCol = if (isHalf) {
            Color.parseColor("#F1F5F9")
        } else {
            avgRegion(src, 0.28f, 0.90f, 0.72f, 0.99f, Color.parseColor("#F1F5F9"))
        }

        // Base head
        rect(0, 0, 32, 16, hairCol)
        rect(8, 8, 8, 8, skinCol)
        rect(0, 8, 8, 5, hairCol)
        rect(16, 8, 8, 5, hairCol)
        rect(24, 8, 8, 8, shade(hairCol, 0.88f))
        // Bangs on head.front
        rect(8, 8, 8, 3, hairCol)
        rect(8, 11, 1, 2, shade(hairCol, 0.90f))
        rect(15, 11, 1, 2, shade(hairCol, 0.90f))
        // Outer hat bangs
        rect(40, 8, 2, 1, hairCol)
        rect(43, 8, 2, 1, hairCol)
        rect(46, 8, 2, 1, hairCol)

        // Symmetrical non-juling eyes on head.front (x=8..15, y=8..15)
        val eyeCol = Color.parseColor("#1E2026")
        val whiteCol = Color.parseColor("#F8FAFC")
        when (eyeStyle) {
            EyeStyle.SLEEPY -> {
                rect(9, 13, 2, 1, eyeCol)
                rect(13, 13, 2, 1, eyeCol)
            }
            EyeStyle.SOFT -> {
                rect(9, 13, 1, 1, whiteCol); rect(10, 13, 1, 1, eyeCol)
                rect(13, 13, 1, 1, eyeCol); rect(14, 13, 1, 1, whiteCol)
            }
            EyeStyle.ANIME -> {
                rect(9, 12, 1, 2, whiteCol); rect(10, 12, 1, 2, eyeCol)
                rect(13, 12, 1, 2, eyeCol); rect(14, 12, 1, 2, whiteCol)
            }
            EyeStyle.SHADES -> {
                rect(41, 11, 2, 2, Color.parseColor("#111216"))
                rect(45, 11, 2, 2, Color.parseColor("#111216"))
                rect(43, 11, 2, 1, Color.parseColor("#111216"))
            }
            EyeStyle.MASK -> {
                rect(9, 13, 2, 1, eyeCol)
                rect(13, 13, 2, 1, eyeCol)
                rect(8, 14, 8, 2, Color.parseColor("#16171B"))
            }
        }

        // Torso
        rect(16, 16, 24, 16, torsoCol)
        rect(20, 20, 8, 1, shade(torsoCol, 1.18f))
        rect(23, 20, 2, 1, skinCol)
        rect(20, 30, 8, 2, shade(torsoCol, 0.78f))
        rect(32, 20, 8, 12, shade(torsoCol, 0.86f))

        // Sample front torso texture detail directly from photo
        val ty0 = if (isHalf) 0.56f else 0.28f
        val ty1 = if (isHalf) 0.96f else 0.58f
        for (py in 0 until 10) {
            for (px in 0 until 8) {
                val ix = (src.width * (0.24f + (px + 0.5f) / 8f * 0.52f)).toInt().coerceIn(0, src.width - 1)
                val iy = (src.height * (ty0 + (py + 0.5f) / 10f * (ty1 - ty0))).toInt().coerceIn(0, src.height - 1)
                val p = src.getPixel(ix, iy)
                if (Color.alpha(p) > 128) out.setPixel(20 + px, 20 + py, p)
            }
        }

        // Arms (always clean skin hand palms on bottom!)
        rect(40, 16, 16, 16, torsoCol)
        rect(32, 48, 16, 16, torsoCol)
        rect(40, 29, 16, 3, skinCol)
        rect(32, 61, 16, 3, skinCol)
        rect(48, 16, 4, 4, skinCol)
        rect(40, 48, 4, 4, skinCol)

        // Legs & shoes
        rect(0, 16, 16, 16, pantsCol)
        rect(16, 48, 16, 16, pantsCol)
        rect(0, 30, 16, 2, shoesCol)
        rect(16, 62, 16, 2, shoesCol)
        rect(4, 31, 4, 1, shade(shoesCol, 0.78f))
        rect(20, 63, 4, 1, shade(shoesCol, 0.78f))

        return out
    }

    fun saveSkinToGallery(context: Context, bmp: Bitmap, fileName: String): String {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/SkinCode")
            }
        }
        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Gagal membuat file di Galeri.")
        val os: OutputStream = context.contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("Gagal menulis PNG.")
        os.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return "Disimpan ke Pictures/SkinCode/$fileName"
    }
}
