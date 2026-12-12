package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.example.ui.components.ImagePreviewZoomMath
import org.junit.Assert.assertEquals
import org.junit.Test

class ImagePreviewOverlayTest {

    @Test
    fun `clampScale restricts zoom between min and max bounds`() {
        assertEquals(ImagePreviewZoomMath.MIN_SCALE, ImagePreviewZoomMath.clampScale(0.4f), 0.001f)
        assertEquals(2.25f, ImagePreviewZoomMath.clampScale(2.25f), 0.001f)
        assertEquals(ImagePreviewZoomMath.MAX_SCALE, ImagePreviewZoomMath.clampScale(8.0f), 0.001f)
    }

    @Test
    fun `nextDoubleTapScale toggles cleanly between zoomed and fit states`() {
        assertEquals(ImagePreviewZoomMath.DOUBLE_TAP_SCALE, ImagePreviewZoomMath.nextDoubleTapScale(1f), 0.001f)
        assertEquals(ImagePreviewZoomMath.MIN_SCALE, ImagePreviewZoomMath.nextDoubleTapScale(2.5f), 0.001f)
    }

    @Test
    fun `clampPanOffset resets at 1x and clamps overflow when zoomed`() {
        val viewport = IntSize(width = 1000, height = 2000)

        assertEquals(Offset.Zero, ImagePreviewZoomMath.clampPanOffset(Offset(250f, -300f), 1f, viewport))

        // At 2x scale, maxX = 1000 * 1 / 2 = 500, maxY = 2000 * 1 / 2 = 1000
        val clamped = ImagePreviewZoomMath.clampPanOffset(Offset(850f, -1500f), 2f, viewport)
        assertEquals(500f, clamped.x, 0.001f)
        assertEquals(-1000f, clamped.y, 0.001f)
    }
}
