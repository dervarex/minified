package com.dervarex.minified.modrinth.versions;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VersionTypeTest {

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(VersionType.RELEASE, VersionType.fromApiValue("release"));
        assertEquals(VersionType.BETA, VersionType.fromApiValue("beta"));
        assertEquals(VersionType.ALPHA, VersionType.fromApiValue("alpha"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(VersionType.RELEASE, VersionType.fromApiValue("RELEASE"));
    }

    @Test
    void unknownValuesBecomeUnknown() {
        assertEquals(VersionType.UNKNOWN, VersionType.fromApiValue("nope"));
    }

    @Test
    void nullStaysNull() {
        assertNull(VersionType.fromApiValue(null));
    }

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("release", VersionType.RELEASE.getApiValue());
        assertEquals("beta", VersionType.BETA.getApiValue());
    }
}