package com.library.search;

import com.library.model.Book;

/** Exact match on the normalised ISBN (hyphens and spaces ignored). */
public class IsbnSearchStrategy implements SearchStrategy {
    @Override
    public boolean matches(Book book, String query) {
        return book.isbn().equals(Book.normalizeIsbn(query));
    }
}
