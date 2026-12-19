package com.jayveerraj.documents.pdf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RenderSizeTest {
    @Test
    fun smallPageIsDrawnAtTheRequestedWidth() {
        assertEquals(1080, renderWidth(1080, 595, 842))
    }

    @Test
    fun zoomedPageStaysWithinThePixelBudget() {
        val width = renderWidth(5400, 595, 842)
        assertTrue(width < 5400)
        assertTrue(width.toLong() * renderHeight(width, 595, 842) <= MAX_PAGE_PIXELS)
    }

    @Test
    fun extremelyTallPageStillGetsAtLeastOnePixel() {
        val width = renderWidth(1080, 1, 100_000_000)
        assertEquals(1, width)
        assertEquals(100_000_000, renderHeight(width, 1, 100_000_000))
    }
}
