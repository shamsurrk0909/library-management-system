package com.library.service;

import com.library.exception.EntityNotFoundException;
import com.library.model.Loan;
import com.library.model.Patron;
import com.library.model.PatronFactory;
import com.library.model.PatronType;
import com.library.repository.Repository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

public class PatronService {
    private static final Logger LOG = Logger.getLogger(PatronService.class.getName());

    private final Repository<Patron, String> patrons;
    private final Clock clock;
    private final AtomicInteger sequence = new AtomicInteger();

    public PatronService(Repository<Patron, String> patrons, Clock clock) {
        this.patrons = patrons;
        this.clock = clock;
    }

    public Patron registerPatron(PatronType type, String name, String email) {
        String id = String.format("P-%04d", sequence.incrementAndGet());
        Patron patron = PatronFactory.create(type, id, name, email, LocalDate.now(clock));
        patrons.save(patron);
        LOG.info("Registered " + patron);
        return patron;
    }

    public Patron updatePatron(String patronId, String name, String email) {
        Patron patron = getPatron(patronId);
        patron.updateContactDetails(name, email);
        LOG.info("Updated details of " + patron);
        return patron;
    }

    public Patron getPatron(String patronId) {
        return patrons.findById(patronId).orElseThrow(() -> new EntityNotFoundException("Patron", patronId));
    }

    public List<Patron> getAllPatrons() {
        return patrons.findAll().stream().sorted(Comparator.comparing(Patron::getId)).toList();
    }

    public List<Loan> getBorrowingHistory(String patronId) {
        return getPatron(patronId).getBorrowingHistory();
    }
}
