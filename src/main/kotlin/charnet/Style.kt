package charnet

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import java.io.File

/*
 * Fonts. Put these two files in  assets/fonts/  (same folder tree as your other assets):
 *   Nunito-Black.ttf      -> titles and clocks
 *   Imprima-Regular.ttf   -> all other text
 * If a file is missing the app falls back to the system font instead of crashing.
 */

private fun fontBytes(name: String): ByteArray? {
    val res = object {}.javaClass.classLoader.getResourceAsStream("assets/$name")
    if (res != null) return res.use { it.readBytes() }
    val f = File("assets", name)
    return if (f.isFile) f.readBytes() else null
}

/** Titles and clocks. Use together with fontWeight = FontWeight.Black. */
val TitleFont: FontFamily by lazy {
    fontBytes("fonts/Nunito-Black.ttf")?.let { bytes ->
        // Same Black file for every weight, so the renderer never falls back to a lighter look.
        FontFamily(
            listOf(
                FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold,
                FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black
            ).map { w -> Font("Nunito-Black-${w.weight}", bytes, w) }
        )
    } ?: FontFamily.Default
}

/**
 * Body text. Imprima only ships a Regular weight, so the same file is registered for every weight;
 * this stops the renderer from faking a bold look wherever the code asks for FontWeight.Bold.
 */
val BodyFont: FontFamily by lazy {
    fontBytes("fonts/Imprima-Regular.ttf")?.let { bytes ->
        FontFamily(
            listOf(
                FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold,
                FontWeight.Bold, FontWeight.ExtraBold, FontWeight.Black
            ).map { w -> Font("Imprima-${w.weight}", bytes, w) }
        )
    } ?: FontFamily.Default
}

fun appTypography(): Typography {
    val b = Typography()
    fun TextStyle.body() = copy(fontFamily = BodyFont)
    return Typography(
        displayLarge = b.displayLarge.body(), displayMedium = b.displayMedium.body(), displaySmall = b.displaySmall.body(),
        headlineLarge = b.headlineLarge.body(), headlineMedium = b.headlineMedium.body(), headlineSmall = b.headlineSmall.body(),
        titleLarge = b.titleLarge.body(), titleMedium = b.titleMedium.body(), titleSmall = b.titleSmall.body(),
        bodyLarge = b.bodyLarge.body(), bodyMedium = b.bodyMedium.body(), bodySmall = b.bodySmall.body(),
        labelLarge = b.labelLarge.body(), labelMedium = b.labelMedium.body(), labelSmall = b.labelSmall.body()
    )
}