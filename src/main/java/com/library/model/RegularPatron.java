package com.library.model;

import java.time.LocalDate;

public class RegularPatron extends Patron {
    public RegularPatron(String id, String name, String email, LocalDate joinedOn) {
        super(id, name, email, joinedOn);
    }

    @Override public PatronType getType() { return PatronType.REGULAR; }
    @Override public int getMaxActiveLoans() { return 3; }
    @Override public int getLoanPeriodDays() { return 21; }
}
