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
        assertEquals("🍕", displayedIconToken("emoji:🍕", lucideNames = emptySet()))
        assertNull(displayedIconToken(null, lucideNames = setOf("pizza")))
        assertNull(displayedIconToken("🍕", lucideNames = setOf("pizza")))
        assertNull(displayedIconToken("material:pizza", lucideNames = setOf("pizza")))
    }

    @Test fun lucideKeysShowForEveryoneWhenTheNameIsKnown() {
        val names = setOf("pizza", "wallet")
        assertEquals("lucide:pizza", displayedIconToken("lucide:pizza", lucideNames = names))
        // A name a later icon set drops falls back to no icon instead of failing.
        assertNull(displayedIconToken("lucide:rocket", lucideNames = names))
    }

    @Test fun lucideNamesComeOnlyFromLucideTokens() {
        assertEquals("pizza", lucideIconName("lucide:pizza"))
        assertNull(lucideIconName("🍕"))
        assertNull(lucideIconName(null))
        assertNull(lucideIconName("emoji:🍕"))
    }
}
