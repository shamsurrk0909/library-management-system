package com.library.model;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A library member. Borrowing privileges differ per membership type, so subclasses
 * override the abstract policy methods (polymorphism) rather than the lending code branching on type.
 */
public abstract class Patron {
    private final String id;
    private final LocalDate joinedOn;
    private String name;
    private String email;
    private final List<Loan> history = new CopyOnWriteArrayList<>();

    protected Patron(String id, String name, String email, LocalDate joinedOn) {
        this.id = id;
        this.joinedOn = joinedOn;
        updateContactDetails(name, email);
    }

    public abstract PatronType getType();
    public abstract int getMaxActiveLoans();
    public abstract int getLoanPeriodDays();

    public final void updateContactDetails(String name, String email) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Patron name must not be blank");
        }
        if (email == null || !email.contains("@")) {
            throw new IllegalArgumentException("Patron email is invalid: " + email);
        }
        this.name = name.trim();
        this.email = email.trim();
    }

    public void recordLoan(Loan loan) { history.add(loan); }

    public boolean canBorrowMore() { return getActiveLoans().size() < getMaxActiveLoans(); }

    public List<Loan> getActiveLoans() { return history.stream().filter(Loan::isActive).toList(); }

    /** Full borrowing history (active and returned), oldest first. */
    public List<Loan> getBorrowingHistory() { return Collections.unmodifiableList(history); }

    /** Distinct ISBNs this patron has ever borrowed; used by the recommenders. */
    public Set<String> getBorrowedIsbns() {
        Set<String> isbns = new LinkedHashSet<>();
        history.forEach(l -> isbns.add(l.getIsbn()));
        return isbns;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public LocalDate getJoinedOn() { return joinedOn; }

    @Override
    public String toString() { return getType() + " patron " + id + " (" + name + ")"; }
}
