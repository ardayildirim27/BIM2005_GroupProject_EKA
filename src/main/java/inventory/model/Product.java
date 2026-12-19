package edu.bim2005.inventory.model;

import edu.bim2005.inventory.annotation.NotBlank;
import edu.bim2005.inventory.annotation.Range;

/**
 * Represents a clothing item in the store inventory.
 * Connected to {@link Supplier} via {@code supplierId}.
 */
public record Product(
        long id,
        @NotBlank(message = "SKU is required")
        String sku,
        @NotBlank(message = "Product name is required")
        String name,
        @NotBlank(message = "Category is required")
        String category,
        @NotBlank(message = "Size is required")
        String size,
        @NotBlank(message = "Color is required")
        String color,
        @Range(min = 0.01, max = 1_000_000.0, message = "Unit price must be positive")
        double unitPrice,
        @Range(min = 0, max = 1_000_000, message = "Stock quantity cannot be negative")
        int stockQuantity,
        @Range(min = 0, max = 100_000, message = "Reorder level cannot be negative")
        int reorderLevel,
        @Range(min = 1, max = Long.MAX_VALUE, message = "Valid supplier ID is required")
        long supplierId
) {
    public Product withId(long newId) {
        return new Product(newId, sku, name, category, size, color, unitPrice, stockQuantity, reorderLevel, supplierId);
    }

    public Product withStockQuantity(int newQuantity) {
        return new Product(id, sku, name, category, size, color, unitPrice, newQuantity, reorderLevel, supplierId);
    }

    public boolean isLowStock() {
        return stockQuantity <= reorderLevel;
    }

    public double inventoryValue() {
        return unitPrice * stockQuantity;
    }
}
