package com.hydro.salimvand

import com.hydro.salimvand.data.ReferenceCreateRules
import com.hydro.salimvand.data.remote.ApiConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReferenceCreateRulesTest {
    @Test
    fun brandAndSupplierNamesAreRequired() {
        assertEquals(
            ReferenceCreateRules.NAME_REQUIRED_MESSAGE,
            ReferenceCreateRules.validateBrand(" ")
        )
        assertEquals(
            ReferenceCreateRules.NAME_REQUIRED_MESSAGE,
            ReferenceCreateRules.validateSupplier("", null, null)
        )
        assertNull(ReferenceCreateRules.validateBrand("Bosch"))
    }

    @Test
    fun supplierContractLimitsAndMobileAreEnforced() {
        assertEquals(
            ReferenceCreateRules.SUPPLIER_NAME_TOO_LONG_MESSAGE,
            ReferenceCreateRules.validateSupplier("ن".repeat(151), null, null)
        )
        assertNull(ReferenceCreateRules.validateSupplier("ن".repeat(150), null, null))
        assertEquals(
            ReferenceCreateRules.INVALID_MOBILE_MESSAGE,
            ReferenceCreateRules.validateSupplier("تامین", "0912", null)
        )
        assertNull(ReferenceCreateRules.validateSupplier("تامین", "09123456789", null))
        assertNull(ReferenceCreateRules.validateSupplier("تامین", "", ""))
    }

    @Test
    fun onlineCreateRolesMatchServerPolicy() {
        assertTrue(ApiConfig.isBrandCreateRoleAllowed("seller"))
        assertTrue(ApiConfig.isBrandCreateRoleAllowed("warehouse"))
        assertTrue(ApiConfig.isBrandCreateRoleAllowed("super_admin"))
        assertFalse(ApiConfig.isSupplierCreateRoleAllowed("seller"))
        assertFalse(ApiConfig.isSupplierCreateRoleAllowed("unknown"))
        assertTrue(ApiConfig.isSupplierCreateRoleAllowed("accountant"))
    }

    @Test
    fun persianAndArabicDigitsAreNormalizedForServer() {
        assertEquals("09123456789", ReferenceCreateRules.normalizeMobile("۰۹۱۲۳۴۵۶۷۸۹"))
        assertEquals("09123456789", ReferenceCreateRules.normalizeMobile("٠٩١٢٣٤٥٦٧٨٩"))
        assertTrue(ReferenceCreateRules.isValidMobile("۰۹۱۲۳۴۵۶۷۸۹"))
    }
}
