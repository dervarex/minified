package com.dervarex.minified.utils.shortcut.writer;

import com.dervarex.minified.utils.os.OS;
import com.dervarex.minified.utils.os.XdgDirs;

import java.nio.file.Path;
import java.nio.file.Paths;
import org.apiguardian.api.API;

/**
 * Helpers for the shortcut writers
 */
@API(status = API.Status.STABLE)
public final class ShortcutSupport {

    private ShortcutSupport() {}

    /**
     * {@return the file name without the extension}
     *
     * @param execPath the program
     */
    public static String deriveName(Path execPath) {
        if (execPath.getFileName() == null) {
            throw new IllegalArgumentException("execPath has no file name: " + execPath);
        }
        String fileName = execPath.getFileName().toString();
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    /**
     * {@return the desktop on Windows and macOS, $XDG_DATA_HOME/applications (default ~/.local/share/applications) on Linux}
     *
     * @param os the os
     * @param name the shortcut name
     */
    public static Path defaultShortcutPath(OS os, String name) {
        String safe = sanitize(name);
        Path home = Paths.get(System.getProperty("user.home"));

        return switch (os) {
            case WINDOWS -> home.resolve("Desktop").resolve(safe + ".lnk");
            case MACOS -> home.resolve("Desktop").resolve(safe + ".command");
            case LINUX, UNKNOWN -> XdgDirs.dataHome().resolve("applications")
                    .resolve(safe.toLowerCase().replace(' ', '-') + ".desktop");
        };
    }

    /**
     * {@return the string with characters that aren't allowed in file names replaced by _}
     *
     * @param s the string
     */
    public static String sanitize(String s) {
        return s.replaceAll("[\\\\/:*?\"<>|]", "_");
    }

    /**
     * {@return the string escaped for a value in a .desktop file}
     *
     * @param s the string
     */
    public static String escapeDesktop(String s) {
        return s.replace("\\", "\\\\").replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ');
    }

    /**
     * Quotes an argument for the Exec= key of a .desktop file, see the freedesktop spec
     *
     * @param s the argument
     * @return the quoted argument
     */
    public static String desktopExecQuote(String s) {
        String quoted = s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("`", "\\`")
                .replace("$", "\\$");
        // the string-level escaping runs before the quoting, so every backslash has to be doubled once more
        return '"' + quoted.replace("\\", "\\\\")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("%", "%%") + '"';
    }

    /**
     * {@return the string in single quotes for a shell}
     *
     * @param s the string
     */
    public static String shellQuote(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    /**
     * {@return the string in single quotes for PowerShell} <br>
     *
     * @param s the string
     */
    public static String psQuote(String s) {
        return "'" + s.replaceAll("(['\u2018\u2019\u201A\u201B])", "$1$1") + "'";
    }

    /**
     * Quotes one argument for a Windows command line, the way CommandLineToArgvW and the C runtime split it again
     *
     * @param s the argument
     * @return the argument, in double quotes if it needs them
     */
    @API(status = API.Status.EXPERIMENTAL, since = "v4.2.0")
    public static String windowsArgQuote(String s) {
        if (!s.isEmpty() && s.chars().noneMatch(c -> c == ' ' || c == '\t' || c == '\n' || c == 0x0B || c == '"')) {
            return s;
        }
        StringBuilder sb = new StringBuilder("\"");
        int backslashes = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                backslashes++;
                continue;
            }
            sb.append("\\".repeat(c == '"' ? backslashes * 2 + 1 : backslashes));
            backslashes = 0;
            sb.append(c);
        }
        sb.append("\\".repeat(backslashes * 2)).append('"');
        return sb.toString();
    }
}