package com.library.exception;

/** Thrown when a lending/reservation/transfer business rule is violated. */
public class LendingException extends LibraryException {
    private static final long serialVersionUID = 1L;

    public LendingException(String message) {
        super(message);
    }
}
