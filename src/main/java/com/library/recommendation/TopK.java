package com.library.recommendation;

import com.library.model.Book;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** Selects the k best-scored books in O(n log k) using a bounded min-heap. */
final class TopK {
    private TopK() { }

    static List<Book> select(Map<Book, Double> scores, int limit) {
        if (limit <= 0) {
            return List.of();
        }
        // heap head = the "worst" entry: lowest score, and for ties the alphabetically last title
        Comparator<Map.Entry<Book, Double>> worstFirst = Map.Entry.<Book, Double>comparingByValue()
                .thenComparing(e -> e.getKey().title(), Comparator.reverseOrder());
        PriorityQueue<Map.Entry<Book, Double>> heap = new PriorityQueue<>(worstFirst);
        for (Map.Entry<Book, Double> entry : scores.entrySet()) {
            heap.offer(entry);
            if (heap.size() > limit) {
                heap.poll();
            }
        }
        List<Book> result = new ArrayList<>(heap.size());
        while (!heap.isEmpty()) {
            result.add(heap.poll().getKey());
        }
        Collections.reverse(result); // best first
        return result;
    }
}
