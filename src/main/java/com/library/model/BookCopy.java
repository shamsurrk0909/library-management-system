package com.library.model;

import com.library.exception.LendingException;

/** A physical copy of a {@link Book} located at a branch. Owns its own state transitions. */
public class BookCopy {
    private final String copyId;
    private final String isbn;
    private String branchId;
    private CopyStatus status = CopyStatus.AVAILABLE;
    private String heldForPatronId;

    public BookCopy(String copyId, String isbn, String branchId) {
        this.copyId = copyId;
        this.isbn = isbn;
        this.branchId = branchId;
    }

    public String getCopyId() { return copyId; }
    public String getIsbn() { return isbn; }
    public String getBranchId() { return branchId; }
    public CopyStatus getStatus() { return status; }
    public String getHeldForPatronId() { return heldForPatronId; }

    public boolean isHeldFor(String patronId) {
        return status == CopyStatus.ON_HOLD && patronId.equals(heldForPatronId);
    }

    /** A copy can be borrowed if it is on the shelf, or held specifically for this patron. */
    public boolean isAvailableFor(String patronId) {
        return status == CopyStatus.AVAILABLE || isHeldFor(patronId);
    }

    public void markBorrowed() {
        if (status == CopyStatus.BORROWED) {
            throw new LendingException("Copy already borrowed: " + copyId);
        }
        status = CopyStatus.BORROWED;
        heldForPatronId = null;
    }

    public void markReturned() {
        if (status != CopyStatus.BORROWED) {
            throw new LendingException("Copy is not currently borrowed: " + copyId);
        }
        status = CopyStatus.AVAILABLE;
    }

    public void placeOnHold(String patronId) {
        if (status != CopyStatus.AVAILABLE) {
            throw new LendingException("Only available copies can be put on hold: " + copyId);
        }
        status = CopyStatus.ON_HOLD;
        heldForPatronId = patronId;
    }

    public void moveTo(String newBranchId) {
        if (status != CopyStatus.AVAILABLE) {
            throw new LendingException("Only available copies can be moved: " + copyId + " is " + status);
        }
        this.branchId = newBranchId;
    }

    @Override
    public String toString() {
        return copyId + "[" + isbn + " @" + branchId + " " + status + "]";
    }
}
