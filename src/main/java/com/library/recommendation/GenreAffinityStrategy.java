package com.library.recommendation;

import com.library.model.Book;
import com.library.model.Patron;
import com.library.repository.Repository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Content-based: scores unread books by how often the patron borrowed that genre (1x) and author (2x). */
public class GenreAffinityStrategy implements RecommendationStrategy {
    private final Repository<Book, String> books;

    public GenreAffinityStrategy(Repository<Book, String> books) {
        this.books = books;
    }

    @Override
    public List<Book> recommend(Patron patron, int limit) {
        Set<String> borrowed = patron.getBorrowedIsbns();
        Map<String, Integer> genreFreq = new HashMap<>();
        Map<String, Integer> authorFreq = new HashMap<>();
        for (String isbn : borrowed) {
            books.findById(isbn).ifPresent(b -> {
                genreFreq.merge(b.genre(), 1, Integer::sum);
                authorFreq.merge(b.author(), 1, Integer::sum);
            });
        }
        Map<Book, Double> scores = new HashMap<>();
        for (Book candidate : books.findAll()) {
            if (borrowed.contains(candidate.isbn())) {
                continue;
            }
            double score = genreFreq.getOrDefault(candidate.genre(), 0)
                    + 2.0 * authorFreq.getOrDefault(candidate.author(), 0);
            if (score > 0) {
                scores.put(candidate, score);
            }
        }
        return TopK.select(scores, limit);
    }
}
