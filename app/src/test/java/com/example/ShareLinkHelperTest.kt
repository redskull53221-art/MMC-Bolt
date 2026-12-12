package com.example

import com.example.data.share.ShareLinkHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareLinkHelperTest {

    @Test
    fun buildAndExtractRoundTrip_handlesFullUrlsAndRawIds() {
        val url = ShareLinkHelper.buildPublicUrl("shr_abc123XYZ")
        assertEquals("https://mmcbolt.app/share/shr_abc123XYZ", url)
        assertEquals("shr_abc123XYZ", ShareLinkHelper.extractShareId(url))
        assertEquals("shr_abc123XYZ", ShareLinkHelper.extractShareId("mmcbolt://share/shr_abc123XYZ"))
        assertEquals("shr_abc123XYZ", ShareLinkHelper.extractShareId("https://mmcbolt.app/share/shr_abc123XYZ/?ref=app#top"))
        assertEquals("shr_abc123XYZ", ShareLinkHelper.extractShareId("  shr_abc123XYZ  "))
    }

    @Test
    fun extractShareId_rejectsInvalidOrMalformedInputs() {
        assertNull(ShareLinkHelper.extractShareId(null))
        assertNull(ShareLinkHelper.extractShareId("   "))
        assertNull(ShareLinkHelper.extractShareId("https://mmcbolt.app/other/shr_abc"))
        assertNull(ShareLinkHelper.extractShareId("../secret"))
        assertNull(ShareLinkHelper.extractShareId("shr bad spaces"))
    }
}
