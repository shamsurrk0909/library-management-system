package com.library.model;

import java.time.Year;
import java.util.regex.Pattern;

/**
 * Immutable bibliographic record. The ISBN is the identity of a book; physical
 * items are modelled separately as {@link BookCopy}.
 */
public record Book(String isbn, String title, String author, int publicationYear, String genre) {

    private static final Pattern ISBN_PATTERN = Pattern.compile("\\d{9}[\\dX]|\\d{13}");
    public static final String DEFAULT_GENRE = "Uncategorized";

    public Book {
        isbn = normalizeIsbn(isbn);
        if (!ISBN_PATTERN.matcher(isbn).matches()) {
            throw new IllegalArgumentException("Invalid ISBN (expected 10 or 13 characters): " + isbn);
        }
        title = requireText(title, "title");
        author = requireText(author, "author");
        if (publicationYear < 0 || publicationYear > Year.now().getValue() + 1) {
            throw new IllegalArgumentException("Invalid publication year: " + publicationYear);
        }
        genre = (genre == null || genre.isBlank()) ? DEFAULT_GENRE : genre.trim();
    }

    public Book(String isbn, String title, String author, int publicationYear) {
        this(isbn, title, author, publicationYear, DEFAULT_GENRE);
    }

    /** Strips hyphens/spaces and upper-cases, so "978-0-13-468599-1" equals "9780134685991". */
    public static String normalizeIsbn(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("ISBN must not be null");
        }
        return raw.replace("-", "").replace(" ", "").toUpperCase();
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value.trim();
    }
}
