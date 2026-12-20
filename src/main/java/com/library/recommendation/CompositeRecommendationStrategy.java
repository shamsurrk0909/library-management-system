package com.library.recommendation;

import com.library.model.Book;
import com.library.model.Patron;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Composite: tries strategies in priority order, de-duplicating, until {@code limit} books are found. */
public class CompositeRecommendationStrategy implements RecommendationStrategy {
    private final List<RecommendationStrategy> strategies;

    public CompositeRecommendationStrategy(List<RecommendationStrategy> strategies) {
        this.strategies = List.copyOf(strategies);
    }

    @Override
    public List<Book> recommend(Patron patron, int limit) {
        Set<Book> result = new LinkedHashSet<>();
        for (RecommendationStrategy strategy : strategies) {
            if (result.size() >= limit) {
                break;
            }
            result.addAll(strategy.recommend(patron, limit));
        }
        return result.stream().limit(limit).toList();
    }
}
