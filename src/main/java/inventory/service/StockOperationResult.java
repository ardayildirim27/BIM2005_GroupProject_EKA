package edu.bim2005.inventory.service;

import edu.bim2005.inventory.model.Product;
import edu.bim2005.inventory.model.StockMovement;

import java.util.Optional;

/**
 * Outcome of a stock IN or stock OUT operation, carrying an optional low-stock warning.
 */
public record StockOperationResult(
        Product product,
        StockMovement movement,
        Optional<String> warning
) {
}
