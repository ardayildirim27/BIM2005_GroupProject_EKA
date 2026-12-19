package edu.bim2005.inventory.repository;

import edu.bim2005.inventory.model.Supplier;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * CSV-backed repository for {@link Supplier} entities with thread-safe ID generation.
 */
public class SupplierRepository extends CsvRepository<Supplier, Long> {

    private static final String HEADER = "id,name,contactEmail,phone,city";
    private final AtomicLong idSequence = new AtomicLong(1);

    public SupplierRepository(Path filePath) {
        super(filePath, HEADER);
    }

    public long nextId() {
        return idSequence.getAndIncrement();
    }

    public Optional<Supplier> findByNameIgnoreCase(String name) {
        return store.values().stream()
                .filter(s -> s.name().equalsIgnoreCase(name))
                .findFirst();
    }

    @Override
    public List<Supplier> findAll() {
        return store.values().stream()
                .sorted(Comparator.comparing(Supplier::id))
                .toList();
    }

    @Override
    protected Long extractId(Supplier entity) {
        return entity.id();
    }

    @Override
    protected String toCsvLine(Supplier entity) {
        return String.join(",",
                String.valueOf(entity.id()),
                CsvUtil.escape(entity.name()),
                CsvUtil.escape(entity.contactEmail()),
                CsvUtil.escape(entity.phone()),
                CsvUtil.escape(entity.city()));
    }

    @Override
    protected Supplier fromCsvLine(String line) {
        List<String> fields = CsvUtil.parseLine(line);
        if (fields.size() != 5) {
            throw new IllegalArgumentException("Invalid supplier CSV row: " + line);
        }
        return new Supplier(
                Long.parseLong(fields.get(0)),
                fields.get(1),
                fields.get(2),
                fields.get(3),
                fields.get(4)
        );
    }

    @Override
    protected void afterLoad() {
        long maxId = store.keySet().stream().mapToLong(Long::longValue).max().orElse(0L);
        idSequence.set(maxId + 1);
    }
}
