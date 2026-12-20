package com.library.event;

public interface EventPublisher {
    void subscribe(LibraryEventListener listener);
    void publish(LibraryEvent event);
}
