package com.library.event;

import java.time.LocalDate;

/** Domain events published by the services. Sealed so listeners can reason about the full set. */
public sealed interface LibraryEvent {
    record BookCheckedOut(String patronId, String isbn, String copyId, LocalDate dueOn) implements LibraryEvent { }
    record BookReturned(String patronId, String isbn, String copyId, String branchId) implements LibraryEvent { }
    record BookTransferred(String copyId, String isbn, String fromBranchId, String toBranchId) implements LibraryEvent { }
}
