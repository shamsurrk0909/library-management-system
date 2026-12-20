package com.library.config;

import com.library.event.EventPublisher;
import com.library.event.InMemoryEventPublisher;
import com.library.model.Book;
import com.library.model.Branch;
import com.library.model.Patron;
import com.library.notification.Notifier;
import com.library.recommendation.CollaborativeFilteringStrategy;
import com.library.recommendation.CompositeRecommendationStrategy;
import com.library.recommendation.GenreAffinityStrategy;
import com.library.recommendation.PopularityStrategy;
import com.library.recommendation.RecommendationService;
import com.library.repository.InMemoryRepository;
import com.library.repository.Repository;
import com.library.service.BranchService;
import com.library.service.CatalogService;
import com.library.service.InventoryService;
import com.library.service.LendingService;
import com.library.service.PatronService;
import com.library.service.ReservationService;
import com.library.service.TransferService;
import java.time.Clock;
import java.util.List;

/** Composition root: wires every dependency in one place (manual dependency injection). */
public record LibrarySystem(
        BranchService branches,
        InventoryService inventory,
        CatalogService catalog,
        PatronService patrons,
        LendingService lending,
        ReservationService reservations,
        TransferService transfers,
        RecommendationService recommendations) {

    public static LibrarySystem create(Clock clock, Notifier notifier) {
        Repository<Book, String> bookRepo = new InMemoryRepository<>(Book::isbn);
        Repository<Patron, String> patronRepo = new InMemoryRepository<>(Patron::getId);
        Repository<Branch, String> branchRepo = new InMemoryRepository<>(Branch::id);

        EventPublisher events = new InMemoryEventPublisher();
        BranchService branches = new BranchService(branchRepo);
        InventoryService inventory = new InventoryService(branches);
        CatalogService catalog = new CatalogService(bookRepo, inventory);
        PatronService patrons = new PatronService(patronRepo, clock);
        LendingService lending = new LendingService(patrons, catalog, inventory, events, clock);
        ReservationService reservations = new ReservationService(patrons, catalog, inventory, notifier);
        TransferService transfers = new TransferService(inventory, events);
        events.subscribe(reservations); // Observer registration

        RecommendationService recommendations = new RecommendationService(patrons,
                new CompositeRecommendationStrategy(List.of(
                        new CollaborativeFilteringStrategy(patronRepo, bookRepo),
                        new GenreAffinityStrategy(bookRepo),
                        new PopularityStrategy(patronRepo, bookRepo))));

        return new LibrarySystem(branches, inventory, catalog, patrons, lending,
                reservations, transfers, recommendations);
    }
}
