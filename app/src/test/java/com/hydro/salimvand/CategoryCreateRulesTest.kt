package com.hydro.salimvand

import com.hydro.salimvand.data.CategoryCreateRules
import com.hydro.salimvand.data.remote.CategoryCreateRequest
import kotlinx.serialization.json.Json
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull

class CategoryCreateRulesTest {
    @Test
    fun requiredFieldsUseServerMessage() {
        assertEquals(
            CategoryCreateRules.REQUIRED_MESSAGE,
            CategoryCreateRules.validate(" ", "INT")
        )
        assertEquals(
            CategoryCreateRules.REQUIRED_MESSAGE,
            CategoryCreateRules.validate("داخلی", "")
        )
    }

    @Test
    fun nameHasServerLimit() {
        assertEquals(
            CategoryCreateRules.INVALID_NAME_MESSAGE,
            CategoryCreateRules.validate("ن".repeat(101), "INT")
        )
        assertNull(CategoryCreateRules.validate("ن".repeat(100), "INT"))
    }

    @Test
    fun codeAcceptsOnlyTwoToTenLatinCharacters() {
        assertEquals(
            CategoryCreateRules.INVALID_CODE_MESSAGE,
            CategoryCreateRules.validate("داخلی", "I")
        )
        assertEquals(
            CategoryCreateRules.INVALID_CODE_MESSAGE,
            CategoryCreateRules.validate("داخلی", "۱۲")
        )
        assertEquals(
            CategoryCreateRules.INVALID_CODE_MESSAGE,
            CategoryCreateRules.validate("داخلی", "ABCDEFGHIJK")
        )
        assertNull(CategoryCreateRules.validate("داخلی", "int-01_X"))
    }

    @Test
    fun codeIsNormalizedForServerAndCache() {
        assertEquals("INT-01_X", CategoryCreateRules.normalizeCode(" int-01_x "))
    }

    @Test
    fun codeInputFiltersCharactersBeforeUppercaseAndTruncation() {
        assertEquals("INT", CategoryCreateRules.filterCodeInput(" i ن n t "))
        assertEquals("AB_C-D", CategoryCreateRules.filterCodeInput("ab_c-d"))
        assertEquals("AB", CategoryCreateRules.filterCodeInput("۱۲ab"))
        assertEquals("ABCDEFGHIJ", CategoryCreateRules.filterCodeInput("abcdefghijk"))
    }

    @Test
    fun requestOmitsSlugAndUnspecifiedOptionalFields() {
        val json = Json { encodeDefaults = false; explicitNulls = false }
        val encoded = json.encodeToString(
            CategoryCreateRequest.serializer(),
            CategoryCreateRequest(name = "دستهٔ داخلی", code = "INT")
        )
        assertFalse(encoded.contains("slug"))
        assertFalse(encoded.contains("parentId"))
        assertFalse(encoded.contains("sort"))

        val withSort = json.encodeToString(
            CategoryCreateRequest.serializer(),
            CategoryCreateRequest(name = "دستهٔ داخلی", code = "INT", sort = 3)
        )
        assertEquals(true, withSort.contains("\"sort\":3"))
    }
}
