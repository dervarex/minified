package com.dervarex.minified.modrinth.projects;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class EnvironmentTest {

    @Test
    void findsConstantsByTheirApiValue() {
        assertEquals(Environment.CLIENT_AND_SERVER, Environment.fromApiValue("client_and_server"));
        assertEquals(Environment.SERVER_ONLY, Environment.fromApiValue("server_only"));
    }

    @Test
    void findsConstantsInAnyCase() {
        assertEquals(Environment.CLIENT_AND_SERVER, Environment.fromApiValue("CLIENT_AND_SERVER"));
    }

    @Test
    void unknownValuesBecomeUnknown() {
        assertEquals(Environment.UNKNOWN, Environment.fromApiValue("not_real"));
    }

    @Test
    void nullStaysNull() {
        assertNull(Environment.fromApiValue(null));
    }

    @Test
    void apiValuesAreWhatModrinthExpects() {
        assertEquals("client_and_server", Environment.CLIENT_AND_SERVER.getApiValue());
        assertEquals("server_only", Environment.SERVER_ONLY.getApiValue());
    }
}