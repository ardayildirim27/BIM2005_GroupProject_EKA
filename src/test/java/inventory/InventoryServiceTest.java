package edu.bim2005.inventory;

import edu.bim2005.inventory.model.Product;
import edu.bim2005.inventory.model.Supplier;
import edu.bim2005.inventory.repository.ProductRepository;
import edu.bim2005.inventory.repository.StockMovementRepository;
import edu.bim2005.inventory.repository.SupplierRepository;
import edu.bim2005.inventory.service.InventoryService;
import edu.bim2005.inventory.service.StockOperationResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class InventoryServiceTest {

    @TempDir
    Path tempDir;

    private InventoryService service;

    @BeforeEach
    void setUp() {
        SupplierRepository supplierRepo = new SupplierRepository(tempDir.resolve("suppliers.csv"));
        ProductRepository productRepo = new ProductRepository(tempDir.resolve("products.csv"));
        StockMovementRepository movementRepo = new StockMovementRepository(tempDir.resolve("movements.csv"));
        service = new InventoryService(supplierRepo, productRepo, movementRepo);
    }

    @Test
    void supplierCrudWorksEndToEnd() {
        Supplier created = service.addSupplier("Anadolu Tekstil", "info@anadolu.com", "0212-555-0101", "Istanbul");
        assertEquals(1L, created.id());

        Supplier updated = service.updateSupplier(created.id(), null, "sales@anadolu.com", null, "Bursa");
        assertEquals("sales@anadolu.com", updated.contactEmail());
        assertEquals("Bursa", updated.city());
        assertEquals("Anadolu Tekstil", updated.name());

        assertTrue(service.findSupplierById(created.id()).isPresent());
        service.deleteSupplier(created.id());
        assertTrue(service.findSupplierById(created.id()).isEmpty());
    }

    @Test
    void duplicateSupplierNameThrowsException() {
        service.addSupplier("Mavi Kumas", "a@mavi.com", "0212-111-1111", "Istanbul");
        assertThrows(IllegalArgumentException.class, () ->
                service.addSupplier("mavi kumas", "b@mavi.com", "0212-222-2222", "Izmir"));
    }

    @Test
    void cannotDeleteSupplierWithLinkedProducts() {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        service.addProduct("TS-001", "Basic Tee", "T-Shirt", "M", "White", 249.90, 10, 3, s.id());
        assertThrows(IllegalStateException.class, () -> service.deleteSupplier(s.id()));
    }

    @Test
    void productCrudAndDuplicateSkuCheck() {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        Product p = service.addProduct("JK-100", "Denim Jacket", "Jacket", "L", "Blue", 1299.0, 5, 2, s.id());

        assertThrows(IllegalArgumentException.class, () ->
                service.addProduct("jk-100", "Another Jacket", "Jacket", "M", "Black", 999.0, 2, 1, s.id()));

        Product updated = service.updateProduct(p.id(), "Vintage Denim Jacket", null, null, null, 1499.0, 3, null);
        assertEquals("Vintage Denim Jacket", updated.name());
        assertEquals(1499.0, updated.unitPrice());
        assertEquals(3, updated.reorderLevel());
    }

    @Test
    void cannotDeleteProductWithPositiveStock() {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        Product p = service.addProduct("PN-01", "Slim Jeans", "Pants", "32", "Indigo", 899.0, 4, 2, s.id());

        assertThrows(IllegalStateException.class, () -> service.deleteProduct(p.id()));

        service.stockOut(p.id(), 4, "SALE", "Cleared stock");
        assertDoesNotThrow(() -> service.deleteProduct(p.id()));
        assertTrue(service.findProductById(p.id()).isEmpty());
    }

    @Test
    void stockInIncreasesQuantityAndRecordsMovement() {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        Product p = service.addProduct("TS-02", "Polo Shirt", "T-Shirt", "M", "Navy", 399.0, 10, 4, s.id());

        StockOperationResult res = service.stockIn(p.id(), 15, "SUPPLIER_DELIVERY", "Weekly batch");
        assertEquals(25, res.product().stockQuantity());
        assertTrue(res.warning().isEmpty());
        assertEquals(2, service.getMovementsForProduct(p.id()).size()); // opening + delivery
    }

    @Test
    void stockOutRejectsNegativeResultingStock() {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        Product p = service.addProduct("HD-01", "Fleece Hoodie", "Hoodie", "XL", "Grey", 799.0, 3, 2, s.id());

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                service.stockOut(p.id(), 5, "SALE", "Too large"));
        assertTrue(ex.getMessage().contains("Insufficient stock"));
        assertEquals(3, service.findProductById(p.id()).orElseThrow().stockQuantity());
    }

    @Test
    void stockOutEmitsLowStockWarningAtOrBelowReorderLevel() {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        Product p = service.addProduct("SW-01", "Wool Sweater", "Sweater", "S", "Cream", 699.0, 6, 3, s.id());

        StockOperationResult res = service.stockOut(p.id(), 3, "SALE", "Customer purchase");
        assertEquals(3, res.product().stockQuantity());
        assertTrue(res.warning().isPresent());
        assertTrue(res.warning().get().contains("Low stock"));
    }

    @Test
    void stockOperationsRejectNonPositiveQuantity() {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        Product p = service.addProduct("CT-01", "Trench Coat", "Coat", "M", "Beige", 1999.0, 5, 1, s.id());

        assertThrows(IllegalArgumentException.class, () -> service.stockIn(p.id(), 0, "TEST", ""));
        assertThrows(IllegalArgumentException.class, () -> service.stockOut(p.id(), -2, "TEST", ""));
    }

    @Test
    void multiFieldSearchFiltersCorrectly() {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        service.addProduct("TS-10", "Black Cotton Tee", "T-Shirt", "M", "Black", 250.0, 2, 5, s.id());
        service.addProduct("TS-11", "White Cotton Tee", "T-Shirt", "L", "White", 280.0, 20, 5, s.id());
        service.addProduct("PN-10", "Black Chino Pants", "Pants", "M", "Black", 650.0, 12, 3, s.id());

        List<Product> result = service.searchProducts(null, "T-Shirt", "M", "Black", 200.0, 300.0, s.id(), true);
        assertEquals(1, result.size());
        assertEquals("TS-10", result.get(0).sku());
    }

    @Test
    void concurrentStockInIsThreadSafe() throws InterruptedException {
        Supplier s = service.addSupplier("Ege Moda", "ege@moda.com", "0232-555-0101", "Izmir");
        Product p = service.addProduct("SC-01", "Cotton Scarf", "Accessory", "ONE", "Red", 149.0, 0, 5, s.id());

        int threads = 8;
        int incrementsPerThread = 25;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    for (int j = 0; j < incrementsPerThread; j++) {
                        service.stockIn(p.id(), 1, "BATCH", "concurrent");
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await();
        pool.shutdown();

        assertEquals(threads * incrementsPerThread,
                service.findProductById(p.id()).orElseThrow().stockQuantity());
    }
}
