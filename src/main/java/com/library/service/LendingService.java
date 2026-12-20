package com.library.service;

import com.library.event.EventPublisher;
import com.library.event.LibraryEvent;
import com.library.exception.LendingException;
import com.library.model.Book;
import com.library.model.BookCopy;
import com.library.model.Loan;
import com.library.model.Patron;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/** Checkout and return. Publishes events; knows nothing about reservations or notifications. */
public class LendingService {
    private static final Logger LOG = Logger.getLogger(LendingService.class.getName());

    private final PatronService patrons;
    private final CatalogService catalog;
    private final InventoryService inventory;
    private final EventPublisher events;
    private final Clock clock;
    private final Map<String, Loan> activeLoans = new ConcurrentHashMap<>(); // copyId -> loan

    public LendingService(PatronService patrons, CatalogService catalog, InventoryService inventory,
                          EventPublisher events, Clock clock) {
        this.patrons = patrons;
        this.catalog = catalog;
        this.inventory = inventory;
        this.events = events;
        this.clock = clock;
    }

    public Loan checkout(String patronId, String isbn) {
        return checkout(patronId, isbn, null);
    }

    /** @param preferredBranchId branch to pick a copy from if possible; may be null */
    public synchronized Loan checkout(String patronId, String isbn, String preferredBranchId) {
        Patron patron = patrons.getPatron(patronId);
        Book book = catalog.requireBook(isbn);
        if (!patron.canBorrowMore()) {
            throw new LendingException(patron.getName() + " reached the limit of "
                    + patron.getMaxActiveLoans() + " active loans");
        }
        BookCopy copy = inventory.findAvailableCopy(book.isbn(), patronId, preferredBranchId)
                .orElseThrow(() -> new LendingException(
                        "No copy of \"" + book.title() + "\" is available; consider reserving it"));

        copy.markBorrowed();
        LocalDate today = LocalDate.now(clock);
        Loan loan = new Loan(copy.getCopyId(), book.isbn(), patronId, today,
                today.plusDays(patron.getLoanPeriodDays()));
        patron.recordLoan(loan);
        activeLoans.put(copy.getCopyId(), loan);

        LOG.info(patron.getName() + " borrowed \"" + book.title() + "\" (" + copy.getCopyId()
                + ") due " + loan.getDueOn());
        events.publish(new LibraryEvent.BookCheckedOut(patronId, book.isbn(), copy.getCopyId(), loan.getDueOn()));
        return loan;
    }

    public Loan returnBook(String copyId) {
        return returnBook(copyId, null);
    }

    /** @param returnBranchId branch where the copy is dropped off; null keeps its current branch */
    public synchronized Loan returnBook(String copyId, String returnBranchId) {
        Loan loan = activeLoans.get(copyId);
        if (loan == null) {
            throw new LendingException("Copy is not on loan: " + copyId);
        }
        BookCopy copy = inventory.checkIn(copyId, returnBranchId);
        loan.markReturned(LocalDate.now(clock));
        activeLoans.remove(copyId);

        LOG.info("Returned " + copyId + " (patron " + loan.getPatronId() + ") at branch " + copy.getBranchId());
        events.publish(new LibraryEvent.BookReturned(loan.getPatronId(), loan.getIsbn(), copyId, copy.getBranchId()));
        return loan;
    }

    public List<Loan> getActiveLoans() {
        return activeLoans.values().stream().sorted(Comparator.comparing(Loan::getCopyId)).toList();
    }

    public List<Loan> getOverdueLoans() {
        LocalDate today = LocalDate.now(clock);
        return getActiveLoans().stream().filter(l -> l.isOverdue(today)).toList();
    }
}
