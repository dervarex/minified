package com.dervarex.minified.launch.events.launch;

import com.dervarex.minified.events.Event;
import com.dervarex.minified.launch.launch.LaunchConfiguration;
import org.apiguardian.api.API;

/**
 * Gets fired when the Minecraft Process has been stopped
 *
 * @param exitCode            the exit code that was returned by the process
 * @param launchConfiguration the launch configuration that was used to launch the game
 * @param stopRequested       true if a {@link com.dervarex.minified.launch.events.control.StopGameEvent StopGameEvent} asked the game to stop,
 *                            a non-zero exit code isn't a crash then
 */
@API(status = API.Status.STABLE)
public record GameStoppedEvent(int exitCode, LaunchConfiguration launchConfiguration, boolean stopRequested) implements Event {

    /**
     * Creates the event for a game that stopped without being asked to
     *
     * @param exitCode            the exit code that was returned by the process
     * @param launchConfiguration the launch configuration that was used to launch the game
     */
    public GameStoppedEvent(int exitCode, LaunchConfiguration launchConfiguration) {
        this(exitCode, launchConfiguration, false);
    }
}
