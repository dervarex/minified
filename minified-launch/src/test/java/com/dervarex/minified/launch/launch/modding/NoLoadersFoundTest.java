package com.dervarex.minified.launch.launch.modding;

import com.dervarex.minified.launch.exceptions.loader.NoLoadersFoundException;
import com.dervarex.minified.launch.launch.modding.fabric.FabricLoaderFetcher;
import com.dervarex.minified.launch.launch.modding.forge.api.ForgeVersionFetcher;
import com.dervarex.minified.launch.launch.modding.neoforge.api.NeoVersionFetcher;
import com.dervarex.minified.launch.launch.modding.quilt.QuiltLoaderFetcher;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NoLoadersFoundTest {

    private static final String UNKNOWN_MINECRAFT = "1.99";

    @Test
    void unknownMinecraftVersionsHaveNoLatestForge() {
        NoLoadersFoundException e = assertThrows(NoLoadersFoundException.class,
                () -> new ForgeVersionFetcher().getLatest(UNKNOWN_MINECRAFT));
        assertEquals("FORGE", e.getLoader());
    }

    @Test
    void unknownMinecraftVersionsHaveNoRecommendedForge() {
        assertThrows(NoLoadersFoundException.class, () -> new ForgeVersionFetcher().getRecommended(UNKNOWN_MINECRAFT));
    }

    @Test
    void unknownMinecraftVersionsHaveNoLatestFabric() {
        NoLoadersFoundException e = assertThrows(NoLoadersFoundException.class,
                () -> FabricLoaderFetcher.getLatestLoaderVersion(UNKNOWN_MINECRAFT));
        assertEquals("FABRIC", e.getLoader());
    }

    @Test
    void unknownMinecraftVersionsHaveNoFabricProfile() {
        NoLoadersFoundException e = assertThrows(NoLoadersFoundException.class,
                () -> FabricLoaderFetcher.getProfileJson(UNKNOWN_MINECRAFT, FabricLoaderFetcher.getLatestLoaderVersion()));
        assertEquals("FABRIC", e.getLoader());
    }

    @Test
    void unknownMinecraftVersionsHaveNoLatestQuilt() {
        NoLoadersFoundException e = assertThrows(NoLoadersFoundException.class,
                () -> QuiltLoaderFetcher.getLatestLoaderVersion(UNKNOWN_MINECRAFT));
        assertEquals("QUILT", e.getLoader());
    }

    @Test
    void unknownMinecraftVersionsHaveNoQuiltProfile() {
        assertThrows(NoLoadersFoundException.class, () -> QuiltLoaderFetcher.getProfileJson(UNKNOWN_MINECRAFT, "0.28.0"));
    }

    @Test
    void unknownMinecraftVersionsHaveNoLatestNeoforge() {
        NoLoadersFoundException e = assertThrows(NoLoadersFoundException.class,
                () -> new NeoVersionFetcher().getLatest(UNKNOWN_MINECRAFT));
        assertEquals("NEOFORGE", e.getLoader());
    }
}
