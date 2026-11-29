package com.dervarex.minified.utils.shortcut.writer;

import com.dervarex.minified.utils.shortcut.Shortcut;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

final class WindowsShortcutWriter implements ShortcutWriter {

    private static final String ENV_PREFIX = "MINIFIED_SHORTCUT_";

    @Override
    public Path write(Shortcut s) throws IOException {
        Path target = s.execPath().toAbsolutePath();
        Path workDir = s.directory() != null
                ? s.directory().toAbsolutePath()
                : target.getParent();

        Map<String, String> values = new LinkedHashMap<>();
        values.put("TargetPath", target.toString());
        values.put("WorkingDirectory", workDir.toString());
        if (!s.argumentList().isEmpty()) {
            values.put("Arguments", s.argumentList().stream()
                    .map(ShortcutSupport::windowsArgQuote)
                    .collect(Collectors.joining(" ")));
        }
        if (s.icon() != null) {
            values.put("IconLocation", s.icon().toAbsolutePath().toString());
        }
        if (s.comment() != null && !s.comment().isEmpty()) {
            values.put("Description", s.comment());
        }

        StringBuilder ps = new StringBuilder();
        ps.append("$ws = New-Object -ComObject WScript.Shell; ");
        ps.append("$sc = $ws.CreateShortcut($env:").append(ENV_PREFIX).append("ShortcutPath); ");
        for (String property : values.keySet()) {
            ps.append("$sc.").append(property).append(" = $env:").append(ENV_PREFIX).append(property).append("; ");
        }
        ps.append("$sc.Save();");

        Files.createDirectories(s.shortcutPath().getParent());

        ProcessBuilder pb = new ProcessBuilder(
                "powershell", "-NoProfile", "-NonInteractive", "-Command", ps.toString()
        );
        Map<String, String> env = pb.environment();
        env.put(ENV_PREFIX + "ShortcutPath", s.shortcutPath().toAbsolutePath().toString());
        values.forEach((property, value) -> env.put(ENV_PREFIX + property, value));
        pb.redirectErrorStream(true);

        Process process = pb.start();
        // read it, or a chatty powershell fills the pipe and waits forever
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        try {
            if (process.waitFor() != 0) {
                throw new IOException("PowerShell shortcut creation failed: " + output);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            InterruptedIOException interrupted = new InterruptedIOException("Interrupted while creating shortcut");
            interrupted.initCause(e);
            throw interrupted;
        }
        return s.shortcutPath();
    }
}