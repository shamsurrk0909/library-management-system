package com.library.service;

import com.library.event.LibraryEvent;
import com.library.event.LibraryEventListener;
import com.library.exception.LendingException;
import com.library.model.Book;
import com.library.model.BookCopy;
import com.library.model.Patron;
import com.library.notification.Notifier;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

/**
 * FIFO reservation queues per title. Acts as an Observer: when a copy is returned it is put on
 * hold for the first patron in line, who is then notified.
 */
public class ReservationService implements LibraryEventListener {
    private static final Logger LOG = Logger.getLogger(ReservationService.class.getName());

    private final PatronService patrons;
    private final CatalogService catalog;
    private final InventoryService inventory;
    private final Notifier notifier;
    private final Map<String, Deque<String>> queues = new HashMap<>(); // isbn -> patron ids

    public ReservationService(PatronService patrons, CatalogService catalog,
                              InventoryService inventory, Notifier notifier) {
        this.patrons = patrons;
        this.catalog = catalog;
        this.inventory = inventory;
        this.notifier = notifier;
    }

    /** @return the patron's 1-based position in the queue */
    public synchronized int reserve(String patronId, String isbn) {
        Patron patron = patrons.getPatron(patronId);
        Book book = catalog.requireBook(isbn);
        if (inventory.findAvailableCopy(book.isbn(), patronId, null).isPresent()) {
            throw new LendingException("\"" + book.title() + "\" is available now; check it out instead");
        }
        Deque<String> queue = queues.computeIfAbsent(book.isbn(), k -> new ArrayDeque<>());
        if (queue.contains(patronId)) {
            throw new LendingException(patron.getName() + " already reserved \"" + book.title() + "\"");
        }
        queue.addLast(patronId);
        LOG.info(patron.getName() + " reserved \"" + book.title() + "\" (position " + queue.size() + ")");
        return queue.size();
    }

    public synchronized boolean cancel(String patronId, String isbn) {
        Deque<String> queue = queues.get(Book.normalizeIsbn(isbn));
        boolean removed = queue != null && queue.remove(patronId);
        if (removed) {
            LOG.info("Reservation cancelled by patron " + patronId + " for " + isbn);
        }
        return removed;
    }

    public synchronized List<String> getQueue(String isbn) {
        Deque<String> queue = queues.get(Book.normalizeIsbn(isbn));
        return queue == null ? List.of() : List.copyOf(queue);
    }

    @Override
    public void onEvent(LibraryEvent event) {
        if (event instanceof LibraryEvent.BookReturned returned) {
            handleReturn(returned);
        }
    }

    private synchronized void handleReturn(LibraryEvent.BookReturned returned) {
        Deque<String> queue = queues.get(returned.isbn());
        if (queue == null || queue.isEmpty()) {
            return;
        }
        String nextPatronId = queue.pollFirst();
        BookCopy copy = inventory.getCopy(returned.copyId());
        copy.placeOnHold(nextPatronId);
        Patron patron = patrons.getPatron(nextPatronId);
        String title = catalog.requireBook(returned.isbn()).title();
        LOG.info("Copy " + copy.getCopyId() + " held for " + patron.getName());
        notifier.notify(patron, "\"" + title + "\" is now available at branch " + copy.getBranchId()
                + ". It is on hold for you - please check it out.");
    }
}
