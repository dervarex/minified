package com.dervarex.minified.utils.shortcut.writer;

import com.dervarex.minified.utils.os.OS;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ShortcutSupportTest {

    @Test
    void namesComeFromTheFileWithoutItsExtension() {
        assertEquals("minified", ShortcutSupport.deriveName(Path.of("/opt/minified.exe")));
        assertEquals("minified", ShortcutSupport.deriveName(Path.of("/opt/minified")));
        assertEquals(".hidden", ShortcutSupport.deriveName(Path.of("/opt/.hidden")));
    }

    @Test
    void windowsAndMacShortcutsGoOnTheDesktop() {
        Path home = Path.of(System.getProperty("user.home"));

        assertEquals(home.resolve("Desktop/a_b.lnk"), ShortcutSupport.defaultShortcutPath(OS.WINDOWS, "a/b"));
        assertEquals(home.resolve("Desktop/a_b.command"), ShortcutSupport.defaultShortcutPath(OS.MACOS, "a:b"));
    }

    @Test
    void quotingSurvivesApostrophes() {
        assertEquals("'it'\\''s'", ShortcutSupport.shellQuote("it's"));
        assertEquals("'it''s'", ShortcutSupport.psQuote("it's"));
    }

    @Test
    void desktopExecPathsSurviveSpecialCharacters() {
        assertEquals("\"/home/a \\\\$HOME \\\\` \\\\\" \\\\\\\\ 100%%\"",
                ShortcutSupport.desktopExecQuote("/home/a $HOME ` \" \\ 100%"));
    }

    @Test
    void powershellQuotingDoublesCurlyQuotesToo() {
        assertEquals("'My’’; calc; ’’Pack'", ShortcutSupport.psQuote("My’; calc; ’Pack"));
        assertEquals("'‘‘a‚‚b‛‛'", ShortcutSupport.psQuote("‘a‚b‛"));
    }

    @Test
    void desktopExecQuotingKeepsNewlinesOnOneLine() {
        assertEquals("\"a\\nb\\rc\"", ShortcutSupport.desktopExecQuote("a\nb\rc"));
    }

    @Test
    void windowsArgumentsAreQuotedLikeCommandLineToArgvW() {
        assertEquals("plain", ShortcutSupport.windowsArgQuote("plain"));
        assertEquals("C:\\dir\\", ShortcutSupport.windowsArgQuote("C:\\dir\\"));
        assertEquals("\"\"", ShortcutSupport.windowsArgQuote(""));
        assertEquals("\"a b\"", ShortcutSupport.windowsArgQuote("a b"));
        assertEquals("\"say \\\"hi\\\"\"", ShortcutSupport.windowsArgQuote("say \"hi\""));
        assertEquals("\"C:\\my dir\\\\\"", ShortcutSupport.windowsArgQuote("C:\\my dir\\"));
        assertEquals("\"a\\\\\\\"b\"", ShortcutSupport.windowsArgQuote("a\\\"b"));
    }
}
