package com.dervarex.minified.modrinth.versions;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VersionStatusTest {

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(VersionStatus.LISTED, VersionStatus.fromApiValue("listed"));
        assertEquals(VersionStatus.ARCHIVED, VersionStatus.fromApiValue("archived"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(VersionStatus.LISTED, VersionStatus.fromApiValue("LISTED"));
    }

    @Test
    void unknownValuesBecomeUnknown() {
        assertEquals(VersionStatus.UNKNOWN, VersionStatus.fromApiValue("nope"));
    }

    @Test
    void nullStaysNull() {
        assertNull(VersionStatus.fromApiValue(null));
    }

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("listed", VersionStatus.LISTED.getApiValue());
        assertEquals("archived", VersionStatus.ARCHIVED.getApiValue());
    }
}