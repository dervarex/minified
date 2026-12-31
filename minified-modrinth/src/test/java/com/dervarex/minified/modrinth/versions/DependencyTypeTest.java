package com.dervarex.minified.modrinth.versions;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DependencyTypeTest {

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(DependencyType.REQUIRED, DependencyType.fromApiValue("required"));
        assertEquals(DependencyType.OPTIONAL, DependencyType.fromApiValue("optional"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(DependencyType.REQUIRED, DependencyType.fromApiValue("REQUIRED"));
    }

    @Test
    void unknownValuesBecomeUnknown() {
        assertEquals(DependencyType.UNKNOWN, DependencyType.fromApiValue("nope"));
    }

    @Test
    void nullStaysNull() {
        assertNull(DependencyType.fromApiValue(null));
    }

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("required", DependencyType.REQUIRED.getApiValue());
        assertEquals("optional", DependencyType.OPTIONAL.getApiValue());
    }
}