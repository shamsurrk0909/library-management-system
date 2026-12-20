package com.library.service;

import com.library.exception.EntityNotFoundException;
import com.library.model.BookCopy;
import com.library.model.CopyStatus;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Tracks every physical copy: where it is and whether it is available, borrowed or on hold. */
public class InventoryService {
    private static final Logger LOG = Logger.getLogger(InventoryService.class.getName());

    private final BranchService branches;
    private final Map<String, BookCopy> copies = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public InventoryService(BranchService branches) {
        this.branches = branches;
    }

    public List<BookCopy> addCopies(String isbn, String branchId, int count) {
        if (count <= 0) {
            throw new IllegalArgumentException("count must be positive");
        }
        branches.requireBranch(branchId);
        List<BookCopy> created = IntStream.range(0, count)
                .mapToObj(i -> new BookCopy(String.format("COPY-%04d", sequence.incrementAndGet()), isbn, branchId))
                .toList();
        created.forEach(c -> copies.put(c.getCopyId(), c));
        LOG.info("Added " + count + " copies of " + isbn + " to branch " + branchId);
        return created;
    }

    public BookCopy getCopy(String copyId) {
        BookCopy copy = copies.get(copyId);
        if (copy == null) {
            throw new EntityNotFoundException("Copy", copyId);
        }
        return copy;
    }

    public List<BookCopy> getCopies(String isbn) {
        return copies.values().stream()
                .filter(c -> c.getIsbn().equals(isbn))
                .sorted(Comparator.comparing(BookCopy::getCopyId))
                .toList();
    }

    /**
     * Picks a copy this patron may borrow: one held for them first, then one at the preferred
     * branch, then any other branch.
     */
    public Optional<BookCopy> findAvailableCopy(String isbn, String patronId, String preferredBranchId) {
        return copies.values().stream()
                .filter(c -> c.getIsbn().equals(isbn) && c.isAvailableFor(patronId))
                .min(Comparator
                        .comparingInt((BookCopy c) -> c.isHeldFor(patronId) ? 0 : 1)
                        .thenComparingInt(c -> c.getBranchId().equals(preferredBranchId) ? 0 : 1)
                        .thenComparing(BookCopy::getCopyId));
    }

    /** Marks a borrowed copy as returned, optionally dropping it at a different branch. */
    public BookCopy checkIn(String copyId, String returnBranchId) {
        BookCopy copy = getCopy(copyId);
        if (returnBranchId != null) {
            branches.requireBranch(returnBranchId);
        }
        copy.markReturned();
        if (returnBranchId != null && !returnBranchId.equals(copy.getBranchId())) {
            copy.moveTo(returnBranchId);
        }
        return copy;
    }

    public void moveCopy(String copyId, String toBranchId) {
        branches.requireBranch(toBranchId);
        getCopy(copyId).moveTo(toBranchId);
    }

    public void removeCopies(String isbn) {
        copies.values().removeIf(c -> c.getIsbn().equals(isbn));
    }

    public long count(String isbn, CopyStatus status) {
        return copies.values().stream().filter(c -> c.getIsbn().equals(isbn) && c.getStatus() == status).count();
    }

    public long countAvailable(String isbn) { return count(isbn, CopyStatus.AVAILABLE); }
    public long countBorrowed(String isbn) { return count(isbn, CopyStatus.BORROWED); }
    public long countOnHold(String isbn) { return count(isbn, CopyStatus.ON_HOLD); }

    public List<BookCopy> getCopiesByStatus(CopyStatus status) {
        return copies.values().stream()
                .filter(c -> c.getStatus() == status)
                .sorted(Comparator.comparing(BookCopy::getCopyId))
                .toList();
    }

    /** Number of shelf-available copies of a title per branch. */
    public Map<String, Long> availabilityByBranch(String isbn) {
        return copies.values().stream()
                .filter(c -> c.getIsbn().equals(isbn) && c.getStatus() == CopyStatus.AVAILABLE)
                .collect(Collectors.groupingBy(BookCopy::getBranchId, TreeMap::new, Collectors.counting()));
    }
}
