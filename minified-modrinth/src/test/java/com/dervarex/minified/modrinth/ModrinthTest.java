package com.dervarex.minified.modrinth;

import com.dervarex.minified.events.EventBus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModrinthTest {

    @Test
    void usesModrinthsUrlByDefault() {
        Modrinth modrinth = Modrinth.connect();
        assertEquals(Modrinth.DEFAULT_BASE_URL, modrinth.getBaseUrl());
    }

    @Test
    void usesTheGivenBaseUrl() {
        Modrinth modrinth = Modrinth.connect("http://test");
        assertEquals("http://test", modrinth.getBaseUrl());
    }

    @Test
    void trimsTheBaseUrl() {
        Modrinth modrinth = Modrinth.connect("  http://test  ");
        assertEquals("http://test", modrinth.getBaseUrl());
    }

    @Test
    void removesTrailingSlashesFromTheBaseUrl() {
        Modrinth modrinth = Modrinth.connect("http://test///");
        assertEquals("http://test", modrinth.getBaseUrl());
    }

    @Test
    void refusesANullBaseUrl() {
        assertThrows(NullPointerException.class, () -> Modrinth.connect((String) null));
    }

    @Test
    void refusesABlankBaseUrl() {
        assertThrows(IllegalArgumentException.class, () -> Modrinth.connect("   "));
    }

    @Test
    void postsToTheGlobalEventBusByDefault() {
        assertSame(EventBus.global(), Modrinth.connect("http://test").getEventBus());
    }

    @Test
    @SuppressWarnings("removal")
    void refusesANullEventBus() {
        assertThrows(NullPointerException.class, () -> Modrinth.connect("http://test", null));
    }

    @Test
    @SuppressWarnings("removal")
    void usesTheGivenEventBus() {
        EventBus eventBus = new EventBus();
        assertSame(eventBus, Modrinth.connect("http://test", eventBus).getEventBus());
    }

    @Test
    void hasAProjectsClient() {
        Modrinth modrinth = Modrinth.connect("http://test");
        assertNotNull(modrinth.projects());
    }

    @Test
    void hasAVersionsClient() {
        Modrinth modrinth = Modrinth.connect("http://test");
        assertNotNull(modrinth.versions());
    }

    @Test
    void hasATagsClient() {
        Modrinth modrinth = Modrinth.connect("http://test");
        assertNotNull(modrinth.tags());
    }

    @Test
    void hasAUsersClient() {
        Modrinth modrinth = Modrinth.connect("http://test");
        assertNotNull(modrinth.users());
    }

    @Test
    void hasATeamsClient() {
        Modrinth modrinth = Modrinth.connect("http://test");
        assertNotNull(modrinth.teams());
    }
}