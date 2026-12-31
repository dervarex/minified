package com.dervarex.minified.modrinth.loaders;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShaderLoaderTest {

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("iris", ShaderLoader.IRIS.getApiValue());
        assertEquals("optifine", ShaderLoader.OPTIFINE.getApiValue());
        assertEquals("vanilla", ShaderLoader.VANILLA_SHADER.getApiValue());
        assertEquals("canvas", ShaderLoader.CANVAS.getApiValue());
    }

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(ShaderLoader.IRIS, ShaderLoader.fromApiValue("iris"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(ShaderLoader.OPTIFINE, ShaderLoader.fromApiValue("OPTIFINE"));
    }

    @Test
    void nullStaysNull() {
        assertNull(ShaderLoader.fromApiValue(null));
    }

    @Test
    void unknownValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ShaderLoader.fromApiValue("unknown"));
    }
}