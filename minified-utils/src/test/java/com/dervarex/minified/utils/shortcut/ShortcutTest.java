package com.dervarex.minified.utils.shortcut;

import com.dervarex.minified.utils.os.OS;
import com.dervarex.minified.utils.os.XdgDirs;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShortcutTest {

    @TempDir
    Path tempDir;

    @Test
    void fillsInNameAndPathFromTheExecutable() {
        String originalHome = System.getProperty("user.home");
        try {
            System.setProperty("user.home", tempDir.toString());

            Shortcut shortcut = Shortcut.builder()
                    .execPath(Path.of("/opt/minified/Minified Launcher.sh"))
                    .os(OS.LINUX)
                    .build();

            assertEquals("Minified Launcher", shortcut.name());
            assertEquals(XdgDirs.dataHome().resolve("applications/minified-launcher.desktop"), shortcut.shortcutPath());
        } finally {
            System.setProperty("user.home", originalHome);
        }
    }

    @Test
    void needsSomethingToStart() {
        assertThrows(IllegalStateException.class, () -> Shortcut.builder().name("Nothing").build());
    }

    @Test
    @SuppressWarnings("removal")
    void theOldStringArgumentsGetSplit() {
        Shortcut shortcut = Shortcut.builder()
                .execPath(Path.of("/opt/minified"))
                .arguments("  --profile \"My Pack\" --empty \"\"  ")
                .build();

        assertEquals(List.of("--profile", "My Pack", "--empty", ""), shortcut.argumentList());
        assertEquals("--profile My Pack --empty ", shortcut.arguments());
    }

    @Test
    @SuppressWarnings("removal")
    void noArgumentsIsAnEmptyList() {
        Shortcut shortcut = Shortcut.builder().execPath(Path.of("/opt/minified")).build();

        assertEquals(List.of(), shortcut.argumentList());
        assertEquals(null, shortcut.arguments());
    }
}
