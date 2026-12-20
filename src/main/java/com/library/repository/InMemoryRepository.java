package com.library.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public class InMemoryRepository<T, K> implements Repository<T, K> {
    private final Map<K, T> store = new ConcurrentHashMap<>();
    private final Function<T, K> idExtractor;

    public InMemoryRepository(Function<T, K> idExtractor) {
        this.idExtractor = idExtractor;
    }

    @Override public void save(T entity) { store.put(idExtractor.apply(entity), entity); }
    @Override public Optional<T> findById(K id) { return Optional.ofNullable(store.get(id)); }
    @Override public Collection<T> findAll() { return List.copyOf(store.values()); }
    @Override public boolean existsById(K id) { return store.containsKey(id); }
    @Override public boolean deleteById(K id) { return store.remove(id) != null; }
}
