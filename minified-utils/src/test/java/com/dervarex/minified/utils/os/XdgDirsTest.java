package com.dervarex.minified.utils.os;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class XdgDirsTest {

    private static final String HOME = Path.of("/home/someone").toAbsolutePath().toString();

    @Test
    void usesXdgDataHomeWhenSet() {
        String xdg = Path.of("/data/xdg").toAbsolutePath().toString();
        assertEquals(Path.of(xdg), XdgDirs.dataHome(Map.of("XDG_DATA_HOME", xdg)::get, HOME));
    }

    @Test
    void fallsBackWhenUnset() {
        assertEquals(Path.of(HOME, ".local", "share"), XdgDirs.dataHome(Map.<String, String>of()::get, HOME));
    }

    @Test
    void fallsBackWhenBlank() {
        assertEquals(Path.of(HOME, ".local", "share"), XdgDirs.dataHome(Map.of("XDG_DATA_HOME", "  ")::get, HOME));
    }

    @Test
    void ignoresRelativePaths() {
        assertEquals(Path.of(HOME, ".local", "share"), XdgDirs.dataHome(Map.of("XDG_DATA_HOME", "relative/dir")::get, HOME));
    }
}
