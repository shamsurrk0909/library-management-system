package com.library.search;

import com.library.model.Book;

/** Strategy Pattern: new search criteria are added by implementing this, without touching CatalogService. */
public interface SearchStrategy {
    boolean matches(Book book, String query);
}
