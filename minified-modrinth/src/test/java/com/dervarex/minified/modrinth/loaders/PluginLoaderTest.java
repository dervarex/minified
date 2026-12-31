package com.dervarex.minified.modrinth.loaders;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PluginLoaderTest {

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("paper", PluginLoader.PAPER.getApiValue());
        assertEquals("sponge", PluginLoader.SPONGE.getApiValue());
    }

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(PluginLoader.PAPER, PluginLoader.fromApiValue("paper"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(PluginLoader.SPIGOT, PluginLoader.fromApiValue("SPIGOT"));
    }

    @Test
    void nullStaysNull() {
        assertNull(PluginLoader.fromApiValue(null));
    }

    @Test
    void unknownValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> PluginLoader.fromApiValue("unknown"));
    }
}