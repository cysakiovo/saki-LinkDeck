// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionCompareTest {
    @Test
    fun normalizeStripsPrefixAndBuild() {
        assertEquals("1.2.3", VersionCompare.normalize(" v1.2.3 "))
        assertEquals("1.2.3", VersionCompare.normalize("V1.2.3+build7"))
        assertEquals("", VersionCompare.normalize(null))
    }

    @Test
    fun compareUsesNumericSegments() {
        assertTrue(VersionCompare.compare("1.10.0", "1.9.0") > 0)
        assertEquals(0, VersionCompare.compare("1.0", "1.0.0"))
        assertTrue(VersionCompare.compare("2.0.0", "10.0.0") < 0)
    }

    @Test
    fun prereleaseIsSmallerThanRelease() {
        assertTrue(VersionCompare.compare("1.0.0-beta1", "1.0.0") < 0)
        assertTrue(VersionCompare.compare("1.0.0-beta2", "1.0.0-beta1") > 0)
    }

    @Test
    fun isNewerOnlyForGreater() {
        assertTrue(VersionCompare.isNewer("v1.1.0", "1.0.0"))
        assertFalse(VersionCompare.isNewer("1.0.0", "1.0.0"))
        assertFalse(VersionCompare.isNewer("0.9.9", "1.0.0"))
    }

    @Test
    fun inRangeIncludesBoundsAndIgnoresBlank() {
        assertTrue(VersionCompare.inRange("1.0.0", "1.0.0", "1.0.0"))
        assertFalse(VersionCompare.inRange("1.0.0", "1.0.1", null))
        assertFalse(VersionCompare.inRange("1.2.0", null, "1.1.0"))
        assertTrue(VersionCompare.inRange("1.0.0", null, null))
        assertTrue(VersionCompare.inRange("1.0.0", "  ", ""))
    }
}
