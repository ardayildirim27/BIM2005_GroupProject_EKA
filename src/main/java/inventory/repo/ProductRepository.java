package edu.bim2005.inventory.repository;

import edu.bim2005.inventory.model.Product;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * CSV-backed repository for {@link Product} entities with thread-safe ID generation.
 */
public class ProductRepository extends CsvRepository<Product, Long> {

    private static final String HEADER = "id,sku,name,category,size,color,unitPrice,stockQuantity,reorderLevel,supplierId";
    private final AtomicLong idSequence = new AtomicLong(1);

    public ProductRepository(Path filePath) {
        super(filePath, HEADER);
    }

    public long nextId() {
        return idSequence.getAndIncrement();
    }

    public Optional<Product> findBySkuIgnoreCase(String sku) {
        return store.values().stream()
                .filter(p -> p.sku().equalsIgnoreCase(sku))
                .findFirst();
    }

    public List<Product> findBySupplierId(long supplierId) {
        return store.values().stream()
                .filter(p -> p.supplierId() == supplierId)
                .sorted(Comparator.comparing(Product::id))
                .toList();
    }

    public Set<String> findAllCategories() {
        return store.values().stream()
                .map(Product::category)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Override
    public List<Product> findAll() {
        return store.values().stream()
                .sorted(Comparator.comparing(Product::id))
                .toList();
    }

    @Override
    protected Long extractId(Product entity) {
        return entity.id();
    }

    @Override
    protected String toCsvLine(Product entity) {
        return String.join(",",
                String.valueOf(entity.id()),
                CsvUtil.escape(entity.sku()),
                CsvUtil.escape(entity.name()),
                CsvUtil.escape(entity.category()),
                CsvUtil.escape(entity.size()),
                CsvUtil.escape(entity.color()),
                String.valueOf(entity.unitPrice()),
                String.valueOf(entity.stockQuantity()),
                String.valueOf(entity.reorderLevel()),
                String.valueOf(entity.supplierId()));
    }

    @Override
    protected Product fromCsvLine(String line) {
        List<String> fields = CsvUtil.parseLine(line);
        if (fields.size() != 10) {
            throw new IllegalArgumentException("Invalid product CSV row: " + line);
        }
        return new Product(
                Long.parseLong(fields.get(0)),
                fields.get(1),
                fields.get(2),
                fields.get(3),
                fields.get(4),
                fields.get(5),
                Double.parseDouble(fields.get(6)),
                Integer.parseInt(fields.get(7)),
                Integer.parseInt(fields.get(8)),
                Long.parseLong(fields.get(9))
        );
    }

    @Override
    protected void afterLoad() {
        long maxId = store.keySet().stream().mapToLong(Long::longValue).max().orElse(0L);
        idSequence.set(maxId + 1);
    }
}
