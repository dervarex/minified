package com.dervarex.minified.auth.user;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OfflineUserTest {

    @Test
    void keepsTheUsername() {
        OfflineUser user = new OfflineUser("Notch");
        assertEquals("Notch", user.username());
    }

    @Test
    void getsTheUuidOfflineServersExpect() {
        OfflineUser user = new OfflineUser("Notch");

        UUID expected = UUID.nameUUIDFromBytes(
                ("OfflinePlayer:Notch").getBytes(StandardCharsets.UTF_8));

        assertNotNull(user.getMinecraftUUID());
        assertEquals(expected, user.getMinecraftUUID().getDashed());
    }

    @Test
    void differentUsernamesHaveDifferentUuids() {
        OfflineUser a = new OfflineUser("Notch");
        OfflineUser b = new OfflineUser("Herobrine");

        assertNotEquals(a.getMinecraftUUID().getDashed(),
                b.getMinecraftUUID().getDashed());
    }

    @Test
    void isEqualToItself() {
        OfflineUser user = new OfflineUser("Notch");
        assertTrue(user.equals(user));
    }

    @Test
    void usersWithTheSameUsernameAreEqual() {
        OfflineUser a = new OfflineUser("Notch");
        OfflineUser b = new OfflineUser("Notch");
        assertEquals(a, b);
    }

    @Test
    void usersWithDifferentUsernamesAreNotEqual() {
        OfflineUser a = new OfflineUser("Notch");
        OfflineUser b = new OfflineUser("Herobrine");
        assertNotEquals(a, b);
    }

    @Test
    void isNotEqualToNull() {
        assertNotEquals(null, new OfflineUser("Notch"));
    }

    @Test
    void isNotEqualToOtherTypes() {
        assertNotEquals("Notch", new OfflineUser("Notch"));
    }

    @Test
    void equalUsersHaveTheSameHashCode() {
        assertEquals(new OfflineUser("Notch").hashCode(),
                new OfflineUser("Notch").hashCode());
    }

    @Test
    void toStringContainsTheUsernameAndUuid() {
        String s = new OfflineUser("Notch").toString();
        assertTrue(s.contains("Notch"));
        assertTrue(s.contains("uuid="));
    }
}