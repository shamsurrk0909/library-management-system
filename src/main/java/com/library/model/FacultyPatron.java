package com.library.model;

import java.time.LocalDate;

public class FacultyPatron extends Patron {
    public FacultyPatron(String id, String name, String email, LocalDate joinedOn) {
        super(id, name, email, joinedOn);
    }

    @Override public PatronType getType() { return PatronType.FACULTY; }
    @Override public int getMaxActiveLoans() { return 10; }
    @Override public int getLoanPeriodDays() { return 30; }
}
