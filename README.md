# Library Management System

A console-free, in-memory Library Management System written in **Java 17** with **no third-party dependencies**.
It covers all core requirements (books, patrons, lending, inventory) **and all three optional extensions**
(multi-branch, reservations with notifications, recommendations).

## Quick start

Requires JDK 17+. Maven is optional.

```bash
./run.sh demo     # walks through every feature, with log output
./run.sh test     # runs the 25 test cases (dependency-free runner, exits non-zero on failure)
```

With Maven:

```bash
mvn -q compile test-compile
java -cp target/classes com.library.LibraryApp
java -cp target/classes:target/test-classes com.library.LibraryTests
```

## Feature map

| Requirement | Where |
|---|---|
| Book class (title, author, ISBN, year) | `model.Book` (immutable record; also `genre`) |
| Add / remove / update books | `service.CatalogService` |
| Search by title / author / ISBN | `search.*SearchStrategy` used via `CatalogService.search` |
| Patron class, add & update | `model.Patron` (+ 3 subclasses), `service.PatronService` |
| Borrowing history | `Patron.getBorrowingHistory()` - a list of `model.Loan` |
| Checkout / return | `service.LendingService` |
| Available vs borrowed tracking | `service.InventoryService` (per physical `BookCopy`) |
| Multi-branch + transfers | `model.Branch`, `service.BranchService`, `service.TransferService`, return-at-any-branch |
| Reservations + notifications | `service.ReservationService` (Observer) + `notification.Notifier` |
| Recommendations | `recommendation.*` (Strategy + Composite) |
| Logging | `java.util.logging`, configured in `config.LoggingConfig` |

## Architecture

```
com.library
├── model            Book, BookCopy, Patron (+Regular/Student/Faculty), PatronFactory, Loan, Branch
├── repository       Repository<T,K> interface + InMemoryRepository
├── search           SearchStrategy + Title/Author/Isbn implementations
├── event            LibraryEvent (sealed), LibraryEventListener, EventPublisher
├── notification     Notifier + LoggingNotifier
├── service          Catalog, Inventory, Branch, Patron, Lending, Reservation, Transfer
├── recommendation   RecommendationStrategy + GenreAffinity, CollaborativeFiltering, Popularity, Composite
├── exception        LibraryException, EntityNotFound, DuplicateEntity, Lending
└── config           LibrarySystem (composition root), LoggingConfig
```

Key modelling decision: **`Book` is the title (identified by ISBN); `BookCopy` is a physical item.**
A library owns several copies of one title across several branches, and each copy is independently
available, borrowed or on hold. That makes "available vs borrowed", branch transfers and reservations natural.

### Class diagram

```mermaid
classDiagram
    direction LR

    class Book {
        <<record>>
        +String isbn
        +String title
        +String author
        +int publicationYear
        +String genre
    }
    class BookCopy {
        -String copyId
        -String isbn
        -String branchId
        -CopyStatus status
        -String heldForPatronId
        +markBorrowed()
        +markReturned()
        +placeOnHold(patronId)
        +moveTo(branchId)
    }
    class CopyStatus {
        <<enumeration>>
        AVAILABLE
        BORROWED
        ON_HOLD
    }
    class Branch {
        <<record>>
        +String id
        +String name
        +String address
    }
    class Patron {
        <<abstract>>
        -String id
        -String name
        -String email
        +getMaxActiveLoans()* int
        +getLoanPeriodDays()* int
        +updateContactDetails()
        +getBorrowingHistory() List~Loan~
    }
    class RegularPatron
    class StudentPatron
    class FacultyPatron
    class PatronFactory {
        +create(type, ...)$ Patron
    }
    class Loan {
        -String copyId
        -String patronId
        -LocalDate dueOn
        -LocalDate returnedOn
        +isOverdue(today) bool
    }

    Patron <|-- RegularPatron
    Patron <|-- StudentPatron
    Patron <|-- FacultyPatron
    PatronFactory ..> Patron : creates
    Patron "1" o-- "*" Loan : history
    Loan "*" --> "1" BookCopy
    BookCopy "*" --> "1" Book : isbn
    BookCopy "*" --> "1" Branch : located at
    BookCopy --> CopyStatus

    class Repository~T,K~ {
        <<interface>>
    }
    class InMemoryRepository~T,K~
    Repository <|.. InMemoryRepository

    class CatalogService
    class InventoryService
    class BranchService
    class PatronService
    class LendingService
    class ReservationService
    class TransferService
    class RecommendationService

    CatalogService --> Repository : books
    CatalogService --> InventoryService
    InventoryService --> BranchService
    BranchService --> Repository
    PatronService --> Repository
    PatronService ..> PatronFactory
    LendingService --> PatronService
    LendingService --> CatalogService
    LendingService --> InventoryService
    LendingService --> EventPublisher
    TransferService --> InventoryService
    TransferService --> EventPublisher
    ReservationService --> PatronService
    ReservationService --> InventoryService
    ReservationService --> Notifier

    class SearchStrategy {
        <<interface>>
        +matches(Book, query) bool
    }
    class TitleSearchStrategy
    class AuthorSearchStrategy
    class IsbnSearchStrategy
    SearchStrategy <|.. TitleSearchStrategy
    SearchStrategy <|.. AuthorSearchStrategy
    SearchStrategy <|.. IsbnSearchStrategy
    CatalogService ..> SearchStrategy

    class EventPublisher {
        <<interface>>
        +subscribe(listener)
        +publish(event)
    }
    class LibraryEventListener {
        <<interface>>
        +onEvent(LibraryEvent)
    }
    class LibraryEvent {
        <<sealed interface>>
        BookCheckedOut
        BookReturned
        BookTransferred
    }
    class InMemoryEventPublisher
    class Notifier {
        <<interface>>
    }
    class LoggingNotifier
    EventPublisher <|.. InMemoryEventPublisher
    LibraryEventListener <|.. ReservationService
    EventPublisher o-- LibraryEventListener
    EventPublisher ..> LibraryEvent
    Notifier <|.. LoggingNotifier

    class RecommendationStrategy {
        <<interface>>
        +recommend(Patron, limit) List~Book~
    }
    class GenreAffinityStrategy
    class CollaborativeFilteringStrategy
    class PopularityStrategy
    class CompositeRecommendationStrategy
    RecommendationStrategy <|.. GenreAffinityStrategy
    RecommendationStrategy <|.. CollaborativeFilteringStrategy
    RecommendationStrategy <|.. PopularityStrategy
    RecommendationStrategy <|.. CompositeRecommendationStrategy
    CompositeRecommendationStrategy o-- RecommendationStrategy
    RecommendationService --> RecommendationStrategy
    RecommendationService --> PatronService
```

## Design patterns used

| Pattern | Where | Why |
|---|---|---|
| **Strategy** | `SearchStrategy`, `RecommendationStrategy` | Add a new search criterion or recommendation algorithm without modifying existing services (Open/Closed). |
| **Observer** | `EventPublisher` / `LibraryEventListener`; `ReservationService` subscribes to `BookReturned` | `LendingService` doesn't know reservations or notifications exist. A faulty listener is caught and logged so it cannot break a return. |
| **Factory** | `PatronFactory` | Callers pass a `PatronType`; concrete subclasses stay hidden. |
| **Composite** | `CompositeRecommendationStrategy` | Chains collaborative -> genre -> popularity, de-duplicating, until enough results are found (also handles cold start). |
| **Repository** | `Repository` / `InMemoryRepository` | Persistence is swappable; services never see a `Map`. |

## OOP and SOLID

* **Encapsulation** - `BookCopy` owns its state transitions and rejects illegal ones (e.g. borrowing a borrowed copy); `Book` and `Branch` are immutable and validate on construction.
* **Inheritance and polymorphism** - `Patron` is abstract; `RegularPatron` (3 loans / 21 days), `StudentPatron` (5 / 14) and `FacultyPatron` (10 / 30) override the policy methods. `LendingService` never branches on patron type.
* **Abstraction** - services depend on `Repository`, `EventPublisher`, `Notifier`, `SearchStrategy`, `RecommendationStrategy`.
* **S - Single responsibility** - catalog, inventory, branches, patrons, lending, reservations and transfers are separate services; `LendingService` only handles checkout/return.
* **O - Open/closed** - new search criteria, recommenders, patron types and event listeners are additions, not edits.
* **L - Liskov** - every `Patron` subtype is usable wherever `Patron` is expected; all strategies honour their interface contract (never recommend already-borrowed books, respect `limit`).
* **I - Interface segregation** - small focused interfaces (`Notifier` has one method, `LibraryEventListener` is functional).
* **D - Dependency inversion** - services receive abstractions via constructors; `config.LibrarySystem` is the only place that knows concrete classes. `Clock` is injected so time-based logic (due dates, overdue) is testable.

## Business rules

* Checkout needs: patron exists, book exists, patron under their loan limit, and a copy available to *that* patron.
* A returned copy goes **on hold** for the first patron in the reservation queue, who is notified. Nobody else can borrow that copy.
* You can only reserve a title that has **no** copy available to you (otherwise just check it out).
* Only **available** (on the shelf) copies can be transferred between branches. A copy can be returned at any branch.
* A book cannot be removed while any copy is borrowed or on hold. Removing a book removes its copies.
* ISBN is a book's identity (hyphens/spaces ignored); `updateBook` replaces all other details.

## Recommendation algorithms

* **Collaborative filtering** - weight every other patron by the Jaccard similarity of borrowed-ISBN sets; sum weights onto books they have that the patron hasn't. O(patrons x history).
* **Genre affinity** - score = (times patron borrowed the genre) + 2 x (times borrowed the author), over unborrowed books.
* **Popularity** - most-borrowed titles overall (cold-start fallback).
* Top-k selection uses a bounded **min-heap** (`PriorityQueue`), O(n log k), rather than sorting everything.
* Collections used: `Map`/`ConcurrentHashMap` (stores, frequency tables), `Set`/`LinkedHashSet` (distinct ISBNs, de-duplication), `Deque` (FIFO reservation queue), `List`, `PriorityQueue`.

## Logging

`java.util.logging` (JDK built-in, so the project builds offline with zero dependencies). INFO for business events
(added/borrowed/returned/transferred/reserved/notified), SEVERE with stack trace when an event listener fails.
`LoggingConfig.init(Level)` sets a one-line format.

## Concurrency

Repositories use `ConcurrentHashMap`; checkout/return/transfer/reservation operations are `synchronized` so two
patrons cannot take the same last copy. This is coarse-grained locking, adequate for an in-memory system.

## Assumptions and limitations

* In-memory only, as the brief allows. `Repository` is the seam for adding persistence.
* No fines, renewals, hold expiry, or authentication.
* A held copy stays at the branch where it was returned; the notification names that branch.
* Tests use a small built-in runner so they run with plain `javac` and no downloads. They are easy to port to JUnit 5 if preferred, since each case is a lambda with simple assertions.

## Submitting

```bash
git init && git add . && git commit -m "Initial Library Management System"
git branch -M main
git remote add origin https://github.com/<you>/library-management-system.git
git push -u origin main
```
Make the repository **public**, then open the PR as your assignment requires (for example from a `feature/library-system` branch).
