package edu.bim2005.inventory;

import edu.bim2005.inventory.model.Product;
import edu.bim2005.inventory.model.Supplier;
import edu.bim2005.inventory.repository.CsvUtil;
import edu.bim2005.inventory.repository.ProductRepository;
import edu.bim2005.inventory.repository.StockMovementRepository;
import edu.bim2005.inventory.repository.SupplierRepository;
import edu.bim2005.inventory.service.InventoryService;
import edu.bim2005.inventory.service.ReportService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ReportAndPersistenceTest {

    @TempDir
    Path tempDir;

    @Test
    void csvRoundTripPersistsEntitiesAndRestoresIdSequence() {
        SupplierRepository sRepo1 = new SupplierRepository(tempDir.resolve("suppliers.csv"));
        ProductRepository pRepo1 = new ProductRepository(tempDir.resolve("products.csv"));
        StockMovementRepository mRepo1 = new StockMovementRepository(tempDir.resolve("movements.csv"));
        InventoryService service1 = new InventoryService(sRepo1, pRepo1, mRepo1);

        Supplier s = service1.addSupplier("Kuzey, Tekstil \"A.S.\"", "kuzey@tekstil.com", "0216-555-0199", "Istanbul");
        Product p = service1.addProduct("DR-01", "Summer Dress", "Dress", "S", "Floral", 950.50, 12, 4, s.id());
        service1.stockOut(p.id(), 2, "SALE", "Online order");
        service1.saveAll();

        // Reload into fresh repositories.
        SupplierRepository sRepo2 = new SupplierRepository(tempDir.resolve("suppliers.csv"));
        ProductRepository pRepo2 = new ProductRepository(tempDir.resolve("products.csv"));
        StockMovementRepository mRepo2 = new StockMovementRepository(tempDir.resolve("movements.csv"));
        InventoryService service2 = new InventoryService(sRepo2, pRepo2, mRepo2);
        service2.loadAll();

        assertEquals("Kuzey, Tekstil \"A.S.\"", service2.findSupplierById(s.id()).orElseThrow().name());
        assertEquals(10, service2.findProductById(p.id()).orElseThrow().stockQuantity());
        assertEquals(2, service2.getMovementsForProduct(p.id()).size());

        // Next ID must continue after max loaded ID.
        Supplier s2 = service2.addSupplier("Yeni Tedarik", "yeni@tekstil.com", "0312-555-0100", "Ankara");
        assertEquals(s.id() + 1, s2.id());
    }

    @Test
    void csvEscapeAndParseHandlesCommasAndQuotes() {
        String original = "Jacket, \"Limited Edition\" 2026";
        String escaped = CsvUtil.escape(original);
        List<String> parsed = CsvUtil.parseLine("1," + escaped + ",100");
        assertEquals(3, parsed.size());
        assertEquals(original, parsed.get(1));
    }

    @Test
    void lowStockReportOrdersByLargestDeficitFirst() {
        SupplierRepository sRepo = new SupplierRepository(tempDir.resolve("s.csv"));
        ProductRepository pRepo = new ProductRepository(tempDir.resolve("p.csv"));
        StockMovementRepository mRepo = new StockMovementRepository(tempDir.resolve("m.csv"));
        InventoryService service = new InventoryService(sRepo, pRepo, mRepo);
        ReportService reports = new ReportService(pRepo, sRepo, mRepo);

        Supplier s = service.addSupplier("Atlas", "a@atlas.com", "0212-100-0000", "Istanbul");
        service.addProduct("A1", "Shirt A", "Shirt", "M", "Blue", 300.0, 2, 10, s.id()); // deficit 8
        service.addProduct("B1", "Shirt B", "Shirt", "L", "Red", 300.0, 4, 6, s.id());   // deficit 2
        service.addProduct("C1", "Shirt C", "Shirt", "S", "White", 300.0, 20, 5, s.id()); // healthy

        List<Product> low = reports.lowStockReport();
        assertEquals(2, low.size());
        assertEquals("A1", low.get(0).sku());
        assertEquals("B1", low.get(1).sku());
    }

    @Test
    void valuationAndTopMovedReportsComputeAccurateTotals() {
        SupplierRepository sRepo = new SupplierRepository(tempDir.resolve("s.csv"));
        ProductRepository pRepo = new ProductRepository(tempDir.resolve("p.csv"));
        StockMovementRepository mRepo = new StockMovementRepository(tempDir.resolve("m.csv"));
        InventoryService service = new InventoryService(sRepo, pRepo, mRepo);
        ReportService reports = new ReportService(pRepo, sRepo, mRepo);

        Supplier s = service.addSupplier("Atlas", "a@atlas.com", "0212-100-0000", "Istanbul");
        Product p1 = service.addProduct("TS-1", "Tee", "T-Shirt", "M", "Black", 200.0, 10, 2, s.id());
        Product p2 = service.addProduct("JK-1", "Jacket", "Outerwear", "L", "Green", 1000.0, 5, 1, s.id());
        service.stockOut(p1.id(), 4, "SALE", "day1");
        service.stockIn(p1.id(), 10, "RESTOCK", "day2");

        var valuation = reports.valuationByCategoryReport();
        assertEquals("Outerwear", valuation.get(0).category());
        assertEquals(5000.0, valuation.get(0).totalValue(), 0.001);
        assertEquals(8200.0, reports.grandTotalInventoryValue(), 0.001); // 5*1000 + 16*200

        var topMoved = reports.topMovedProductsReport(1);
        assertEquals(1, topMoved.size());
        assertEquals("TS-1", topMoved.get(0).sku());
        assertEquals(24, topMoved.get(0).totalMoved()); // 10 init + 4 out + 10 in
    }

    @Test
    void exportReportToCsvWritesValidFile() throws Exception {
        SupplierRepository sRepo = new SupplierRepository(tempDir.resolve("s.csv"));
        ProductRepository pRepo = new ProductRepository(tempDir.resolve("p.csv"));
        StockMovementRepository mRepo = new StockMovementRepository(tempDir.resolve("m.csv"));
        InventoryService service = new InventoryService(sRepo, pRepo, mRepo);
        ReportService reports = new ReportService(pRepo, sRepo, mRepo);

        Supplier s = service.addSupplier("Atlas", "a@atlas.com", "0212-100-0000", "Istanbul");
        service.addProduct("SK-1", "Skirt", "Skirt", "S", "Pink", 450.0, 1, 5, s.id());

        Path out = tempDir.resolve("exports/low-stock.csv");
        reports.exportReportToCsv("low-stock", out);

        assertTrue(Files.exists(out));
        List<String> lines = Files.readAllLines(out);
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).contains("deficit"));
        assertTrue(lines.get(1).contains("SK-1"));
    }

    @Test
    void exportUnknownReportThrowsException() {
        SupplierRepository sRepo = new SupplierRepository(tempDir.resolve("s.csv"));
        ProductRepository pRepo = new ProductRepository(tempDir.resolve("p.csv"));
        StockMovementRepository mRepo = new StockMovementRepository(tempDir.resolve("m.csv"));
        ReportService reports = new ReportService(pRepo, sRepo, mRepo);

        assertThrows(IllegalArgumentException.class, () ->
                reports.exportReportToCsv("unknown-report", tempDir.resolve("bad.csv")));
    }
}
