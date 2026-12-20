package com.library.notification;

import com.library.model.Patron;
import java.util.logging.Logger;

public class LoggingNotifier implements Notifier {
    private static final Logger LOG = Logger.getLogger(LoggingNotifier.class.getName());

    @Override
    public void notify(Patron patron, String message) {
        LOG.info("NOTIFY " + patron.getName() + " <" + patron.getEmail() + ">: " + message);
    }
}
