package com.dervarex.minified.modrinth.loaders;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModLoaderTest {

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("fabric", ModLoader.FABRIC.getApiValue());
        assertEquals("neoforge", ModLoader.NEOFORGE.getApiValue());
        assertEquals("risugamis-modloader", ModLoader.RISUGAMIS_MODLOADER.getApiValue());
        assertEquals("quilt", ModLoader.QUILT.getApiValue());
    }

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(ModLoader.FABRIC, ModLoader.fromApiValue("fabric"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(ModLoader.FABRIC, ModLoader.fromApiValue("FABRIC"));
        assertEquals(ModLoader.NEOFORGE, ModLoader.fromApiValue("NeoForge"));
    }

    @Test
    void nullStaysNull() {
        assertNull(ModLoader.fromApiValue(null));
    }

    @Test
    void unknownValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ModLoader.fromApiValue("unknown"));
    }
}