package com.azimulkabir.actua.ui.budget

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class InsetShapeTest {
    @Test
    fun `the outline is inset from both sides but keeps the height`() {
        val outline = InsetShape(RectangleShape, 16.dp).createOutline(Size(400f, 60f), LayoutDirection.Ltr, Density(2f))

        assertEquals(Rect(32f, 0f, 368f, 60f), (outline as Outline.Rectangle).rect)
    }
}
