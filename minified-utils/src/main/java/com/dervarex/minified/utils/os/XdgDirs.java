package com.dervarex.minified.utils.os;

import org.apiguardian.api.API;

import java.nio.file.Path;
import java.util.function.UnaryOperator;

/**
 * The XDG base directories from the
 * <a href="https://specifications.freedesktop.org/basedir-spec/latest/">freedesktop spec</a>
 */
@API(status = API.Status.EXPERIMENTAL, since = "v4.2.0")
public final class XdgDirs {

    private XdgDirs() {
    }

    /**
     * {@return $XDG_DATA_HOME, or ~/.local/share if it's unset, empty or not absolute}
     */
    public static Path dataHome() {
        return dataHome(System::getenv, System.getProperty("user.home"));
    }

    /**
     * Like {@link #dataHome()}, but with the environment and home directory already there
     *
     * @param env looks up an env variable, returns null if it's not set
     * @param home the user's home directory
     * @return $XDG_DATA_HOME, or home/.local/share if it's unset, empty or not absolute
     */
    public static Path dataHome(UnaryOperator<String> env, String home) {
        String xdg = env.apply("XDG_DATA_HOME");
        if (xdg != null && !xdg.isBlank()) {
            Path path = Path.of(xdg);
            if (path.isAbsolute()) {
                return path;
            }
        }
        return Path.of(home, ".local", "share");
    }
}
