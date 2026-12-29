package com.dervarex.minified.launch.launch;

import com.dervarex.minified.events.EventBus;
import com.dervarex.minified.launch.GlobalListeners;
import com.dervarex.minified.launch.events.control.StopGameEvent;
import com.dervarex.minified.launch.events.launch.GameProcessStartedEvent;
import com.dervarex.minified.launch.events.launch.GameStoppedEvent;
import com.dervarex.minified.launch.events.launch.NonZeroExitCodeEvent;
import com.dervarex.minified.launch.exceptions.launch.NonZeroExitCodeException;
import com.dervarex.minified.launch.launch.modding.vanilla.VanillaLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

// the "games" here are shell scripts, so no windows
@EnabledOnOs({OS.LINUX, OS.MAC})
@Timeout(20)
class StopRunningGameTest {
    @TempDir
    Path tempDir;

    @RegisterExtension
    final GlobalListeners listeners = new GlobalListeners();

    private final List<Integer> stopped = new ArrayList<>();
    private final List<Boolean> stopRequested = new ArrayList<>();
    private final List<Integer> crashed = new ArrayList<>();

    @ParameterizedTest
    @CsvSource({
            "false, false, 143",
            "true, false, 137",
            "false, true, 143",
            "true, true, 137"
    })
    void stoppingTheGameIsNotACrash(boolean force, boolean headless, int exitCode) throws Exception {
        listeners.subscribe(GameProcessStartedEvent.class, event -> EventBus.global().post(new StopGameEvent(force)));

        run("exec sleep 30", headless);

        assertEquals(List.of(exitCode), stopped);
        assertEquals(List.of(true), stopRequested);
        assertEquals(List.of(), crashed);
    }

    @Test
    void exitingWithAnErrorIsStillACrash() {
        // same code as a requested stop, but nobody asked for it
        assertThrows(NonZeroExitCodeException.class, () -> run("exit 143", false));

        assertEquals(List.of(143), stopped);
        assertEquals(List.of(false), stopRequested);
        assertEquals(List.of(143), crashed);
    }

    private void run(String script, boolean headless) throws Exception {
        LaunchConfiguration config = new LaunchConfiguration.Builder()
                .launcherName("MinifiedLauncher")
                .launcherVersion("1.0.0")
                .assetsDirectory(tempDir.resolve("assets"))
                .librariesDirectory(tempDir.resolve("libraries"))
                .jarFile(tempDir.resolve("client.jar"))
                .loader(new VanillaLoader("1.21.11"))
                .headless(headless)
                .build();
        LaunchContext context = new LaunchContext(null, config);
        listeners.subscribe(StopGameEvent.class, event -> context.requestStop(event.force()));
        listeners.subscribe(GameStoppedEvent.class, event -> {
            stopped.add(event.exitCode());
            stopRequested.add(event.stopRequested());
        });
        listeners.subscribe(NonZeroExitCodeEvent.class, event -> crashed.add(event.exitCode()));

        Launcher.launchProcess(List.of("sh", "-c", script), context, false);
    }
}
