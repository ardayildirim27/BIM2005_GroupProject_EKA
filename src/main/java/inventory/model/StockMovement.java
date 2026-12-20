package edu.bim2005.inventory.model;

import edu.bim2005.inventory.annotation.NotBlank;
import edu.bim2005.inventory.annotation.Range;

import java.time.LocalDateTime;

/**
 * Represents a single stock IN (delivery/return) or stock OUT (sale/damage) transaction.
 * Connected to {@link Product} via {@code productId}.
 */
public record StockMovement(
        long id,
        @Range(min = 1, max = Long.MAX_VALUE, message = "Valid product ID is required")
        long productId,
        MovementType type,
        @Range(min = 1, max = 1_000_000, message = "Movement quantity must be at least 1")
        int quantity,
        @NotBlank(message = "Reason is required")
        String reason,
        String note,
        LocalDateTime timestamp,
        @Range(min = 0.0, max = 1_000_000.0, message = "Unit price cannot be negative")
        double unitPriceAtMovement
) {
    public StockMovement withId(long newId) {
        return new StockMovement(newId, productId, type, quantity, reason, note, timestamp, unitPriceAtMovement);
    }
}
