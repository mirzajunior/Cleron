package com.skincode.ggufstudio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class QwenSkinSpec(
    val skinHex: String = "#F2E1D7",
    val hairHex: String = "#BFC4CC",
    val topHex: String = "#18191E",
    val pantsHex: String = "#22242B",
    val shoesHex: String = "#F1F5F9",
    val accentHex: String = "#E5E7EB",
    val hairStyle: String = "messy",
    val eyeStyle: String = "sleepy",
    val shortSleeve: Boolean = false,
    val model: String = "steve"
)

object QwenSkinJsonParser {

    const val PROMPT_TEMPLATE = """Analyze this character image and reply ONLY with valid JSON:
{"skin":"#F2E1D7","hair":"#BFC4CC","top":"#18191E","pants":"#22242B","shoes":"#F1F5F9","accent":"#E5E7EB","hair_style":"cat|bear|demon|beanie|headphones|messy","eye_style":"sleepy|soft|anime|shades|mask","short_sleeve":false,"model":"steve|alex"}"""

    private fun safeColor(raw: String?, fallback: String): Int {
        val cleaned = (raw ?: "").trim()
        return try {
            if (cleaned.startsWith("#") && (cleaned.length == 7 || cleaned.length == 4)) {
                Color.parseColor(cleaned)
            } else {
                Color.parseColor(fallback)
            }
        } catch (_: Exception) {
            Color.parseColor(fallback)
        }
    }

    private fun shade(color: Int, mul: Float): Int {
        val r = max(0, min(255, (Color.red(color) * mul).roundToInt()))
        val g = max(0, min(255, (Color.green(color) * mul).roundToInt()))
        val b = max(0, min(255, (Color.blue(color) * mul).roundToInt()))
        return Color.rgb(r, g, b)
    }

    fun parse(rawText: String): QwenSkinSpec {
        val start = rawText.indexOf('{')
        val end = rawText.lastIndexOf('}')
        if (start < 0 || end <= start) {
            throw IllegalArgumentException("JSON tidak ditemukan di output Qwen.")
        }
        val obj = JSONObject(rawText.substring(start, end + 1))
        return QwenSkinSpec(
            skinHex = obj.optString("skin", "#F2E1D7"),
            hairHex = obj.optString("hair", "#BFC4CC"),
            topHex = obj.optString("top", "#18191E"),
            pantsHex = obj.optString("pants", "#22242B"),
            shoesHex = obj.optString("shoes", "#F1F5F9"),
            accentHex = obj.optString("accent", "#E5E7EB"),
            hairStyle = obj.optString("hair_style", "messy").lowercase(),
            eyeStyle = obj.optString("eye_style", "sleepy").lowercase(),
            shortSleeve = obj.optBoolean("short_sleeve", false),
            model = obj.optString("model", "steve").lowercase()
        )
    }

    fun renderSkin(spec: QwenSkinSpec): Bitmap {
        val out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
        fun rect(x: Int, y: Int, w: Int, h: Int, col: Int) {
            paint.color = col
            canvas.drawRect(x.toFloat(), y.toFloat(), (x + w).toFloat(), (y + h).toFloat(), paint)
        }

        val skin = safeColor(spec.skinHex, "#F2E1D7")
        val hair = safeColor(spec.hairHex, "#BFC4CC")
        val top = safeColor(spec.topHex, "#18191E")
        val pants = safeColor(spec.pantsHex, "#22242B")
        val shoes = safeColor(spec.shoesHex, "#F1F5F9")
        val accent = safeColor(spec.accentHex, "#E5E7EB")
        val eye = Color.parseColor("#1E2026")
        val white = Color.parseColor("#F8FAFC")

        // Head
        rect(0, 0, 32, 16, hair)
        rect(8, 8, 8, 8, skin)
        rect(0, 8, 8, 5, hair)
        rect(16, 8, 8, 5, hair)
        rect(24, 8, 8, 8, shade(hair, 0.88f))
        rect(8, 8, 8, 3, hair)
        rect(10, 2, 4, 1, shade(hair, 1.18f))

        // Outer hair / hat
        when (spec.hairStyle) {
            "cat" -> {
                rect(40, 5, 1, 1, hair); rect(41, 6, 1, 2, hair)
                rect(47, 5, 1, 1, hair); rect(46, 6, 1, 2, hair)
                rect(40, 8, 8, 1, hair)
            }
            "bear" -> {
                rect(40, 0, 8, 8, top); rect(32, 8, 8, 8, top); rect(48, 8, 8, 8, top)
                rect(40, 8, 8, 2, top)
            }
            "demon" -> {
                rect(40, 4, 1, 2, Color.parseColor("#EF4444"))
                rect(41, 6, 1, 2, Color.parseColor("#EF4444"))
                rect(47, 4, 1, 2, Color.parseColor("#3B82F6"))
                rect(46, 6, 1, 2, Color.parseColor("#3B82F6"))
                rect(40, 8, 8, 1, hair)
            }
            "beanie" -> {
                rect(40, 0, 8, 8, accent); rect(32, 8, 8, 4, accent); rect(48, 8, 8, 4, accent)
                rect(40, 8, 8, 2, accent); rect(40, 10, 8, 1, shade(accent, 0.72f))
            }
            "headphones" -> {
                rect(34, 8, 4, 8, accent); rect(50, 8, 4, 8, accent)
                rect(40, 0, 8, 1, Color.parseColor("#141519"))
            }
            else -> {
                rect(40, 8, 2, 1, hair); rect(43, 8, 2, 1, hair); rect(46, 8, 2, 1, hair)
            }
        }

        // Symmetrical non-juling eyes
        when (spec.eyeStyle) {
            "soft" -> {
                rect(9, 13, 1, 1, white); rect(10, 13, 1, 1, eye)
                rect(13, 13, 1, 1, eye); rect(14, 13, 1, 1, white)
            }
            "anime" -> {
                rect(9, 12, 1, 2, white); rect(10, 12, 1, 2, eye)
                rect(13, 12, 1, 2, eye); rect(14, 12, 1, 2, white)
            }
            "shades" -> {
                rect(41, 11, 2, 2, Color.parseColor("#111216"))
                rect(45, 11, 2, 2, Color.parseColor("#111216"))
                rect(43, 11, 2, 1, Color.parseColor("#111216"))
            }
            "mask" -> {
                rect(9, 13, 2, 1, eye); rect(13, 13, 2, 1, eye)
                rect(8, 14, 8, 2, Color.parseColor("#16171B"))
            }
            else -> {
                rect(9, 13, 2, 1, eye); rect(13, 13, 2, 1, eye)
            }
        }

        // Torso
        rect(16, 16, 24, 16, top)
        rect(20, 20, 8, 1, shade(top, 1.18f))
        rect(23, 20, 2, 1, skin)
        rect(20, 30, 8, 2, shade(top, 0.78f))
        rect(32, 20, 8, 12, shade(top, 0.86f))
        // Accent chest mark
        rect(22, 22, 4, 4, shade(top, 0.88f))
        rect(23, 23, 2, 2, accent)

        // Arms (clean skin hand palms!)
        if (spec.shortSleeve) {
            rect(40, 16, 16, 16, skin); rect(32, 48, 16, 16, skin)
            rect(44, 16, 4, 4, top); rect(36, 48, 4, 4, top)
            rect(40, 20, 16, 5, top); rect(32, 52, 16, 5, top)
        } else {
            rect(40, 16, 16, 16, top); rect(32, 48, 16, 16, top)
            rect(40, 29, 16, 3, skin); rect(32, 61, 16, 3, skin)
        }
        rect(48, 16, 4, 4, skin); rect(40, 48, 4, 4, skin)

        // Legs & shoes
        rect(0, 16, 16, 16, pants); rect(16, 48, 16, 16, pants)
        rect(0, 30, 16, 2, shoes); rect(16, 62, 16, 2, shoes)
        rect(4, 31, 4, 1, shade(shoes, 0.78f)); rect(20, 63, 4, 1, shade(shoes, 0.78f))

        return out
    }
}
