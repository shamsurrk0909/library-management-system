package com.library.service;

import com.library.event.EventPublisher;
import com.library.event.LibraryEvent;
import com.library.exception.LendingException;
import com.library.model.BookCopy;
import java.util.logging.Logger;

/** Moves available copies between branches. */
public class TransferService {
    private static final Logger LOG = Logger.getLogger(TransferService.class.getName());

    private final InventoryService inventory;
    private final EventPublisher events;

    public TransferService(InventoryService inventory, EventPublisher events) {
        this.inventory = inventory;
        this.events = events;
    }

    public synchronized BookCopy transfer(String copyId, String toBranchId) {
        BookCopy copy = inventory.getCopy(copyId);
        String from = copy.getBranchId();
        if (from.equals(toBranchId)) {
            throw new LendingException("Copy " + copyId + " is already at branch " + toBranchId);
        }
        inventory.moveCopy(copyId, toBranchId); // validates branch + that copy is on the shelf
        LOG.info("Transferred " + copyId + " from " + from + " to " + toBranchId);
        events.publish(new LibraryEvent.BookTransferred(copyId, copy.getIsbn(), from, toBranchId));
        return copy;
    }
}
