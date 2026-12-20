package com.library.recommendation;

import com.library.model.Book;
import com.library.service.PatronService;
import java.util.List;

public class RecommendationService {
    private final PatronService patrons;
    private final RecommendationStrategy strategy;

    public RecommendationService(PatronService patrons, RecommendationStrategy strategy) {
        this.patrons = patrons;
        this.strategy = strategy;
    }

    public List<Book> recommendFor(String patronId, int limit) {
        return strategy.recommend(patrons.getPatron(patronId), limit);
    }
}
