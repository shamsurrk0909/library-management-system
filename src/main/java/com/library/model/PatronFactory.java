package com.library.model;

import java.time.LocalDate;

/** Factory Pattern: callers pick a {@link PatronType}; concrete subclasses stay an implementation detail. */
public final class PatronFactory {
    private PatronFactory() { }

    public static Patron create(PatronType type, String id, String name, String email, LocalDate joinedOn) {
        return switch (type) {
            case REGULAR -> new RegularPatron(id, name, email, joinedOn);
            case STUDENT -> new StudentPatron(id, name, email, joinedOn);
            case FACULTY -> new FacultyPatron(id, name, email, joinedOn);
        };
    }
}
