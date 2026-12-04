package com.dervarex.minified.modrinth;

import com.dervarex.minified.events.Event;
import com.dervarex.minified.events.EventBus;
import com.dervarex.minified.events.EventListener;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Subscribes on {@link EventBus#global()} and unsubscribes everything again later
 */
public final class GlobalListeners implements AfterEachCallback {
    private final List<Runnable> unsubscribes = new CopyOnWriteArrayList<>();

    public <T extends Event> void subscribe(Class<T> type, EventListener<T> listener) {
        EventBus.global().subscribe(type, listener);
        unsubscribes.add(() -> EventBus.global().unsubscribe(type, listener));
    }

    @Override
    public void afterEach(ExtensionContext context) {
        unsubscribes.forEach(Runnable::run);
        unsubscribes.clear();
    }
}
