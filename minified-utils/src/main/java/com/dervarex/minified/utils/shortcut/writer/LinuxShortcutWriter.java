package com.dervarex.minified.utils.shortcut.writer;

import com.dervarex.minified.utils.shortcut.Shortcut;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

final class LinuxShortcutWriter implements ShortcutWriter {

    @Override
    public Path write(Shortcut s) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("[Desktop Entry]\n");
        sb.append("Type=Application\n");
        sb.append("Name=").append(ShortcutSupport.escapeDesktop(s.name())).append('\n');

        if (s.comment() != null) {
            sb.append("Comment=").append(ShortcutSupport.escapeDesktop(s.comment())).append('\n');
        }

        sb.append("Exec=").append(buildExecLine(s)).append('\n');

        if (s.directory() != null) {
            sb.append("Path=").append(escapePath(s.directory())).append('\n');
        }
        if (s.icon() != null) {
            sb.append("Icon=").append(escapePath(s.icon())).append('\n');
        }

        sb.append("Terminal=").append(s.terminal()).append('\n');
        sb.append("Categories=Utility;\n");

        Path target = s.shortcutPath();
        Files.createDirectories(target.getParent());
        Files.writeString(target, sb.toString(), StandardCharsets.UTF_8);
        target.toFile().setExecutable(true, false);
        return target;
    }

    private static String escapePath(Path p) {
        return p.toAbsolutePath().toString()
                .replace("\\", "\\\\")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private String buildExecLine(Shortcut s) {
        StringBuilder sb = new StringBuilder();
        sb.append(ShortcutSupport.desktopExecQuote(s.execPath().toAbsolutePath().toString()));
        for (String argument : s.argumentList()) {
            sb.append(' ').append(ShortcutSupport.desktopExecQuote(argument));
        }
        return sb.toString();
    }
}