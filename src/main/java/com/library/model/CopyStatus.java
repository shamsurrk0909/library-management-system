package com.library.model;

public enum CopyStatus {
    AVAILABLE,
    BORROWED,
    /** Returned and set aside for the first patron in the reservation queue. */
    ON_HOLD
}
