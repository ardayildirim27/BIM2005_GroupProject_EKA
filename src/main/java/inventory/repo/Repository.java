package inventory.repo;

import java.util.List;
import java.util.Optional;

public interface Repository<T, ID> {
    /** Adds the item, or replaces the one with the same id. */
    T save(T item);

    Optional<T> findById(ID id);

    List<T> findAll();

    /** Returns false if there was nothing to delete. */
    boolean deleteById(ID id);
}
