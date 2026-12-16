package com.azimulkabir.actua.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryIconTest {
    @Test fun parsesAndRoundTripsPrefixedKeys() {
        val emoji = CategoryIcon.parse("emoji:🍕")
        assertEquals(CategoryIcon("emoji", "🍕"), emoji)
        assertEquals("emoji:🍕", emoji.toString())
        assertEquals(CategoryIcon("lucide", "pizza"), CategoryIcon.parse("lucide:pizza"))
        listOf("", "🍕", ":🍕", "emoji:", "emoji: ").forEach { assertNull(CategoryIcon.parse(it)) }
    }

    @Test fun reservesSpaceOnlyWhenAnOfferedRowHasAnIcon() {
        val icons = mapOf("dining" to "🍕")
        assertFalse(reservesCategoryIconSlot(emptyMap(), sequenceOf("dining")))
        assertFalse(reservesCategoryIconSlot(icons, sequenceOf("rent", null)))
        assertFalse(reservesCategoryIconSlot(icons, emptySequence()))
        assertTrue(reservesCategoryIconSlot(icons, sequenceOf("rent", "dining")))
    }

    @Test fun emojiKeysShowForEveryone() {
        assertEquals("🍕", displayedIconToken("emoji:🍕", isSupporter = false, lucideNames = emptySet()))
        assertEquals("🍕", displayedIconToken("emoji:🍕", isSupporter = true, lucideNames = emptySet()))
        assertNull(displayedIconToken(null, isSupporter = true, lucideNames = setOf("pizza")))
        assertNull(displayedIconToken("🍕", isSupporter = true, lucideNames = setOf("pizza")))
        assertNull(displayedIconToken("material:pizza", isSupporter = true, lucideNames = setOf("pizza")))
    }

    @Test fun lucideKeysShowOnlyForSupportersAndKnownNames() {
        val names = setOf("pizza", "wallet")
        assertEquals("lucide:pizza", displayedIconToken("lucide:pizza", isSupporter = true, lucideNames = names))
        // A lapsed supporter's stored key stays stored but shows nothing until the status returns.
        assertNull(displayedIconToken("lucide:pizza", isSupporter = false, lucideNames = names))
        // A name a later icon set drops falls back to no icon instead of failing.
        assertNull(displayedIconToken("lucide:rocket", isSupporter = true, lucideNames = names))
    }

    @Test fun lucideNamesComeOnlyFromLucideTokens() {
        assertEquals("pizza", lucideIconName("lucide:pizza"))
        assertNull(lucideIconName("🍕"))
        assertNull(lucideIconName(null))
        assertNull(lucideIconName("emoji:🍕"))
    }
}
