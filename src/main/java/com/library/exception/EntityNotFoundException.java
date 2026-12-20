package com.library.exception;

/** Thrown when a book, patron, branch or copy cannot be found. */
public class EntityNotFoundException extends LibraryException {
    private static final long serialVersionUID = 1L;

    public EntityNotFoundException(String entity, String id) {
        super(entity + " not found: " + id);
    }
}
