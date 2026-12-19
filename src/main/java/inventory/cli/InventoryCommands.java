package edu.bim2005.inventory.cli;

import edu.bim2005.inventory.annotation.Command;
import edu.bim2005.inventory.model.Product;
import edu.bim2005.inventory.model.StockMovement;
import edu.bim2005.inventory.model.Supplier;
import edu.bim2005.inventory.service.InventoryService;
import edu.bim2005.inventory.service.ReportService;
import edu.bim2005.inventory.service.StockOperationResult;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Defines all terminal commands using the custom {@link Command} runtime annotation.
 */
public class InventoryCommands {

    private final InventoryService inventoryService;
    private final ReportService reportService;
    private final CommandRegistry registry;

    public InventoryCommands(InventoryService inventoryService,
                             ReportService reportService,
                             CommandRegistry registry) {
        this.inventoryService = inventoryService;
        this.reportService = reportService;
        this.registry = registry;
    }

    @Command(name = "help", description = "List all available commands", usage = "help")
    public void help(List<String> args) {
        System.out.println("Available commands:");
        for (CommandRegistry.RegisteredCommand cmd : registry.listCommands()) {
            System.out.printf("  %-22s %s%n", cmd.name(), cmd.description());
            if (!cmd.usage().isBlank()) {
                System.out.printf("      usage: %s%n", cmd.usage());
            }
        }
    }

    @Command(name = "save", description = "Force save all records to CSV files", usage = "save")
    public void save(List<String> args) {
        inventoryService.saveAll();
        System.out.println("All records saved safely.");
    }

    @Command(name = "history", description = "Show recent inventory actions (Deque)", usage = "history")
    public void history(List<String> args) {
        List<String> entries = inventoryService.getRecentActivity();
        if (entries.isEmpty()) {
            System.out.println("No recent actions in this session.");
            return;
        }
        entries.forEach(System.out::println);
    }

    // ---------- Supplier CRUD ----------

    @Command(name = "supplier add", description = "Add a new clothing supplier",
            usage = "supplier add --name \"...\" --email \"...\" --phone \"...\" --city \"...\"")
    public void supplierAdd(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        Supplier s = inventoryService.addSupplier(
                ArgParser.requireString(opt, "name"),
                ArgParser.requireString(opt, "email"),
                ArgParser.requireString(opt, "phone"),
                ArgParser.requireString(opt, "city")
        );
        System.out.println("Supplier " + s.id() + " added: " + s.name() + " (" + s.city() + ").");
    }

    @Command(name = "supplier list", description = "List all suppliers (optional --city/--name filter)",
            usage = "supplier list [--city Istanbul] [--name Textile]")
    public void supplierList(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        List<Supplier> suppliers = inventoryService.searchSuppliers(opt.get("city"), opt.get("name"));
        if (suppliers.isEmpty()) {
            System.out.println("No suppliers found.");
            return;
        }
        System.out.printf("%-4s %-24s %-26s %-16s %-15s%n", "ID", "NAME", "EMAIL", "PHONE", "CITY");
        for (Supplier s : suppliers) {
            System.out.printf("%-4d %-24s %-26s %-16s %-15s%n",
                    s.id(), s.name(), s.contactEmail(), s.phone(), s.city());
        }
    }

    @Command(name = "supplier find", description = "Find a supplier by ID",
            usage = "supplier find --id 1")
    public void supplierFind(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        long id = ArgParser.requireLong(opt, "id");
        Supplier s = inventoryService.findSupplierById(id)
                .orElseThrow(() -> new IllegalArgumentException("Supplier not found with id=" + id));
        System.out.println("ID: " + s.id());
        System.out.println("Name: " + s.name());
        System.out.println("Email: " + s.contactEmail());
        System.out.println("Phone: " + s.phone());
        System.out.println("City: " + s.city());
    }

    @Command(name = "supplier update", description = "Update an existing supplier",
            usage = "supplier update --id 1 [--name ...] [--email ...] [--phone ...] [--city ...]")
    public void supplierUpdate(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        long id = ArgParser.requireLong(opt, "id");
        Supplier s = inventoryService.updateSupplier(id, opt.get("name"), opt.get("email"), opt.get("phone"), opt.get("city"));
        System.out.println("Supplier " + s.id() + " updated: " + s.name() + " (" + s.city() + ").");
    }

    @Command(name = "supplier delete", description = "Delete a supplier (only if no products link to it)",
            usage = "supplier delete --id 1")
    public void supplierDelete(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        long id = ArgParser.requireLong(opt, "id");
        inventoryService.deleteSupplier(id);
        System.out.println("Supplier " + id + " deleted.");
    }

    // ---------- Product CRUD & Search ----------

    @Command(name = "product add", description = "Add a new clothing product",
            usage = "product add --sku TS-01 --name \"Cotton Tee\" --category T-Shirt --size M --color Black --price 299.90 --stock 20 --reorder 5 --supplier 1")
    public void productAdd(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        Product p = inventoryService.addProduct(
                ArgParser.requireString(opt, "sku"),
                ArgParser.requireString(opt, "name"),
                ArgParser.requireString(opt, "category"),
                ArgParser.requireString(opt, "size"),
                ArgParser.requireString(opt, "color"),
                ArgParser.requireDouble(opt, "price"),
                ArgParser.requireInt(opt, "stock"),
                ArgParser.requireInt(opt, "reorder"),
                ArgParser.requireLong(opt, "supplier")
        );
        System.out.printf(Locale.ROOT, "Product %d added: [%s] %s (%s/%s) stock=%d price=%.2f%n",
                p.id(), p.sku(), p.name(), p.size(), p.color(), p.stockQuantity(), p.unitPrice());
    }

    @Command(name = "product list", description = "List all clothing products", usage = "product list")
    public void productList(List<String> args) {
        printProducts(inventoryService.listProducts());
    }

    @Command(name = "product find", description = "Find a product by --id or --sku",
            usage = "product find --id 1 | product find --sku TS-01")
    public void productFind(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        Product p;
        if (opt.containsKey("id")) {
            long id = ArgParser.requireLong(opt, "id");
            p = inventoryService.findProductById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Product not found with id=" + id));
        } else if (opt.containsKey("sku")) {
            String sku = ArgParser.requireString(opt, "sku");
            p = inventoryService.findProductBySku(sku)
                    .orElseThrow(() -> new IllegalArgumentException("Product not found with SKU=" + sku));
        } else {
            throw new IllegalArgumentException("Provide either --id or --sku.");
        }
        String supplierName = inventoryService.findSupplierById(p.supplierId())
                .map(Supplier::name).orElse("Unknown");
        System.out.printf(Locale.ROOT,
                "ID: %d | SKU: %s | Name: %s | Category: %s | Size: %s | Color: %s | Price: %.2f | Stock: %d | Reorder: %d | Supplier: %s (#%d)%s%n",
                p.id(), p.sku(), p.name(), p.category(), p.size(), p.color(),
                p.unitPrice(), p.stockQuantity(), p.reorderLevel(), supplierName, p.supplierId(),
                p.isLowStock() ? " [LOW STOCK]" : "");
    }

    @Command(name = "product update", description = "Update product details",
            usage = "product update --id 1 [--name ...] [--category ...] [--size ...] [--color ...] [--price ...] [--reorder ...] [--supplier ...]")
    public void productUpdate(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        long id = ArgParser.requireLong(opt, "id");
        Product p = inventoryService.updateProduct(
                id,
                opt.get("name"),
                opt.get("category"),
                opt.get("size"),
                opt.get("color"),
                ArgParser.optionalDouble(opt, "price"),
                ArgParser.optionalInt(opt, "reorder"),
                ArgParser.optionalLong(opt, "supplier")
        );
        System.out.printf(Locale.ROOT, "Product %d updated: [%s] %s price=%.2f reorder=%d%n",
                p.id(), p.sku(), p.name(), p.unitPrice(), p.reorderLevel());
    }

    @Command(name = "product delete", description = "Delete a product (only when stock is 0)",
            usage = "product delete --id 1")
    public void productDelete(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        long id = ArgParser.requireLong(opt, "id");
        inventoryService.deleteProduct(id);
        System.out.println("Product " + id + " deleted.");
    }

    @Command(name = "product search", description = "Search and filter products by multiple fields",
            usage = "product search [--name ...] [--category ...] [--size M] [--color Black] [--min-price 100] [--max-price 500] [--supplier 1] [--low-stock]")
    public void productSearch(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        boolean lowStock = opt.containsKey("low-stock");
        List<Product> results = inventoryService.searchProducts(
                opt.get("name"),
                opt.get("category"),
                opt.get("size"),
                opt.get("color"),
                ArgParser.optionalDouble(opt, "min-price"),
                ArgParser.optionalDouble(opt, "max-price"),
                ArgParser.optionalLong(opt, "supplier"),
                lowStock
        );
        printProducts(results);
    }

    @Command(name = "product categories", description = "List unique clothing categories", usage = "product categories")
    public void productCategories(List<String> args) {
        Set<String> categories = inventoryService.listCategories();
        if (categories.isEmpty()) {
            System.out.println("No categories yet.");
            return;
        }
        System.out.println("Categories: " + String.join(", ", categories));
    }

    // ---------- Stock Movements (Core Process) ----------

    @Command(name = "stock in", description = "Add incoming stock (supplier delivery, return)",
            usage = "stock in --product 1 --qty 15 [--reason SUPPLIER_DELIVERY] [--note \"...\"]")
    public void stockIn(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        StockOperationResult res = inventoryService.stockIn(
                ArgParser.requireLong(opt, "product"),
                ArgParser.requireInt(opt, "qty"),
                opt.get("reason"),
                opt.get("note")
        );
        System.out.println("Movement #" + res.movement().id() + " recorded (IN +" + res.movement().quantity()
                + "). New stock for [" + res.product().sku() + "] " + res.product().name()
                + ": " + res.product().stockQuantity());
    }

    @Command(name = "stock out", description = "Remove stock (sale, damage, return to supplier)",
            usage = "stock out --product 1 --qty 5 [--reason SALE] [--note \"...\"]")
    public void stockOut(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        StockOperationResult res = inventoryService.stockOut(
                ArgParser.requireLong(opt, "product"),
                ArgParser.requireInt(opt, "qty"),
                opt.get("reason"),
                opt.get("note")
        );
        System.out.println("Movement #" + res.movement().id() + " recorded (OUT -" + res.movement().quantity()
                + "). New stock for [" + res.product().sku() + "] " + res.product().name()
                + ": " + res.product().stockQuantity());
        res.warning().ifPresent(System.err::println);
    }

    @Command(name = "stock history", description = "Show stock movement history (optionally for one --product)",
            usage = "stock history [--product 1]")
    public void stockHistory(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        List<StockMovement> movements = opt.containsKey("product")
                ? inventoryService.getMovementsForProduct(ArgParser.requireLong(opt, "product"))
                : inventoryService.listAllMovements();

        if (movements.isEmpty()) {
            System.out.println("No stock movements found.");
            return;
        }
        System.out.printf("%-4s %-9s %-5s %-5s %-18s %-20s %s%n",
                "ID", "PRODUCT", "TYPE", "QTY", "REASON", "TIMESTAMP", "NOTE");
        for (StockMovement m : movements) {
            System.out.printf("%-4d %-9d %-5s %-5d %-18s %-20s %s%n",
                    m.id(), m.productId(), m.type(), m.quantity(), m.reason(), m.timestamp(), m.note());
        }
    }

    // ---------- Reports (Streams) & CSV Export ----------

    @Command(name = "report low-stock", description = "Report products at or below reorder level",
            usage = "report low-stock")
    public void reportLowStock(List<String> args) {
        List<Product> low = reportService.lowStockReport();
        if (low.isEmpty()) {
            System.out.println("All products are above their reorder levels.");
            return;
        }
        System.out.printf("%-4s %-10s %-22s %-6s %-8s %-7s %-7s%n",
                "ID", "SKU", "NAME", "SIZE", "STOCK", "REORDER", "DEFICIT");
        for (Product p : low) {
            System.out.printf("%-4d %-10s %-22s %-6s %-8d %-7d %-7d%n",
                    p.id(), p.sku(), p.name(), p.size(), p.stockQuantity(), p.reorderLevel(),
                    Math.max(0, p.reorderLevel() - p.stockQuantity()));
        }
    }

    @Command(name = "report valuation", description = "Report total inventory value grouped by category",
            usage = "report valuation")
    public void reportValuation(List<String> args) {
        List<ReportService.CategoryValuationRow> rows = reportService.valuationByCategoryReport();
        if (rows.isEmpty()) {
            System.out.println("No products in inventory.");
            return;
        }
        System.out.printf("%-18s %-6s %-12s %14s%n", "CATEGORY", "SKUS", "TOTAL UNITS", "TOTAL VALUE");
        for (ReportService.CategoryValuationRow row : rows) {
            System.out.printf(Locale.ROOT, "%-18s %-6d %-12d %14.2f%n",
                    row.category(), row.skuCount(), row.totalUnits(), row.totalValue());
        }
        System.out.printf(Locale.ROOT, "Grand Total Inventory Value: %.2f%n", reportService.grandTotalInventoryValue());
    }

    @Command(name = "report top-moved", description = "Report most actively moved products",
            usage = "report top-moved [--limit 5]")
    public void reportTopMoved(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        Integer limit = ArgParser.optionalInt(opt, "limit");
        List<ReportService.TopMovedRow> rows = reportService.topMovedProductsReport(limit != null ? limit : 10);
        if (rows.isEmpty()) {
            System.out.println("No stock movements recorded yet.");
            return;
        }
        System.out.printf("%-4s %-10s %-22s %-8s %-8s %-8s%n", "ID", "SKU", "NAME", "IN", "OUT", "TOTAL");
        for (ReportService.TopMovedRow row : rows) {
            System.out.printf("%-4d %-10s %-22s %-8d %-8d %-8d%n",
                    row.productId(), row.sku(), row.name(), row.totalIn(), row.totalOut(), row.totalMoved());
        }
    }

    @Command(name = "report suppliers", description = "Report product count and inventory value per supplier",
            usage = "report suppliers")
    public void reportSuppliers(List<String> args) {
        List<ReportService.SupplierSummaryRow> rows = reportService.supplierSummaryReport();
        if (rows.isEmpty()) {
            System.out.println("No suppliers found.");
            return;
        }
        System.out.printf("%-4s %-22s %-14s %-8s %-8s %14s%n", "ID", "SUPPLIER", "CITY", "SKUS", "UNITS", "VALUE");
        for (ReportService.SupplierSummaryRow row : rows) {
            System.out.printf(Locale.ROOT, "%-4d %-22s %-14s %-8d %-8d %14.2f%n",
                    row.supplierId(), row.supplierName(), row.city(), row.productCount(), row.totalUnits(), row.totalValue());
        }
    }

    @Command(name = "report export", description = "Export a report to a CSV file",
            usage = "report export --report low-stock --file reports/low-stock.csv")
    public void reportExport(List<String> args) {
        Map<String, String> opt = ArgParser.parseOptions(args);
        String reportName = ArgParser.requireString(opt, "report");
        Path file = Path.of(ArgParser.requireString(opt, "file"));
        Path exported = reportService.exportReportToCsv(reportName, file);
        System.out.println("Report '" + reportName + "' exported to " + exported.toAbsolutePath());
    }

    private void printProducts(List<Product> products) {
        if (products.isEmpty()) {
            System.out.println("No products found.");
            return;
        }
        System.out.printf("%-4s %-10s %-22s %-12s %-5s %-10s %10s %6s %7s %s%n",
                "ID", "SKU", "NAME", "CATEGORY", "SIZE", "COLOR", "PRICE", "STOCK", "MIN", "SUP");
        for (Product p : products) {
            System.out.printf(Locale.ROOT, "%-4d %-10s %-22s %-12s %-5s %-10s %10.2f %6d %7d %d%s%n",
                    p.id(), p.sku(), p.name(), p.category(), p.size(), p.color(),
                    p.unitPrice(), p.stockQuantity(), p.reorderLevel(), p.supplierId(),
                    p.isLowStock() ? " !" : "");
        }
    }
}
