package com.library.event;

/** Observer Pattern: subscribers react to events without the publisher knowing about them. */
@FunctionalInterface
public interface LibraryEventListener {
    void onEvent(LibraryEvent event);
}
