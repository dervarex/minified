---
title: GameStoppedEvent
description: Fired once the Minecraft process has exited.
---

## When it fires

`Launcher.launchMinecraft(...)` blocks on `Process.waitFor()` after posting <a href="/events/launch/gamestartevent" class="link">`GameStartEvent`</a>, so this event fires exactly once, synchronously, whenever the Minecraft process exits for any reason - a normal quit, a crash, or the process being killed externally. Since `launchMinecraft(...)` itself is blocking, code after the call only resumes once this event has already fired.

`exitCode` is the raw exit code returned by the JVM process (`0` on a clean exit; a non-zero value on a crash, forced termination, or Java throwing an uncaught error before the game loop could start). After a non-zero exit code, Minified posts `NonZeroExitCodeEvent` and `launchMinecraft(...)` throws a `NonZeroExitCodeException`.

The exception is a game you stopped yourself with <a href="/events/launch/stopgameevent" class="link">`StopGameEvent`</a>: `exitCode` is still the real one (usually `143` on Linux, or `137` with `force`), but `stopRequested` is `true` and it's not treated as a crash. So don't use `exitCode != 0` alone to detect crashes, check `stopRequested` too or listen to `NonZeroExitCodeEvent` instead.

```java
eventBus.subscribe(GameStoppedEvent.class, event -> {
    if (event.exitCode() != 0 && !event.stopRequested()) {
        // the game crashed
    }
});
```
