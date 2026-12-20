package com.library.repository;

import java.util.Collection;
import java.util.Optional;

/** Storage abstraction. Services depend on this, so a database-backed version can replace the in-memory one. */
public interface Repository<T, K> {
    void save(T entity);
    Optional<T> findById(K id);
    Collection<T> findAll();
    boolean existsById(K id);
    boolean deleteById(K id);
}
