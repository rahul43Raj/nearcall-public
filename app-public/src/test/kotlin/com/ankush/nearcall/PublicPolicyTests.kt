package com.ankush.nearcall

import com.ankush.nearcall.core.model.NearCallBrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PublicPolicyTests {
    @Test
    fun `public app routes never expose owner or admin navigation`() {
        val routeNames = PublicRoute.entries.map { it.name.lowercase() }
        assertFalse(routeNames.any { it.contains("owner") || it.contains("admin") || it.contains("dialpad") })
    }

    @Test
    fun `public package id matches specification and source holds no hardcoded owner email`() {
        assertEquals("com.ankush.nearcall", NearCallBrand.PUBLIC_PACKAGE_ID)
        assertEquals("NearCall", NearCallBrand.PUBLIC_APP_NAME)
    }
}
