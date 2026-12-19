package edu.bim2005.inventory.repository;

import edu.bim2005.inventory.model.MovementType;
import edu.bim2005.inventory.model.StockMovement;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/**
 * CSV-backed repository for {@link StockMovement} entities with thread-safe ID generation.
 */
public class StockMovementRepository extends CsvRepository<StockMovement, Long> {

    private static final String HEADER = "id,productId,type,quantity,reason,note,timestamp,unitPriceAtMovement";
    private final AtomicLong idSequence = new AtomicLong(1);

    public StockMovementRepository(Path filePath) {
        super(filePath, HEADER);
    }

    public long nextId() {
        return idSequence.getAndIncrement();
    }

    public List<StockMovement> findByProductId(long productId) {
        return store.values().stream()
                .filter(m -> m.productId() == productId)
                .sorted(Comparator.comparing(StockMovement::timestamp).reversed())
                .toList();
    }

    @Override
    public List<StockMovement> findAll() {
        return store.values().stream()
                .sorted(Comparator.comparing(StockMovement::id))
                .toList();
    }

    @Override
    protected Long extractId(StockMovement entity) {
        return entity.id();
    }

    @Override
    protected String toCsvLine(StockMovement entity) {
        return String.join(",",
                String.valueOf(entity.id()),
                String.valueOf(entity.productId()),
                entity.type().name(),
                String.valueOf(entity.quantity()),
                CsvUtil.escape(entity.reason()),
                CsvUtil.escape(entity.note() == null ? "" : entity.note()),
                entity.timestamp().toString(),
                String.valueOf(entity.unitPriceAtMovement()));
    }

    @Override
    protected StockMovement fromCsvLine(String line) {
        List<String> fields = CsvUtil.parseLine(line);
        if (fields.size() != 8) {
            throw new IllegalArgumentException("Invalid stock movement CSV row: " + line);
        }
        return new StockMovement(
                Long.parseLong(fields.get(0)),
                Long.parseLong(fields.get(1)),
                MovementType.valueOf(fields.get(2)),
                Integer.parseInt(fields.get(3)),
                fields.get(4),
                fields.get(5),
                LocalDateTime.parse(fields.get(6)),
                Double.parseDouble(fields.get(7))
        );
    }

    @Override
    protected void afterLoad() {
        long maxId = store.keySet().stream().mapToLong(Long::longValue).max().orElse(0L);
        idSequence.set(maxId + 1);
    }
}
