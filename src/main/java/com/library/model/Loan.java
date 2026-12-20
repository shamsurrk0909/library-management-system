package com.library.model;

import java.time.LocalDate;

/** One borrowing of one copy by one patron. A patron's history is a list of these. */
public class Loan {
    private final String copyId;
    private final String isbn;
    private final String patronId;
    private final LocalDate borrowedOn;
    private final LocalDate dueOn;
    private LocalDate returnedOn;

    public Loan(String copyId, String isbn, String patronId, LocalDate borrowedOn, LocalDate dueOn) {
        this.copyId = copyId;
        this.isbn = isbn;
        this.patronId = patronId;
        this.borrowedOn = borrowedOn;
        this.dueOn = dueOn;
    }

    public String getCopyId() { return copyId; }
    public String getIsbn() { return isbn; }
    public String getPatronId() { return patronId; }
    public LocalDate getBorrowedOn() { return borrowedOn; }
    public LocalDate getDueOn() { return dueOn; }
    public LocalDate getReturnedOn() { return returnedOn; }

    public boolean isActive() { return returnedOn == null; }

    public boolean isOverdue(LocalDate today) { return isActive() && today.isAfter(dueOn); }

    public void markReturned(LocalDate date) { this.returnedOn = date; }

    @Override
    public String toString() {
        return "Loan[" + copyId + " isbn=" + isbn + " patron=" + patronId + " due=" + dueOn
                + (isActive() ? "" : " returned=" + returnedOn) + "]";
    }
}
