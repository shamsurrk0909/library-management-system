package com.library.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

public class InMemoryEventPublisher implements EventPublisher {
    private static final Logger LOG = Logger.getLogger(InMemoryEventPublisher.class.getName());
    private final List<LibraryEventListener> listeners = new CopyOnWriteArrayList<>();

    @Override
    public void subscribe(LibraryEventListener listener) { listeners.add(listener); }

    @Override
    public void publish(LibraryEvent event) {
        LOG.fine(() -> "Publishing " + event);
        for (LibraryEventListener listener : listeners) {
            try {
                listener.onEvent(event);
            } catch (RuntimeException e) {
                // one faulty subscriber must never break lending or the other subscribers
                LOG.log(Level.SEVERE, "Listener failed for event " + event, e);
            }
        }
    }
}
