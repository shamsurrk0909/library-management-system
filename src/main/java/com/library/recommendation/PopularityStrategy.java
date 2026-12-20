package com.library.recommendation;

import com.library.model.Book;
import com.library.model.Loan;
import com.library.model.Patron;
import com.library.repository.Repository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Cold-start fallback: the most borrowed titles overall that the patron has not read. */
public class PopularityStrategy implements RecommendationStrategy {
    private final Repository<Patron, String> patrons;
    private final Repository<Book, String> books;

    public PopularityStrategy(Repository<Patron, String> patrons, Repository<Book, String> books) {
        this.patrons = patrons;
        this.books = books;
    }

    @Override
    public List<Book> recommend(Patron patron, int limit) {
        Set<String> mine = patron.getBorrowedIsbns();
        Map<String, Integer> counts = new HashMap<>();
        for (Patron p : patrons.findAll()) {
            for (Loan loan : p.getBorrowingHistory()) {
                counts.merge(loan.getIsbn(), 1, Integer::sum);
            }
        }
        Map<Book, Double> scores = new HashMap<>();
        counts.forEach((isbn, count) -> {
            if (!mine.contains(isbn)) {
                books.findById(isbn).ifPresent(b -> scores.put(b, (double) count));
            }
        });
        return TopK.select(scores, limit);
    }
}
