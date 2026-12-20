package com.library.recommendation;

import com.library.model.Book;
import com.library.model.Patron;
import com.library.repository.Repository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * "Patrons like you also borrowed": weights every other patron by the Jaccard similarity of
 * borrowed-ISBN sets and sums those weights onto the books they have that this patron lacks.
 * O(patrons x history) per request.
 */
public class CollaborativeFilteringStrategy implements RecommendationStrategy {
    private final Repository<Patron, String> patrons;
    private final Repository<Book, String> books;

    public CollaborativeFilteringStrategy(Repository<Patron, String> patrons, Repository<Book, String> books) {
        this.patrons = patrons;
        this.books = books;
    }

    @Override
    public List<Book> recommend(Patron patron, int limit) {
        Set<String> mine = patron.getBorrowedIsbns();
        if (mine.isEmpty()) {
            return List.of();
        }
        Map<Book, Double> scores = new HashMap<>();
        for (Patron other : patrons.findAll()) {
            if (other.getId().equals(patron.getId())) {
                continue;
            }
            Set<String> theirs = other.getBorrowedIsbns();
            long shared = mine.stream().filter(theirs::contains).count();
            if (shared == 0) {
                continue;
            }
            double similarity = (double) shared / (mine.size() + theirs.size() - shared);
            for (String isbn : theirs) {
                if (!mine.contains(isbn)) {
                    books.findById(isbn).ifPresent(b -> scores.merge(b, similarity, Double::sum));
                }
            }
        }
        return TopK.select(scores, limit);
    }
}
