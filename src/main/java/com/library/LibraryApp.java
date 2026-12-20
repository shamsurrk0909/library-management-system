package com.library;

import com.library.config.LibrarySystem;
import com.library.config.LoggingConfig;
import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.model.BookCopy;
import com.library.model.Branch;
import com.library.model.CopyStatus;
import com.library.model.Loan;
import com.library.model.Patron;
import com.library.model.PatronType;
import com.library.notification.LoggingNotifier;
import com.library.search.AuthorSearchStrategy;
import com.library.search.IsbnSearchStrategy;
import com.library.search.TitleSearchStrategy;
import java.time.Clock;
import java.util.List;
import java.util.logging.Level;

/** Console walkthrough of every feature. Run it to see the system end to end. */
public class LibraryApp {

    public static void main(String[] args) {
        LoggingConfig.init(Level.INFO);
        LibrarySystem lib = LibrarySystem.create(Clock.systemDefaultZone(), new LoggingNotifier());

        section("1. Branches, books and copies");
        lib.branches().addBranch(new Branch("CEN", "Central Library", "1 Main St"));
        lib.branches().addBranch(new Branch("RIV", "Riverside Branch", "42 River Rd"));

        Book cleanCode = new Book("978-0-13-235088-4", "Clean Code", "Robert C. Martin", 2008, "Programming");
        Book effJava = new Book("978-0-13-468599-1", "Effective Java", "Joshua Bloch", 2018, "Programming");
        Book refactoring = new Book("978-0-13-475759-9", "Refactoring", "Martin Fowler", 2018, "Programming");
        Book dune = new Book("978-0-44-117271-9", "Dune", "Frank Herbert", 1965, "Science Fiction");
        Book foundation = new Book("978-0-55-338257-3", "Foundation", "Isaac Asimov", 1951, "Science Fiction");
        Book emma = new Book("978-0-14-143958-7", "Emma", "Jane Austen", 1815, "Classic");
        List.of(cleanCode, effJava, refactoring, dune, foundation, emma).forEach(lib.catalog()::addBook);

        lib.catalog().addCopies(cleanCode.isbn(), "CEN", 2);
        lib.catalog().addCopies(effJava.isbn(), "CEN", 1);
        lib.catalog().addCopies(refactoring.isbn(), "RIV", 1);
        lib.catalog().addCopies(dune.isbn(), "CEN", 1);
        lib.catalog().addCopies(foundation.isbn(), "RIV", 1);
        lib.catalog().addCopies(emma.isbn(), "RIV", 1);

        lib.catalog().updateBook(new Book(emma.isbn(), "Emma", "Jane Austen", 1815, "Romance"));

        section("2. Search");
        print("By title 'clean'", lib.catalog().search(new TitleSearchStrategy(), "clean"));
        print("By author 'martin'", lib.catalog().search(new AuthorSearchStrategy(), "martin"));
        print("By ISBN 9780441172719", lib.catalog().search(new IsbnSearchStrategy(), "978-0-44-117271-9"));

        section("3. Patrons");
        Patron alice = lib.patrons().registerPatron(PatronType.STUDENT, "Alice", "alice@example.com");
        Patron bob = lib.patrons().registerPatron(PatronType.FACULTY, "Bob", "bob@example.com");
        Patron carol = lib.patrons().registerPatron(PatronType.REGULAR, "Carol", "carol@example.com");
        lib.patrons().updatePatron(carol.getId(), "Carol Danvers", "carol.d@example.com");

        section("4. Lending and inventory");
        Loan aliceEffJava = lib.lending().checkout(alice.getId(), effJava.isbn(), "CEN");
        Loan aliceClean = lib.lending().checkout(alice.getId(), cleanCode.isbn());
        lib.lending().checkout(bob.getId(), cleanCode.isbn());
        lib.lending().checkout(bob.getId(), refactoring.isbn());
        tryIt("Carol borrows Clean Code (no copies left)",
                () -> lib.lending().checkout(carol.getId(), cleanCode.isbn()));
        tryIt("Bob borrows Effective Java (Alice has the only copy)",
                () -> lib.lending().checkout(bob.getId(), effJava.isbn()));
        System.out.println("Borrowed copies:  " + lib.inventory().getCopiesByStatus(CopyStatus.BORROWED));
        System.out.println("Available copies: " + lib.inventory().getCopiesByStatus(CopyStatus.AVAILABLE));

        section("5. Reservation and notification");
        int position = lib.reservations().reserve(carol.getId(), cleanCode.isbn());
        System.out.println("Carol is #" + position + " in the Clean Code queue");
        tryIt("Bob tries to reserve a book that is on the shelf",
                () -> lib.reservations().reserve(bob.getId(), dune.isbn()));
        lib.lending().returnBook(aliceClean.getCopyId());   // triggers the hold + notification
        tryIt("Bob tries to take the copy held for Carol",
                () -> lib.lending().checkout(bob.getId(), cleanCode.isbn()));
        lib.lending().checkout(carol.getId(), cleanCode.isbn());

        section("6. Multi-branch transfer");
        BookCopy foundationCopy = lib.inventory().getCopies(foundation.isbn()).get(0);
        System.out.println("Before: " + foundationCopy);
        lib.transfers().transfer(foundationCopy.getCopyId(), "CEN");
        System.out.println("After:  " + foundationCopy);
        System.out.println("Foundation availability by branch: "
                + lib.inventory().availabilityByBranch(foundation.isbn()));
        lib.lending().returnBook(aliceEffJava.getCopyId(), "RIV");  // return at a different branch
        System.out.println("Effective Java returned at RIV: "
                + lib.inventory().getCopies(effJava.isbn()));

        section("7. Borrowing history");
        lib.patrons().getBorrowingHistory(alice.getId()).forEach(l -> System.out.println("   " + l));
        System.out.println("Overdue loans today: " + lib.lending().getOverdueLoans().size());

        section("8. Recommendations for Alice");
        lib.recommendations().recommendFor(alice.getId(), 3)
                .forEach(b -> System.out.println("   " + b.title() + " [" + b.genre() + "]"));
        System.out.println("Recommendations for brand-new patron (popularity fallback):");
        Patron newcomer = lib.patrons().registerPatron(PatronType.STUDENT, "Dave", "dave@example.com");
        lib.recommendations().recommendFor(newcomer.getId(), 3)
                .forEach(b -> System.out.println("   " + b.title()));
    }

    private static void tryIt(String description, Runnable action) {
        try {
            action.run();
        } catch (LibraryException e) {
            System.out.println("Rejected - " + description + ": " + e.getMessage());
        }
    }

    private static void section(String title) {
        System.out.println("\n=== " + title + " ===");
    }

    private static void print(String label, List<Book> books) {
        System.out.println(label + ":");
        books.forEach(b -> System.out.println("   " + b.title() + " - " + b.author()));
    }
}
