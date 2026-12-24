package com.dervarex.minified.events;

import org.apiguardian.api.API;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Posts events to everyone subscribed to them
 */
@API(status = API.Status.STABLE)
public final class EventBus {
    private static final EventBus GLOBAL = new EventBus();

    private final Map<Class<?>, List<EventListener<?>>> listeners = new ConcurrentHashMap<>();

    /**
     * Creates an event bus without listeners
     *
     * @deprecated every module posts to {@link #global()}, subscribe there
     */
    @Deprecated(forRemoval = true, since = "v4.2.0")
    public EventBus() {}

    /**
     * {@return the shared bus every module posts to}
     * <p>
     * Subscribe here once to get events from all other modules that post:
     * <pre>{@code
     * EventBus.global().subscribe(SomeEvent.class, event -> {
     *     // ...
     * });
     * }</pre>
     */
    @API(status = API.Status.STABLE, since = "v4.2.0")
    public static EventBus global() {
        return GLOBAL;
    }

    /**
     * Subscribes to an event
     * <p>
     * Example usage:
     * <pre>{@code
     * // replace SomeEvent with any event you'd like to listen to
     * eventBus.subscribe(SomeEvent.class, event -> {
     *     // Code here will get executed when the event gets triggered
     * });
     * }</pre>
     *
     * @param type     the event class
     * @param listener gets called every time the event is posted
     * @param <T>      the event type
     */
    @API(status = API.Status.STABLE)
    public <T extends Event> void subscribe(Class<T> type, EventListener<T> listener) {
        listeners.compute(type, (k, list) -> {
            List<EventListener<?>> result = list == null ? new CopyOnWriteArrayList<>() : list;
            result.add(listener);
            return result;
        });
    }

    /**
     * Unsubscribe to an Event
     * Unsubscribing might not seem useful at first, but it's important for a clean and fast launcher.
     * For example, if the user closes some GUI that displays it, listening to an event that triggers often would waste resources
     * Additionally, forgetting to unsubscribe can eventually lead to memory leaks, which you usually do not want
     * @param type the listener class you subscribed to
     * @param listener the listener object got from subscribing
     * @param <T> the event type
     */
    @API(status = API.Status.STABLE)
    public <T extends Event> void unsubscribe(
            Class<T> type,
            EventListener<T> listener
    ) {
        // removing the empty list has to be atomic with subscribe, or a listener added in between gets lost
        listeners.computeIfPresent(type, (k, list) -> {
            list.remove(listener);
            return list.isEmpty() ? null : list;
        });
    }

    /**
     * Posting an Event Update
     * This one's mostly used internally for posting event updates,
     * but can be used by the Launcher to Stop the Game for example
     * <p>
     * If a listener throws, the other listeners still run and the exception goes to the
     * {@link Thread.UncaughtExceptionHandler} of the posting thread
     *
     * @param event the event
     * @param <T>   the event type
     */
    @SuppressWarnings("unchecked")
    @API(status = API.Status.STABLE)
    public <T extends Event> void post(T event) {
        for (EventListener<?> listener : listeners.getOrDefault(event.getClass(), List.of())) {
            // one broken listener shouldn't take down the others or whoever posted (like a running download)
            try {
                ((EventListener<T>) listener).onEvent(event);
            } catch (RuntimeException e) {
                Thread thread = Thread.currentThread();
                thread.getUncaughtExceptionHandler().uncaughtException(thread, e);
            }
        }
    }

}