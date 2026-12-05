package com.dervarex.minified.utils.shortcut;

import com.dervarex.minified.utils.os.OS;
import com.dervarex.minified.utils.shortcut.writer.ShortcutSupport;
import com.dervarex.minified.utils.shortcut.writer.ShortcutWriter;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apiguardian.api.API;

/**
 * A desktop shortcut for a program
 */
@API(status = API.Status.STABLE)
public final class Shortcut {

    private final String name;
    private final Path shortcutPath;
    private final Path execPath;
    private final Path directory;
    private final Path icon;
    private final OS os;
    private final List<String> arguments;
    private final boolean terminal;
    private final String comment;

    private Shortcut(Builder b) {
        this.name = b.name;
        this.shortcutPath = b.shortcutPath;
        this.execPath = b.execPath;
        this.directory = b.directory;
        this.icon = b.icon;
        this.os = b.os;
        this.arguments = b.arguments;
        this.terminal = b.terminal;
        this.comment = b.comment;
    }

    /**
     * Writes the shortcut for its os
     *
     * @throws IOException if the file can't be written
     * @return where the shortcut got written
     */
    public Path write() throws IOException {
        return ShortcutWriter.forOS(os).write(this);
    }

    /**
     * {@return the name}
     */
    public String name() { return name; }
    /**
     * {@return where the shortcut gets written}
     */
    public Path shortcutPath() { return shortcutPath; }
    /**
     * {@return the program the shortcut runs}
     */
    public Path execPath() { return execPath; }
    /**
     * {@return the working directory, null uses the default}
     */
    public Path directory() { return directory; }
    /**
     * {@return the icon, null for none}
     */
    public Path icon() { return icon; }
    /**
     * {@return the os the shortcut is for}
     */
    public OS os() { return os; }
    /**
     * {@return the arguments joined with spaces, null if there are none}
     *
     * @deprecated the joined string loses where one argument ends and the next starts, use {@link #argumentList()}
     */
    @Deprecated(since = "4.2.0", forRemoval = true)
    public String arguments() { return arguments.isEmpty() ? null : String.join(" ", arguments); }
    /**
     * {@return the arguments passed to the program, each one is quoted on its own, never null}
     */
    @API(status = API.Status.EXPERIMENTAL, since = "v4.2.0")
    public List<String> argumentList() { return arguments; }
    /**
     * {@return true if it opens in a terminal, Linux only}
     */
    public boolean terminal() { return terminal; }
    /**
     * {@return the comment}
     */
    public String comment() { return comment; }

    /**
     * {@return a new {@link Builder}}
     */
    public static Builder builder() { return new Builder(); }

    /**
     * Builds a {@link Shortcut}, only the exec path is required
     */
    public static final class Builder {
        /**
         * Creates the builder
         */
        public Builder() {
        }


        private String name;
        private Path shortcutPath;
        private Path execPath;
        private Path directory;
        private Path icon;
        private OS os;
        private List<String> arguments = List.of();
        private boolean terminal;
        private String comment;

        /**
         * Sets the name
         *
         * @param name the name
         * @return this builder
         */
        public Builder name(String name) { this.name = name; return this; }
        /**
         * Sets the shortcut path
         *
         * @param p the shortcut path
         * @return this builder
         */
        public Builder shortcutPath(Path p) { this.shortcutPath = p; return this; }
        /**
         * Sets the program the shortcut runs
         *
         * @param p the program the shortcut runs
         * @return this builder
         */
        public Builder execPath(Path p) { this.execPath = p; return this; }
        /**
         * Sets the directory
         *
         * @param p the directory
         * @return this builder
         */
        public Builder directory(Path p) { this.directory = p; return this; }
        /**
         * Sets the icon
         *
         * @param p the icon
         * @return this builder
         */
        public Builder icon(Path p) { this.icon = p; return this; }
        /**
         * Sets the os
         *
         * @param os the os
         * @return this builder
         */
        public Builder os(OS os) { this.os = os; return this; }
        /**
         * Sets the args
         *
         * @param args the arguments, null for none
         * @throws NullPointerException if one of the arguments is null
         * @return this builder
         */
        @API(status = API.Status.EXPERIMENTAL, since = "v4.2.0")
        public Builder arguments(List<String> args) { this.arguments = args == null ? List.of() : List.copyOf(args); return this; }
        /**
         * Sets the arguments from one string <br>
         *
         * @param args the arguments, null for none
         * @return this builder
         * @deprecated use {@link #arguments(List)}, splitting a string is more like guessing
         */
        @Deprecated(since = "4.2.0", forRemoval = true)
        public Builder arguments(String args) { return arguments(splitArguments(args)); }

        private static List<String> splitArguments(String a) {
            List<String> out = new ArrayList<>();
            if (a == null) {
                return out;
            }
            StringBuilder current = new StringBuilder();
            boolean inQuotes = false;
            boolean hasToken = false;
            for (int i = 0; i < a.length(); i++) {
                char c = a.charAt(i);
                if (c == '"') {
                    inQuotes = !inQuotes;
                    hasToken = true;
                } else if (Character.isWhitespace(c) && !inQuotes) {
                    if (hasToken) {
                        out.add(current.toString());
                        current.setLength(0);
                        hasToken = false;
                    }
                } else {
                    current.append(c);
                    hasToken = true;
                }
            }
            if (hasToken) {
                out.add(current.toString());
            }
            return out;
        }
        /**
         * Sets if it opens in a terminal, Linux only
         *
         * @param t true for a terminal
         * @return this builder
         */
        public Builder terminal(boolean t) { this.terminal = t; return this; }
        /**
         * Sets the comment
         *
         * @param c the comment
         * @return this builder
         */
        public Builder comment(String c) { this.comment = c; return this; }

        /**
         * Builds the shortcut <br>
         * Without an os, we use the current one. <br>
         * Without a name, it's the program's file name without the extension. <br>
         * Without a shortcut path, it goes on the desktop, or into $XDG_DATA_HOME/applications (default ~/.local/share/applications) on Linux
         *
         * @throws IllegalStateException if the exec path is missing
         * @throws IllegalArgumentException if the name is missing and the exec path has no file name
         * @return the shortcut
         */
        public Shortcut build() {
            if (execPath == null) {
                throw new IllegalStateException("execPath is required");
            }
            Builder resolved = copy();
            if (resolved.os == null) {
                resolved.os = OS.getCurrentOS();
            }
            if (resolved.name == null || resolved.name.isBlank()) {
                resolved.name = ShortcutSupport.deriveName(execPath);
            }
            if (resolved.shortcutPath == null) {
                resolved.shortcutPath = ShortcutSupport.defaultShortcutPath(resolved.os, resolved.name);
            }
            return new Shortcut(resolved);
        }

        private Builder copy() {
            Builder c = new Builder();
            c.name = name;
            c.shortcutPath = shortcutPath;
            c.execPath = execPath;
            c.directory = directory;
            c.icon = icon;
            c.os = os;
            c.arguments = arguments;
            c.terminal = terminal;
            c.comment = comment;
            return c;
        }
    }
}
