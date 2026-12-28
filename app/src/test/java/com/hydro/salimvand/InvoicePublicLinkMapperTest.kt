package com.hydro.salimvand

import com.hydro.salimvand.data.remote.InvoicePublicLinkMapper
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun invalidShortCodeAndExpiryAreNotAcceptedAsReadyLinks() {
        val invalidCode = json.parseToJsonElement(
            """{"ok":true,"data":{"publicShortCode":"../private","linkExpiresAt":"2027-01-01T00:00:00Z"}}"""
        )
        val invalidExpiry = json.parseToJsonElement(
            """{"ok":true,"data":{"publicShortCode":"ABC123","linkExpiresAt":"not-a-date"}}"""
        )
        assertNull(InvoicePublicLinkMapper.fromResponse("invoice-1", invalidCode))
        assertNull(InvoicePublicLinkMapper.fromResponse("invoice-1", invalidExpiry))
    }

    @Test
    fun cachedLinkExpiresAtTheServerDeadline() {
        val link = com.hydro.salimvand.data.InvoicePublicLink(
            invoiceId = "invoice-1",
            url = "https://salimvand.ir/i/ABC123",
            expiresAt = "2027-01-01T00:00:00Z"
        )
        val beforeDeadline = java.time.Instant.parse("2026-12-31T23:59:59Z").toEpochMilli()
        val atDeadline = java.time.Instant.parse("2027-01-01T00:00:00Z").toEpochMilli()
        assertTrue(link.isUsable(beforeDeadline))
        assertFalse(link.isUsable(atDeadline))
        assertTrue(link.isExpired(atDeadline))
    }
}
