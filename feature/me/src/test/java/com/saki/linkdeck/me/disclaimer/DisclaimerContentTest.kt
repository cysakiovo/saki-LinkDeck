// SPDX-License-Identifier: GPL-3.0-only
package com.saki.linkdeck.me.disclaimer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisclaimerContentTest {
    @Test
    fun currentVersionMatchesAssetName() {
        assertEquals(1, DisclaimerContent.CURRENT_VERSION)
        assertEquals("disclaimer_v" + DisclaimerContent.CURRENT_VERSION + ".md", DisclaimerContent.ASSET_NAME)
    }

    @Test
    fun needsConsentUntilAccepted() {
        assertTrue(DisclaimerContent.needsConsent(0))
        assertTrue(DisclaimerContent.needsConsent(-1))
        assertFalse(DisclaimerContent.needsConsent(DisclaimerContent.CURRENT_VERSION))
    }

    @Test
    fun bumpRequiresReconsent() {
        val nextVersion = DisclaimerContent.CURRENT_VERSION + 1
        assertTrue(DisclaimerContent.needsConsent(nextVersion - 1))
        assertFalse(DisclaimerContent.needsConsent(nextVersion))
    }
}
