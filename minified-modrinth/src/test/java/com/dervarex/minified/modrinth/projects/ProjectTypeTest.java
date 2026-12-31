package com.dervarex.minified.modrinth.projects;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProjectTypeTest {

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(ProjectType.MOD, ProjectType.fromApiValue("mod"));
        assertEquals(ProjectType.MODPACK, ProjectType.fromApiValue("modpack"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(ProjectType.MOD, ProjectType.fromApiValue("MOD"));
    }

    @Test
    void unknownValuesBecomeUnknown() {
        assertEquals(ProjectType.UNKNOWN, ProjectType.fromApiValue("not_real"));
    }

    @Test
    void nullStaysNull() {
        assertNull(ProjectType.fromApiValue(null));
    }

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("mod", ProjectType.MOD.getApiValue());
        assertEquals("modpack", ProjectType.MODPACK.getApiValue());
    }
}