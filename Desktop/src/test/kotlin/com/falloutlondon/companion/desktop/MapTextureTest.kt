package com.falloutlondon.companion.desktop

import com.falloutlondon.companion.*

import org.junit.Assert.assertEquals
import org.junit.Test

class MapTextureTest {
    @Test fun worldCornerMapsToAnchor() {
        val p = mapProfiles("LONDON").first()
        val (x, y) = mapPoint(p, -135168.0, 102400.0, 4096, 4096)
        assertEquals(138.0 / 4096, x, 1e-9)
        assertEquals(138.0 / 4096, y, 1e-9)
    }
}
