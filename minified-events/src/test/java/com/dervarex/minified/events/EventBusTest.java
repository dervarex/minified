package com.dervarex.minified.events;

import com.dervarex.minified.events.type.connection.CheckConnectionEvent;
import com.dervarex.minified.events.type.connection.OfflineEvent;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

class EventBusTest {

    @SuppressWarnings("removal")
    private final EventBus eventBus = new EventBus();
    private final List<String> heard = new ArrayList<>();

    @Test
    void everyListenerHearsItsEventInOrder() {
        eventBus.subscribe(CheckConnectionEvent.class, event -> heard.add("first"));
        eventBus.subscribe(CheckConnectionEvent.class, event -> heard.add("second"));

        eventBus.post(new CheckConnectionEvent());

        assertEquals(List.of("first", "second"), heard);
    }

    @Test
    void throwingListenerGoesToTheUncaughtExceptionHandler() {
        IllegalStateException failure = new IllegalStateException("broken listener");
        List<Throwable> handled = new ArrayList<>();
        Thread thread = Thread.currentThread();
        Thread.UncaughtExceptionHandler previous = thread.getUncaughtExceptionHandler();
        thread.setUncaughtExceptionHandler((t, e) -> handled.add(e));
        try {
            eventBus.subscribe(CheckConnectionEvent.class, event -> {
                throw failure;
            });
            eventBus.subscribe(CheckConnectionEvent.class, event -> heard.add("second"));

            eventBus.post(new CheckConnectionEvent());
        } finally {
            thread.setUncaughtExceptionHandler(previous);
        }

        assertEquals(List.of(failure), handled);
        assertEquals(List.of("second"), heard);
    }

    @Test
    void listenersOnlyHearTheirOwnEvent() {
        eventBus.subscribe(CheckConnectionEvent.class, event -> heard.add("checking"));

        eventBus.post(new OfflineEvent());

        assertEquals(List.of(), heard);
    }

    @Test
    void unsubscribedListenersHearNothing() {
        EventListener<OfflineEvent> listener = event -> heard.add("offline");
        eventBus.subscribe(OfflineEvent.class, listener);
        eventBus.unsubscribe(OfflineEvent.class, listener);

        eventBus.post(new OfflineEvent());

        assertEquals(List.of(), heard);
        assertDoesNotThrow(() -> eventBus.unsubscribe(OfflineEvent.class, listener));
    }

    @Test
    void listenersCanUnsubscribeThemselvesWhileBeingCalled() {
        eventBus.subscribe(OfflineEvent.class, new EventListener<>() {
            @Override
            public void onEvent(OfflineEvent event) {
                heard.add("once");
                eventBus.unsubscribe(OfflineEvent.class, this);
            }
        });

        eventBus.post(new OfflineEvent());
        eventBus.post(new OfflineEvent());

        assertEquals(List.of("once"), heard);
    }

    @Test
    void oneBrokenListenerDoesNotRuinItForTheOthers() {
        eventBus.subscribe(OfflineEvent.class, event -> {
            throw new IllegalStateException("some gui listener having a bad day");
        });
        eventBus.subscribe(OfflineEvent.class, event -> heard.add("still here"));

        assertDoesNotThrow(() -> eventBus.post(new OfflineEvent()));
        assertEquals(List.of("still here"), heard);
    }

    @Test
    void unsubscribingTheLastListenerDoesNotLoseOneSubscribingAtTheSameTime() throws InterruptedException {
        EventListener<CheckConnectionEvent> churn = event -> {};
        AtomicBoolean done = new AtomicBoolean();
        CountDownLatch started = new CountDownLatch(1);
        Thread other = new Thread(() -> {
            started.countDown();
            while (!done.get()) {
                eventBus.subscribe(CheckConnectionEvent.class, churn);
                eventBus.unsubscribe(CheckConnectionEvent.class, churn);
            }
        });
        other.start();
        started.await();

        int lost = 0;
        try {
            for (int i = 0; i < 20_000; i++) {
                AtomicInteger calls = new AtomicInteger();
                EventListener<CheckConnectionEvent> listener = event -> calls.incrementAndGet();
                eventBus.subscribe(CheckConnectionEvent.class, listener);
                eventBus.post(new CheckConnectionEvent());
                eventBus.unsubscribe(CheckConnectionEvent.class, listener);
                if (calls.get() != 1) {
                    lost++;
                }
            }
        } finally {
            done.set(true);
            other.join();
        }
        assertEquals(0, lost, "listeners that never got their event");
    }
}
