package com.dervarex.minified.modrinth.loaders;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PluginPlatformTest {

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("bungeecord", PluginPlatform.BUNGEECORD.getApiValue());
        assertEquals("geyserextension", PluginPlatform.GEYSER_EXTENSION.getApiValue());
        assertEquals("velocity", PluginPlatform.VELOCITY.getApiValue());
        assertEquals("waterfall", PluginPlatform.WATERFALL.getApiValue());
    }

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(PluginPlatform.BUNGEECORD, PluginPlatform.fromApiValue("bungeecord"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(PluginPlatform.VELOCITY, PluginPlatform.fromApiValue("VELOCITY"));
    }

    @Test
    void nullStaysNull() {
        assertNull(PluginPlatform.fromApiValue(null));
    }

    @Test
    void unknownValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> PluginPlatform.fromApiValue("unknown"));
    }
}