package edu.bim2005.inventory.service;

import edu.bim2005.inventory.model.MovementType;
import edu.bim2005.inventory.model.Product;
import edu.bim2005.inventory.model.StockMovement;
import edu.bim2005.inventory.model.Supplier;
import edu.bim2005.inventory.repository.CsvUtil;
import edu.bim2005.inventory.repository.ProductRepository;
import edu.bim2005.inventory.repository.StockMovementRepository;
import edu.bim2005.inventory.repository.SupplierRepository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Generates analytical reports using the Java Streams API and supports CSV export.
 */
public class ReportService {

    public record CategoryValuationRow(String category, long skuCount, int totalUnits, double totalValue) {
    }

    public record TopMovedRow(long productId, String sku, String name, int totalIn, int totalOut, int totalMoved) {
    }

    public record SupplierSummaryRow(long supplierId, String supplierName, String city, long productCount,
                                     int totalUnits, double totalValue) {
    }

    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final StockMovementRepository movementRepository;

    public ReportService(ProductRepository productRepository,
                         SupplierRepository supplierRepository,
                         StockMovementRepository movementRepository) {
        this.productRepository = productRepository;
        this.supplierRepository = supplierRepository;
        this.movementRepository = movementRepository;
    }

    /**
     * Report 1: Products whose current stock is at or below their reorder level,
     * sorted by shortage severity (largest deficit first).
     */
    public List<Product> lowStockReport() {
        return productRepository.findAll().stream()
                .filter(Product::isLowStock)
                .sorted(Comparator.comparingInt((Product p) -> p.reorderLevel() - p.stockQuantity()).reversed()
                        .thenComparing(Product::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Report 2: Inventory valuation grouped by clothing category.
     */
    public List<CategoryValuationRow> valuationByCategoryReport() {
        Map<String, List<Product>> byCategory = productRepository.findAll().stream()
                .collect(Collectors.groupingBy(Product::category));

        return byCategory.entrySet().stream()
                .map(entry -> {
                    List<Product> items = entry.getValue();
                    int totalUnits = items.stream().mapToInt(Product::stockQuantity).sum();
                    double totalValue = items.stream().mapToDouble(Product::inventoryValue).sum();
                    return new CategoryValuationRow(entry.getKey(), items.size(), totalUnits, totalValue);
                })
                .sorted(Comparator.comparingDouble(CategoryValuationRow::totalValue).reversed())
                .toList();
    }

    /**
     * Report 3: Most actively moved products ordered by total movement volume (IN + OUT).
     */
    public List<TopMovedRow> topMovedProductsReport(int limit) {
        Map<Long, List<StockMovement>> byProduct = movementRepository.findAll().stream()
                .collect(Collectors.groupingBy(StockMovement::productId));

        return byProduct.entrySet().stream()
                .map(entry -> {
                    long productId = entry.getKey();
                    List<StockMovement> movements = entry.getValue();
                    int totalIn = movements.stream()
                            .filter(m -> m.type() == MovementType.IN)
                            .mapToInt(StockMovement::quantity)
                            .sum();
                    int totalOut = movements.stream()
                            .filter(m -> m.type() == MovementType.OUT)
                            .mapToInt(StockMovement::quantity)
                            .sum();
                    String sku = productRepository.findById(productId).map(Product::sku).orElse("DELETED");
                    String name = productRepository.findById(productId).map(Product::name).orElse("(deleted product)");
                    return new TopMovedRow(productId, sku, name, totalIn, totalOut, totalIn + totalOut);
                })
                .sorted(Comparator.comparingInt(TopMovedRow::totalMoved).reversed()
                        .thenComparing(TopMovedRow::sku))
                .limit(limit > 0 ? limit : Long.MAX_VALUE)
                .toList();
    }

    /**
     * Report 4: Summary of products and inventory value per supplier.
     */
    public List<SupplierSummaryRow> supplierSummaryReport() {
        Map<Long, List<Product>> bySupplier = productRepository.findAll().stream()
                .collect(Collectors.groupingBy(Product::supplierId));

        return supplierRepository.findAll().stream()
                .map(supplier -> {
                    List<Product> products = bySupplier.getOrDefault(supplier.id(), List.of());
                    int units = products.stream().mapToInt(Product::stockQuantity).sum();
                    double value = products.stream().mapToDouble(Product::inventoryValue).sum();
                    return new SupplierSummaryRow(supplier.id(), supplier.name(), supplier.city(),
                            products.size(), units, value);
                })
                .sorted(Comparator.comparingDouble(SupplierSummaryRow::totalValue).reversed())
                .toList();
    }

    public double grandTotalInventoryValue() {
        return productRepository.findAll().stream()
                .mapToDouble(Product::inventoryValue)
                .sum();
    }

    /**
     * Exports a named report to a CSV file using atomic write replacement.
     */
    public Path exportReportToCsv(String reportName, Path targetFile) {
        List<String> lines = new ArrayList<>();
        switch (reportName.toLowerCase()) {
            case "low-stock" -> {
                lines.add("id,sku,name,category,size,color,stockQuantity,reorderLevel,deficit");
                for (Product p : lowStockReport()) {
                    lines.add(String.join(",",
                            String.valueOf(p.id()),
                            CsvUtil.escape(p.sku()),
                            CsvUtil.escape(p.name()),
                            CsvUtil.escape(p.category()),
                            CsvUtil.escape(p.size()),
                            CsvUtil.escape(p.color()),
                            String.valueOf(p.stockQuantity()),
                            String.valueOf(p.reorderLevel()),
                            String.valueOf(Math.max(0, p.reorderLevel() - p.stockQuantity()))));
                }
            }
            case "valuation" -> {
                lines.add("category,skuCount,totalUnits,totalValue");
                for (CategoryValuationRow row : valuationByCategoryReport()) {
                    lines.add(String.join(",",
                            CsvUtil.escape(row.category()),
                            String.valueOf(row.skuCount()),
                            String.valueOf(row.totalUnits()),
                            String.format(java.util.Locale.ROOT, "%.2f", row.totalValue())));
                }
            }
            case "top-moved" -> {
                lines.add("productId,sku,name,totalIn,totalOut,totalMoved");
                for (TopMovedRow row : topMovedProductsReport(0)) {
                    lines.add(String.join(",",
                            String.valueOf(row.productId()),
                            CsvUtil.escape(row.sku()),
                            CsvUtil.escape(row.name()),
                            String.valueOf(row.totalIn()),
                            String.valueOf(row.totalOut()),
                            String.valueOf(row.totalMoved())));
                }
            }
            case "suppliers" -> {
                lines.add("supplierId,supplierName,city,productCount,totalUnits,totalValue");
                for (SupplierSummaryRow row : supplierSummaryReport()) {
                    lines.add(String.join(",",
                            String.valueOf(row.supplierId()),
                            CsvUtil.escape(row.supplierName()),
                            CsvUtil.escape(row.city()),
                            String.valueOf(row.productCount()),
                            String.valueOf(row.totalUnits()),
                            String.format(java.util.Locale.ROOT, "%.2f", row.totalValue())));
                }
            }
            default -> throw new IllegalArgumentException(
                    "Unknown report '" + reportName + "'. Available: low-stock, valuation, top-moved, suppliers.");
        }

        try {
            CsvUtil.writeLinesAtomically(targetFile, lines);
            return targetFile;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to export report to " + targetFile, e);
        }
    }
}
