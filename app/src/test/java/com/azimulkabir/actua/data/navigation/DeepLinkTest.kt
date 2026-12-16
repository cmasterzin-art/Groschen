package com.azimulkabir.actua.data.navigation

import com.azimulkabir.actua.data.navigation.DeepLink.Target
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinkTest {
    @Test fun `uncategorized opens the list`() {
        assertEquals(Target.Uncategorized, DeepLink.parse("actua://uncategorized"))
        assertEquals(Target.Uncategorized, DeepLink.parse("ACTUA://Uncategorized/"))
    }

    @Test fun `tag links accept plain, encoded and hand-typed hash forms`() {
        assertEquals(Target.Tag("holiday"), DeepLink.parse("actua://tag/holiday"))
        assertEquals(Target.Tag("holiday"), DeepLink.parse("actua://tag/%23holiday"))
        assertEquals(Target.Tag("holiday"), DeepLink.parse("actua://tag/#holiday"))
        assertEquals(Target.Tag("a+b"), DeepLink.parse("actua://tag/a+b"))
        assertEquals(Target.Tag("café"), DeepLink.parse("actua://tag/caf%C3%A9"))
    }

    @Test fun `other routes and malformed links are ignored`() {
        assertNull(DeepLink.parse(null))
        assertNull(DeepLink.parse(""))
        assertNull(DeepLink.parse("actua://oidc-complete"))
        assertNull(DeepLink.parse("actua://tag"))
        assertNull(DeepLink.parse("actua://tag/"))
        assertNull(DeepLink.parse("actua://tag/a/b"))
        assertNull(DeepLink.parse("actua://tag/a%20b"))
        assertNull(DeepLink.parse("actua://tag/%ZZ"))
        assertNull(DeepLink.parse("actua://tag/##x"))
        assertNull(DeepLink.parse("actua://uncategorized/extra"))
        assertNull(DeepLink.parse("https://tag/holiday"))
        assertNull(DeepLink.parse("actualbudget://localhost"))
    }

    @Test fun `tag resolution prefers an exact match then ignores case`() {
        assertEquals("Holiday", DeepLink.resolveTag("holiday", listOf("Holiday", "work")))
        assertEquals("holiday", DeepLink.resolveTag("holiday", listOf("Holiday", "holiday")))
        assertNull(DeepLink.resolveTag("trip", listOf("Holiday")))
    }
}
