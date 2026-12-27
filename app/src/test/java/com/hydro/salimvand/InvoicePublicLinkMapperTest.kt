package com.hydro.salimvand

import com.hydro.salimvand.data.remote.InvoicePublicLinkMapper
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class InvoicePublicLinkMapperTest {
    private val json = Json

    @Test
    fun activeLinkIsReadWithoutCreatingAToken() {
        val root = json.parseToJsonElement(
            """{"ok":true,"data":{"publicShortCode":"ABC123","linkExpiresAt":"2027-01-01T00:00:00Z"}}"""
        )
        val link = InvoicePublicLinkMapper.fromResponse("invoice-1", root)
        assertNotNull(link)
        assertEquals("invoice-1", link!!.invoiceId)
        assertEquals("https://salimvand.ir/i/ABC123", link.url)
        assertEquals("2027-01-01T00:00:00Z", link.expiresAt)
    }

    @Test
    fun unavailableOrExpiredReadIsNullRatherThanAnInstructionToPost() {
        val unavailable = json.parseToJsonElement(
            """{"ok":true,"data":{"publicShortCode":null,"available":false,"reason":"not_stored"}}"""
        )
        val expired = json.parseToJsonElement(
            """{"ok":true,"data":{"publicShortCode":null,"available":false,"reason":"expired"}}"""
        )
        assertNull(InvoicePublicLinkMapper.fromResponse("invoice-1", unavailable))
        assertNull(InvoicePublicLinkMapper.fromResponse("invoice-1", expired))
    }
}
