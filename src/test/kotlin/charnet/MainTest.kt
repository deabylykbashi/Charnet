package charnet

import androidx.compose.ui.unit.IntRect
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FmtTest {
    @Test fun formatsMinutesAndSeconds() {
        assertEquals("00 : 00", fmt(0))
        assertEquals("01 : 05", fmt(65))
        assertEquals("25 : 00", fmt(25 * 60))
    }
}

class LoadedAssetTest {
    private fun image(w: Int, h: Int, draw: org.jetbrains.skia.Canvas.() -> Unit) =
        Surface.makeRasterN32Premul(w, h).also { it.canvas.clear(0); it.canvas.draw() }
            .makeImageSnapshot().toComposeImageBitmap()

    private fun fill(rect: Rect, argb: Int): org.jetbrains.skia.Canvas.() -> Unit =
        { drawRect(rect, Paint().apply { color = argb }) }

    @Test fun boundsTrimTransparentBorder() {
        val a = LoadedAsset(image(30, 30, fill(Rect.makeXYWH(5f, 5f, 10f, 10f), 0xFF00FF00.toInt())))
        assertEquals(IntRect(5, 5, 15, 15), a.bounds)
        assertEquals(1f, a.aspect, 0.001f)
    }

    @Test fun fullyTransparentImageKeepsFullBounds() {
        val a = LoadedAsset(image(20, 10) {})
        assertEquals(IntRect(0, 0, 20, 10), a.bounds)
        assertEquals(2f, a.aspect, 0.001f)
    }

    @Test fun paletteOfSolidColourHasOneEntry() {
        val a = LoadedAsset(image(30, 10) { clear(0xFFFF0000.toInt()) })
        val p = a.palette(3)
        assertEquals(1, p.size)
        assertEquals(1f, p[0].second, 0.01f)
        assertTrue(p[0].first.red > 0.9f && p[0].first.green < 0.1f)
    }

    @Test fun paletteOfTwoColoursSplitsShares() {
        val a = LoadedAsset(image(30, 10) {
            clear(0xFFFF0000.toInt())
            drawRect(Rect.makeXYWH(15f, 0f, 15f, 10f), Paint().apply { color = 0xFF0000FF.toInt() })
        })
        val p = a.palette(3)
        assertEquals(2, p.size)
        p.forEach { assertTrue(it.second in 0.4f..0.6f, "share ${it.second}") }
    }

    @Test fun transparentImageHasEmptyPalette() {
        assertTrue(LoadedAsset(image(10, 10) {}).palette().isEmpty())
    }

    @Test fun smallStrayBlobsAreIgnoredWhenTrimmingSpecks() {
        val bmp = image(60, 60) {
            drawRect(Rect.makeXYWH(10f, 10f, 30f, 30f), Paint().apply { color = 0xFF000000.toInt() })
            drawRect(Rect.makeXYWH(55f, 55f, 2f, 2f), Paint().apply { color = 0xFF000000.toInt() })
        }
        assertEquals(IntRect(10, 10, 40, 40), LoadedAsset(bmp, trimSpecks = true).bounds)
        assertEquals(IntRect(10, 10, 57, 57), LoadedAsset(bmp, trimSpecks = false).bounds)
    }
}
