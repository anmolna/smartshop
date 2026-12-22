package com.shopsmart.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.shopsmart.user.Role;
import com.shopsmart.user.User;
import org.junit.jupiter.api.Test;

class SecurityRulesTest {

    @Test
    void locksAfterFiveFailedLogins() {
        LoginAttempts attempts = new LoginAttempts();
        for (int i = 0; i < 4; i++) attempts.failed("a@b.com");
        assertFalse(attempts.isLocked("a@b.com"));
        attempts.failed("a@b.com");
        assertTrue(attempts.isLocked("a@b.com"));
    }

    @Test
    void linkingGoogleRemovesUnverifiedPasswordAndRevokesSessions() {
        User user = new User("a@b.com", "A", "hash", Role.CUSTOMER);
        user.linkGoogle("sub-1");
        assertNull(user.getPasswordHash());
        assertEquals(1, user.getTokenVersion());
    }

    @Test
    void rejectsShortJwtSecret() {
        assertThrows(IllegalStateException.class, () -> new TokenService("short", false));
    }
}
