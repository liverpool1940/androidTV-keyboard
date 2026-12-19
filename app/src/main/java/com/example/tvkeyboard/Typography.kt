package com.example.tvkeyboard


import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Inter, loaded once from assets/fonts (bundled: Inter-Regular.otf, Inter-SemiBold.otf).
 * Any *Regular* / *SemiBold* .ttf/.otf dropped into that folder is picked up; SansSerif is only a safety net.
 */
object Inter {
    var family: FontFamily = FontFamily.SansSerif
        private set

    fun init(context: Context) {
        val am = context.assets
        val files = runCatching { am.list("fonts") }.getOrNull().orEmpty()
        fun pick(key: String) = files.firstOrNull {
            (it.endsWith(".ttf", true) || it.endsWith(".otf", true)) &&
                it.contains(key, true) && !it.contains("italic", true) && !it.contains("display", true)
        }
        val fonts = buildList<Font> {
            pick("regular")?.let { add(Font("fonts/$it", am, FontWeight.Normal)) }
            pick("semibold")?.let { add(Font("fonts/$it", am, FontWeight.SemiBold)) }
        }
        if (fonts.isNotEmpty()) family = FontFamily(fonts)
    }
}

// Text styles are allocated once here, never inside composition.
private val Ink = Color(0xFF1C1C1E)
internal val T1 = TextStyle(fontFamily = Inter.family, fontWeight = FontWeight.Normal, fontSize = 22.sp, letterSpacing = (-0.3).sp, color = Color.White)
internal val T1f = T1.copy(fontWeight = FontWeight.SemiBold, color = Ink)
internal val T2 = T1.copy(fontSize = 17.sp, letterSpacing = (-0.2).sp)
internal val T2f = T2.copy(fontWeight = FontWeight.SemiBold, color = Ink)
internal val T3 = T2.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
internal val T3f = T3.copy(color = Ink)
internal val Big = T1.copy(fontSize = 40.sp, letterSpacing = (-0.8).sp)
internal val BigDim = Big.copy(color = Color(0x66FFFFFF))
