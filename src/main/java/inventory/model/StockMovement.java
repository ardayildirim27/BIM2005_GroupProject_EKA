package inventory.model;

import java.time.LocalDateTime;

public record StockMovement(long id, long productId, MovementType type,
                            int quantity, LocalDateTime timestamp) {}
