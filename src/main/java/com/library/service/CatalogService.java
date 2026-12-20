package com.library.service;

import com.library.exception.DuplicateEntityException;
import com.library.exception.EntityNotFoundException;
import com.library.exception.LibraryException;
import com.library.model.Book;
import com.library.model.BookCopy;
import com.library.repository.Repository;
import com.library.search.SearchStrategy;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/** Book management: add / remove / update / search. */
public class CatalogService {
    private static final Logger LOG = Logger.getLogger(CatalogService.class.getName());

    private final Repository<Book, String> books;
    private final InventoryService inventory;

    public CatalogService(Repository<Book, String> books, InventoryService inventory) {
        this.books = books;
        this.inventory = inventory;
    }

    public void addBook(Book book) {
        if (books.existsById(book.isbn())) {
            throw new DuplicateEntityException("Book", book.isbn());
        }
        books.save(book);
        LOG.info("Book added: " + book.isbn() + " \"" + book.title() + "\"");
    }

    /** Replaces the details of an existing book. The ISBN is the identity and cannot be changed. */
    public void updateBook(Book updated) {
        requireBook(updated.isbn());
        books.save(updated);
        LOG.info("Book updated: " + updated.isbn());
    }

    public void removeBook(String isbn) {
        String id = Book.normalizeIsbn(isbn);
        requireBook(id);
        if (inventory.countBorrowed(id) + inventory.countOnHold(id) > 0) {
            throw new LibraryException("Cannot remove " + id + ": copies are borrowed or on hold");
        }
        inventory.removeCopies(id);
        books.deleteById(id);
        LOG.info("Book removed: " + id);
    }

    public List<BookCopy> addCopies(String isbn, String branchId, int count) {
        Book book = requireBook(isbn);
        return inventory.addCopies(book.isbn(), branchId, count);
    }

    public Book requireBook(String isbn) {
        String id = Book.normalizeIsbn(isbn);
        return books.findById(id).orElseThrow(() -> new EntityNotFoundException("Book", id));
    }

    public Optional<Book> findByIsbn(String isbn) {
        return books.findById(Book.normalizeIsbn(isbn));
    }

    public List<Book> search(SearchStrategy strategy, String query) {
        return books.findAll().stream()
                .filter(b -> strategy.matches(b, query))
                .sorted(Comparator.comparing(Book::title).thenComparing(Book::isbn))
                .toList();
    }

    public List<Book> getAllBooks() {
        return books.findAll().stream().sorted(Comparator.comparing(Book::title)).toList();
    }
}
