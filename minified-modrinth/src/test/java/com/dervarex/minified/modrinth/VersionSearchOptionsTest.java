package com.dervarex.minified.modrinth;

import com.dervarex.minified.modrinth.loaders.ModLoader;
import com.dervarex.minified.modrinth.loaders.PluginLoader;
import com.dervarex.minified.modrinth.versions.VersionType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VersionSearchOptionsTest {

    @Test
    void matchesEverythingByDefault() {
        VersionSearchOptions options = VersionSearchOptions.builder().build();
        assertTrue(options.getGameVersions().isEmpty());
        assertTrue(options.getLoaders().isEmpty());
        assertTrue(options.getVersionTypes().isEmpty());
        assertNull(options.getFeatured());
        assertEquals(0, options.getLimit());
        assertEquals(0, options.getOffset());
    }

    @Test
    void keepsEveryOptionWithoutBlanksAndDuplicates() {
        VersionSearchOptions options = VersionSearchOptions.builder()
                .gameVersions("1.21.11", " 1.21.10 ", "", null, "1.21.11")
                .loaders(ModLoader.FABRIC, null, PluginLoader.PAPER, ModLoader.FABRIC)
                .versionTypes(VersionType.RELEASE, null, VersionType.BETA, VersionType.RELEASE)
                .featured(true)
                .limit(5)
                .offset(2)
                .build();
        assertEquals(List.of("1.21.11", "1.21.10"), options.getGameVersions());
        assertEquals(List.of(ModLoader.FABRIC, PluginLoader.PAPER), options.getLoaders());
        assertEquals(List.of(VersionType.RELEASE, VersionType.BETA), options.getVersionTypes());
        assertEquals(Boolean.TRUE, options.getFeatured());
        assertEquals(5, options.getLimit());
        assertEquals(2, options.getOffset());
    }

    @Test
    void nullArraysClearTheFilter() {
        VersionSearchOptions options = VersionSearchOptions.builder()
                .gameVersions("1.21.11").gameVersions((String[]) null)
                .loaders(ModLoader.FABRIC).loaders((ModLoader[]) null)
                .versionTypes(VersionType.RELEASE).versionTypes((VersionType[]) null)
                .build();
        assertTrue(options.getGameVersions().isEmpty());
        assertTrue(options.getLoaders().isEmpty());
        assertTrue(options.getVersionTypes().isEmpty());
    }

    @Test
    void refusesTheUnknownVersionType() {
        assertThrows(IllegalArgumentException.class, () -> VersionSearchOptions.builder().versionTypes(VersionType.UNKNOWN));
    }

    @Test
    void refusesNegativeLimitsAndOffsets() {
        assertThrows(IllegalArgumentException.class, () -> VersionSearchOptions.builder().limit(-1));
        assertThrows(IllegalArgumentException.class, () -> VersionSearchOptions.builder().offset(-1));
    }
}
