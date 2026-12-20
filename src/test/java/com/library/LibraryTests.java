package com.library;

import com.library.config.LibrarySystem;
import com.library.config.LoggingConfig;
import com.library.exception.DuplicateEntityException;
import com.library.exception.EntityNotFoundException;
import com.library.exception.LendingException;
import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.model.Branch;
import com.library.model.CopyStatus;
import com.library.model.Loan;
import com.library.model.Patron;
import com.library.model.PatronType;
import com.library.search.AuthorSearchStrategy;
import com.library.search.IsbnSearchStrategy;
import com.library.search.TitleSearchStrategy;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;

/**
 * Dependency-free test runner (no JUnit needed): each case builds a fresh system, asserts, and
 * the process exits non-zero if anything fails.
 * Run: java -cp target/classes:target/test-classes com.library.LibraryTests
 */
public class LibraryTests {

    /** Clock the tests can move forward to simulate overdue loans. */
    static class MutableClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T10:00:00Z");
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
        void advanceDays(long days) { now = now.plus(Duration.ofDays(days)); }
    }

    static final Book CLEAN = new Book("9780132350884", "Clean Code", "Robert C. Martin", 2008, "Programming");
    static final Book EFFECTIVE = new Book("9780134685991", "Effective Java", "Joshua Bloch", 2018, "Programming");
    static final Book DUNE = new Book("9780441172719", "Dune", "Frank Herbert", 1965, "Science Fiction");

    static MutableClock clock;
    static List<String> notifications;
    static LibrarySystem lib;
    static Patron alice;
    static Patron bob;

    static void setUp() {
        clock = new MutableClock();
        notifications = new ArrayList<>();
        lib = LibrarySystem.create(clock, (patron, msg) -> notifications.add(patron.getId() + ": " + msg));
        lib.branches().addBranch(new Branch("CEN", "Central", "-"));
        lib.branches().addBranch(new Branch("RIV", "Riverside", "-"));
        for (Book b : List.of(CLEAN, EFFECTIVE, DUNE)) {
            lib.catalog().addBook(b);
        }
        lib.catalog().addCopies(CLEAN.isbn(), "CEN", 1);
        lib.catalog().addCopies(EFFECTIVE.isbn(), "RIV", 2);
        lib.catalog().addCopies(DUNE.isbn(), "CEN", 1);
        alice = lib.patrons().registerPatron(PatronType.STUDENT, "Alice", "alice@example.com");
        bob = lib.patrons().registerPatron(PatronType.REGULAR, "Bob", "bob@example.com");
    }

    public static void main(String[] args) {
        LoggingConfig.init(Level.WARNING);
        int failed = 0;
        int total = 0;
        for (var test : tests()) {
            total++;
            try {
                setUp();
                test.body().run();
                System.out.println("PASS  " + test.name());
            } catch (Throwable t) {
                failed++;
                System.out.println("FAIL  " + test.name() + " -> " + t);
            }
        }
        System.out.println("\n" + (total - failed) + "/" + total + " tests passed");
        System.exit(failed == 0 ? 0 : 1);
    }

    record TestCase(String name, Runnable body) { }

    static List<TestCase> tests() {
        return List.of(
            new TestCase("add duplicate book is rejected", () ->
                expect(DuplicateEntityException.class, () -> lib.catalog().addBook(CLEAN))),

            new TestCase("update book changes details", () -> {
                lib.catalog().updateBook(new Book(CLEAN.isbn(), "Clean Code 2e", "Robert C. Martin", 2020, "Programming"));
                eq("Clean Code 2e", lib.catalog().requireBook(CLEAN.isbn()).title());
            }),

            new TestCase("update unknown book fails", () ->
                expect(EntityNotFoundException.class, () -> lib.catalog().updateBook(new Book("9780306406157", "X", "Y", 2000)))),

            new TestCase("remove book deletes its copies", () -> {
                lib.catalog().removeBook(DUNE.isbn());
                check(lib.catalog().findByIsbn(DUNE.isbn()).isEmpty(), "book should be gone");
                eq(0, lib.inventory().getCopies(DUNE.isbn()).size());
            }),

            new TestCase("cannot remove a book that is borrowed", () -> {
                lib.lending().checkout(alice.getId(), CLEAN.isbn());
                expect(LibraryException.class, () -> lib.catalog().removeBook(CLEAN.isbn()));
            }),

            new TestCase("invalid ISBN rejected", () ->
                expect(IllegalArgumentException.class, () -> new Book("123", "T", "A", 2000))),

            new TestCase("search by title, author and ISBN", () -> {
                eq(1, lib.catalog().search(new TitleSearchStrategy(), "clean").size());
                eq(1, lib.catalog().search(new AuthorSearchStrategy(), "bloch").size());
                eq("Dune", lib.catalog().search(new IsbnSearchStrategy(), "978-0-44-117271-9").get(0).title());
                eq(0, lib.catalog().search(new TitleSearchStrategy(), "nothing").size());
            }),

            new TestCase("patron details can be updated", () -> {
                lib.patrons().updatePatron(alice.getId(), "Alice B", "ab@example.com");
                eq("Alice B", lib.patrons().getPatron(alice.getId()).getName());
                expect(IllegalArgumentException.class, () -> lib.patrons().updatePatron(alice.getId(), "", "x@y.z"));
            }),

            new TestCase("checkout and return update inventory and history", () -> {
                Loan loan = lib.lending().checkout(alice.getId(), CLEAN.isbn());
                eq(0L, lib.inventory().countAvailable(CLEAN.isbn()));
                eq(1L, lib.inventory().countBorrowed(CLEAN.isbn()));
                eq(1, alice.getActiveLoans().size());
                lib.lending().returnBook(loan.getCopyId());
                eq(1L, lib.inventory().countAvailable(CLEAN.isbn()));
                eq(0, alice.getActiveLoans().size());
                eq(1, lib.patrons().getBorrowingHistory(alice.getId()).size());
                check(!alice.getBorrowingHistory().get(0).isActive(), "loan should be closed");
            }),

            new TestCase("checkout fails when no copy is available", () -> {
                lib.lending().checkout(alice.getId(), CLEAN.isbn());
                expect(LendingException.class, () -> lib.lending().checkout(bob.getId(), CLEAN.isbn()));
            }),

            new TestCase("return of a copy that is not on loan fails", () ->
                expect(LendingException.class, () -> lib.lending().returnBook("COPY-0001"))),

            new TestCase("loan limit depends on patron type (polymorphism)", () -> {
                lib.catalog().addCopies(EFFECTIVE.isbn(), "RIV", 2); // 4 copies total
                for (int i = 0; i < 3; i++) {
                    lib.lending().checkout(bob.getId(), EFFECTIVE.isbn()); // REGULAR max = 3
                }
                expect(LendingException.class, () -> lib.lending().checkout(bob.getId(), EFFECTIVE.isbn()));
                lib.lending().checkout(alice.getId(), EFFECTIVE.isbn()); // STUDENT still has room
            }),

            new TestCase("due date follows patron type", () -> {
                Loan student = lib.lending().checkout(alice.getId(), CLEAN.isbn());
                Loan regular = lib.lending().checkout(bob.getId(), DUNE.isbn());
                eq(14L, java.time.temporal.ChronoUnit.DAYS.between(student.getBorrowedOn(), student.getDueOn()));
                eq(21L, java.time.temporal.ChronoUnit.DAYS.between(regular.getBorrowedOn(), regular.getDueOn()));
            }),

            new TestCase("overdue loans are detected", () -> {
                lib.lending().checkout(alice.getId(), CLEAN.isbn());
                eq(0, lib.lending().getOverdueLoans().size());
                clock.advanceDays(15);
                eq(1, lib.lending().getOverdueLoans().size());
            }),

            new TestCase("reservation: return puts copy on hold and notifies first in queue", () -> {
                Loan loan = lib.lending().checkout(alice.getId(), CLEAN.isbn());
                eq(1, lib.reservations().reserve(bob.getId(), CLEAN.isbn()));
                lib.lending().returnBook(loan.getCopyId());
                eq(1, notifications.size());
                check(notifications.get(0).startsWith(bob.getId()), "Bob should be notified");
                eq(1L, lib.inventory().countOnHold(CLEAN.isbn()));
                eq(0, lib.reservations().getQueue(CLEAN.isbn()).size());
            }),

            new TestCase("held copy can only be borrowed by the reserving patron", () -> {
                Loan loan = lib.lending().checkout(alice.getId(), CLEAN.isbn());
                lib.reservations().reserve(bob.getId(), CLEAN.isbn());
                lib.lending().returnBook(loan.getCopyId());
                expect(LendingException.class, () -> lib.lending().checkout(alice.getId(), CLEAN.isbn()));
                lib.lending().checkout(bob.getId(), CLEAN.isbn());
                eq(1L, lib.inventory().countBorrowed(CLEAN.isbn()));
            }),

            new TestCase("reservation queue is FIFO", () -> {
                Patron carol = lib.patrons().registerPatron(PatronType.FACULTY, "Carol", "c@example.com");
                Loan loan = lib.lending().checkout(carol.getId(), CLEAN.isbn());
                lib.reservations().reserve(alice.getId(), CLEAN.isbn());
                lib.reservations().reserve(bob.getId(), CLEAN.isbn());
                lib.lending().returnBook(loan.getCopyId());
                check(notifications.get(0).startsWith(alice.getId()), "first reserver is notified first");
                eq(List.of(bob.getId()), lib.reservations().getQueue(CLEAN.isbn()));
            }),

            new TestCase("cannot reserve an available book or reserve twice", () -> {
                expect(LendingException.class, () -> lib.reservations().reserve(bob.getId(), CLEAN.isbn()));
                lib.lending().checkout(alice.getId(), CLEAN.isbn());
                lib.reservations().reserve(bob.getId(), CLEAN.isbn());
                expect(LendingException.class, () -> lib.reservations().reserve(bob.getId(), CLEAN.isbn()));
            }),

            new TestCase("cancelled reservation gets no notification", () -> {
                Loan loan = lib.lending().checkout(alice.getId(), CLEAN.isbn());
                lib.reservations().reserve(bob.getId(), CLEAN.isbn());
                check(lib.reservations().cancel(bob.getId(), CLEAN.isbn()), "cancel should succeed");
                lib.lending().returnBook(loan.getCopyId());
                eq(0, notifications.size());
                eq(1L, lib.inventory().countAvailable(CLEAN.isbn()));
            }),

            new TestCase("transfer moves an available copy between branches", () -> {
                String copyId = lib.inventory().getCopies(CLEAN.isbn()).get(0).getCopyId();
                lib.transfers().transfer(copyId, "RIV");
                eq("RIV", lib.inventory().getCopy(copyId).getBranchId());
                expect(LendingException.class, () -> lib.transfers().transfer(copyId, "RIV"));
                expect(EntityNotFoundException.class, () -> lib.transfers().transfer(copyId, "NOPE"));
            }),

            new TestCase("borrowed copy cannot be transferred", () -> {
                Loan loan = lib.lending().checkout(alice.getId(), CLEAN.isbn());
                expect(LendingException.class, () -> lib.transfers().transfer(loan.getCopyId(), "RIV"));
            }),

            new TestCase("book can be returned at a different branch", () -> {
                Loan loan = lib.lending().checkout(alice.getId(), CLEAN.isbn());
                lib.lending().returnBook(loan.getCopyId(), "RIV");
                eq("RIV", lib.inventory().getCopy(loan.getCopyId()).getBranchId());
                eq(CopyStatus.AVAILABLE, lib.inventory().getCopy(loan.getCopyId()).getStatus());
            }),

            new TestCase("checkout prefers the requested branch", () -> {
                Loan loan = lib.lending().checkout(alice.getId(), EFFECTIVE.isbn(), "RIV");
                eq("RIV", lib.inventory().getCopy(loan.getCopyId()).getBranchId());
            }),

            new TestCase("collaborative recommendation suggests what similar patrons read", () -> {
                Patron carol = lib.patrons().registerPatron(PatronType.FACULTY, "Carol", "c@example.com");
                lib.catalog().addCopies(CLEAN.isbn(), "CEN", 2);
                lib.lending().checkout(alice.getId(), CLEAN.isbn());
                lib.lending().checkout(carol.getId(), CLEAN.isbn());
                lib.lending().checkout(carol.getId(), DUNE.isbn());
                List<Book> recs = lib.recommendations().recommendFor(alice.getId(), 2);
                eq(DUNE, recs.get(0));
                check(!recs.contains(CLEAN), "already-borrowed books are never recommended");
            }),

            new TestCase("genre recommendation works without similar patrons; cold start falls back to popularity", () -> {
                lib.lending().checkout(alice.getId(), CLEAN.isbn());
                eq(EFFECTIVE, lib.recommendations().recommendFor(alice.getId(), 1).get(0)); // same genre
                Patron newcomer = lib.patrons().registerPatron(PatronType.STUDENT, "Newbie", "n@example.com");
                eq(CLEAN, lib.recommendations().recommendFor(newcomer.getId(), 1).get(0));   // most borrowed
            })
        );
    }

    // ---- tiny assertion helpers ----
    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static void eq(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
    }

    static void expect(Class<? extends Throwable> type, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            if (type.isInstance(t)) return;
            throw new AssertionError("expected " + type.getSimpleName() + " but got " + t);
        }
        throw new AssertionError("expected " + type.getSimpleName() + " but nothing was thrown");
    }
}
