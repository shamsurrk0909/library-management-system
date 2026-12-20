package com.library.model;

import java.time.LocalDate;

public class StudentPatron extends Patron {
    public StudentPatron(String id, String name, String email, LocalDate joinedOn) {
        super(id, name, email, joinedOn);
    }

    @Override public PatronType getType() { return PatronType.STUDENT; }
    @Override public int getMaxActiveLoans() { return 5; }
    @Override public int getLoanPeriodDays() { return 14; }
}
