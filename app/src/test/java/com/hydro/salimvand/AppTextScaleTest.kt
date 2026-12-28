package com.hydro.salimvand

import com.hydro.salimvand.util.AppTextScale
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue

class AppTextScaleTest {
    @Test
    fun defaultScaleIsWithinSupportedRange() {
        assertEquals(AppTextScale.DEFAULT, AppTextScale.coerce(AppTextScale.DEFAULT))
        assertTrue(AppTextScale.MIN < AppTextScale.DEFAULT)
        assertTrue(AppTextScale.DEFAULT < AppTextScale.MAX)
    }

    @Test
    fun scaleIsClampedToSupportedRange() {
        assertEquals(AppTextScale.MIN, AppTextScale.coerce(0f))
        assertEquals(AppTextScale.MAX, AppTextScale.coerce(2f))
        assertEquals(1.1f, AppTextScale.coerce(1.1f))
    }

    @Test
    fun invalidScaleFallsBackToDefault() {
        assertEquals(AppTextScale.DEFAULT, AppTextScale.coerce(Float.NaN))
    }
}
