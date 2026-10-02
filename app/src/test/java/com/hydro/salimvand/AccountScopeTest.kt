package com.hydro.salimvand

import com.hydro.salimvand.data.AccountScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountScopeTest {
    @Test
    fun stableServerIdsAreComparedBeforeDisplayNames() {
        assertFalse(AccountScope.isDifferent("id:42", "old-name", "42", "renamed-user"))
        assertTrue(AccountScope.isDifferent("id:42", "same-name", "43", "same-name"))
    }

    @Test
    fun legacyInstallFallsBackToCaseInsensitiveUsername() {
        assertFalse(AccountScope.isDifferent(null, "  SellerA ", "", "sellera"))
        assertTrue(AccountScope.isDifferent(null, "sellerA", "", "sellerB"))
    }

    @Test
    fun restoredWorkWithoutPersistedIdentityHasUnknownOwner() {
        assertTrue(AccountScope.isOwnerUnknown(null, "", hasLocalData = true))
        assertFalse(AccountScope.isOwnerUnknown(null, "sellerA", hasLocalData = true))
        assertFalse(AccountScope.isOwnerUnknown("id:42", "", hasLocalData = true))
        assertFalse(AccountScope.isOwnerUnknown(null, "", hasLocalData = false))
    }

    @Test
    fun newIdentityUsesServerIdWhenAvailable() {
        assertEquals("id:42", AccountScope.key(" 42 ", "sellerA"))
        assertEquals("username:sellera", AccountScope.key("", " SellerA "))
    }
}
