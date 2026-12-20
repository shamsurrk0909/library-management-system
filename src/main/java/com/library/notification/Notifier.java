package com.library.notification;

import com.library.model.Patron;

/** Delivery channel for patron notifications (email/SMS in a real system). */
public interface Notifier {
    void notify(Patron patron, String message);
}
