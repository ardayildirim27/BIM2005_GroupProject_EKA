package edu.bim2005.inventory.service;

import edu.bim2005.inventory.model.MovementType;
import edu.bim2005.inventory.model.Product;
import edu.bim2005.inventory.model.StockMovement;
import edu.bim2005.inventory.model.Supplier;
import edu.bim2005.inventory.repository.ProductRepository;
import edu.bim2005.inventory.repository.StockMovementRepository;
import edu.bim2005.inventory.repository.SupplierRepository;
import edu.bim2005.inventory.validation.EntityValidator;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Core business service for managing clothing store suppliers, products, and stock movements.
 */
public class InventoryService {

    private static final int MAX_ACTIVITY_LOG_SIZE = 20;

    private final SupplierRepository supplierRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;

    // Bounded deque keeping the most recent actions for quick auditing via the `history` command.
    private final Deque<String> recentActivity = new ArrayDeque<>();

    public InventoryService(SupplierRepository supplierRepository,
                            ProductRepository productRepository,
                            StockMovementRepository movementRepository) {
        this.supplierRepository = supplierRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
    }

    public void loadAll() {
        supplierRepository.loadAll();
        productRepository.loadAll();
        movementRepository.loadAll();
    }

    public void saveAll() {
        supplierRepository.saveAll();
        productRepository.saveAll();
        movementRepository.saveAll();
    }

    public boolean saveIfDirty() {
        boolean saved = false;
        if (supplierRepository.isDirty()) {
            supplierRepository.saveAll();
            saved = true;
        }
        if (productRepository.isDirty()) {
            productRepository.saveAll();
            saved = true;
        }
        if (movementRepository.isDirty()) {
            movementRepository.saveAll();
            saved = true;
        }
        return saved;
    }

    public List<String> getRecentActivity() {
        synchronized (recentActivity) {
            return List.copyOf(recentActivity);
        }
    }

    private void recordActivity(String message) {
        synchronized (recentActivity) {
            if (recentActivity.size() >= MAX_ACTIVITY_LOG_SIZE) {
                recentActivity.pollFirst();
            }
            recentActivity.addLast("[" + LocalDateTime.now().withNano(0) + "] " + message);
        }
    }

    // ---------- Supplier CRUD ----------

    public Supplier addSupplier(String name, String email, String phone, String city) {
        Supplier candidate = new Supplier(supplierRepository.nextId(), name, email, phone, city);
        EntityValidator.validate(candidate);

        supplierRepository.findByNameIgnoreCase(name.trim()).ifPresent(existing -> {
            throw new IllegalArgumentException("Supplier with name '" + name + "' already exists (id=" + existing.id() + ").");
        });

        Supplier saved = supplierRepository.save(candidate);
        recordActivity("Added supplier #" + saved.id() + " (" + saved.name() + ")");
        return saved;
    }

    public List<Supplier> listSuppliers() {
        return supplierRepository.findAll();
    }

    public Optional<Supplier> findSupplierById(long id) {
        return supplierRepository.findById(id);
    }

    public List<Supplier> searchSuppliers(String cityFilter, String nameFilter) {
        return supplierRepository.findAll().stream()
                .filter(s -> cityFilter == null || cityFilter.isBlank()
                        || s.city().toLowerCase().contains(cityFilter.toLowerCase()))
                .filter(s -> nameFilter == null || nameFilter.isBlank()
                        || s.name().toLowerCase().contains(nameFilter.toLowerCase()))
                .sorted(Comparator.comparing(Supplier::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public Supplier updateSupplier(long id, String name, String email, String phone, String city) {
        Supplier existing = supplierRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Supplier not found with id=" + id));

        Supplier updated = new Supplier(
                id,
                name != null && !name.isBlank() ? name : existing.name(),
                email != null && !email.isBlank() ? email : existing.contactEmail(),
                phone != null && !phone.isBlank() ? phone : existing.phone(),
                city != null && !city.isBlank() ? city : existing.city()
        );
        EntityValidator.validate(updated);

        supplierRepository.findByNameIgnoreCase(updated.name())
                .filter(other -> other.id() != id)
                .ifPresent(other -> {
                    throw new IllegalArgumentException("Another supplier already uses name '" + updated.name() + "'.");
                });

        supplierRepository.save(updated);
        recordActivity("Updated supplier #" + id + " (" + updated.name() + ")");
        return updated;
    }

    public void deleteSupplier(long id) {
        Supplier existing = supplierRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Supplier not found with id=" + id));

        List<Product> linkedProducts = productRepository.findBySupplierId(id);
        if (!linkedProducts.isEmpty()) {
            throw new IllegalStateException("Cannot delete supplier #" + id + " (" + existing.name()
                    + ") because " + linkedProducts.size() + " product(s) are linked to it.");
        }

        supplierRepository.deleteById(id);
        recordActivity("Deleted supplier #" + id + " (" + existing.name() + ")");
    }

    // ---------- Product CRUD ----------

    public Product addProduct(String sku, String name, String category, String size, String color,
                              double unitPrice, int initialStock, int reorderLevel, long supplierId) {
        if (!supplierRepository.existsById(supplierId)) {
            throw new IllegalArgumentException("Supplier not found with id=" + supplierId);
        }

        Product candidate = new Product(
                productRepository.nextId(),
                sku, name, category, size.toUpperCase(), color,
                unitPrice, initialStock, reorderLevel, supplierId
        );
        EntityValidator.validate(candidate);

        productRepository.findBySkuIgnoreCase(sku.trim()).ifPresent(existing -> {
            throw new IllegalArgumentException("Product with SKU '" + sku + "' already exists (id=" + existing.id() + ").");
        });

        Product saved = productRepository.save(candidate);
        if (initialStock > 0) {
            StockMovement opening = new StockMovement(
                    movementRepository.nextId(),
                    saved.id(),
                    MovementType.IN,
                    initialStock,
                    "INITIAL_STOCK",
                    "Opening stock on product creation",
                    LocalDateTime.now().withNano(0),
                    saved.unitPrice()
            );
            movementRepository.save(opening);
        }
        recordActivity("Added product #" + saved.id() + " [" + saved.sku() + "] " + saved.name());
        return saved;
    }

    public List<Product> listProducts() {
        return productRepository.findAll();
    }

    public Optional<Product> findProductById(long id) {
        return productRepository.findById(id);
    }

    public Optional<Product> findProductBySku(String sku) {
        return productRepository.findBySkuIgnoreCase(sku);
    }

    public Set<String> listCategories() {
        return productRepository.findAllCategories();
    }

    public Product updateProduct(long id, String name, String category, String size, String color,
                                 Double unitPrice, Integer reorderLevel, Long supplierId) {
        Product existing = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with id=" + id));

        long targetSupplierId = supplierId != null ? supplierId : existing.supplierId();
        if (!supplierRepository.existsById(targetSupplierId)) {
            throw new IllegalArgumentException("Supplier not found with id=" + targetSupplierId);
        }

        Product updated = new Product(
                id,
                existing.sku(),
                name != null && !name.isBlank() ? name : existing.name(),
                category != null && !category.isBlank() ? category : existing.category(),
                size != null && !size.isBlank() ? size.toUpperCase() : existing.size(),
                color != null && !color.isBlank() ? color : existing.color(),
                unitPrice != null ? unitPrice : existing.unitPrice(),
                existing.stockQuantity(),
                reorderLevel != null ? reorderLevel : existing.reorderLevel(),
                targetSupplierId
        );
        EntityValidator.validate(updated);

        productRepository.save(updated);
        recordActivity("Updated product #" + id + " [" + updated.sku() + "]");
        return updated;
    }

    public void deleteProduct(long id) {
        Product existing = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with id=" + id));

        if (existing.stockQuantity() > 0) {
            throw new IllegalStateException("Cannot delete product #" + id + " (" + existing.name()
                    + ") while stockQuantity is " + existing.stockQuantity() + ". Reduce stock to 0 first.");
        }

        productRepository.deleteById(id);
        recordActivity("Deleted product #" + id + " [" + existing.sku() + "]");
    }

    // ---------- Multi-field Search & Filter ----------

    public List<Product> searchProducts(String nameQuery,
                                        String category,
                                        String size,
                                        String color,
                                        Double minPrice,
                                        Double maxPrice,
                                        Long supplierId,
                                        boolean lowStockOnly) {
        return productRepository.findAll().stream()
                .filter(p -> nameQuery == null || nameQuery.isBlank()
                        || p.name().toLowerCase().contains(nameQuery.toLowerCase())
                        || p.sku().toLowerCase().contains(nameQuery.toLowerCase()))
                .filter(p -> category == null || category.isBlank()
                        || p.category().equalsIgnoreCase(category))
                .filter(p -> size == null || size.isBlank()
                        || p.size().equalsIgnoreCase(size))
                .filter(p -> color == null || color.isBlank()
                        || p.color().equalsIgnoreCase(color))
                .filter(p -> minPrice == null || p.unitPrice() >= minPrice)
                .filter(p -> maxPrice == null || p.unitPrice() <= maxPrice)
                .filter(p -> supplierId == null || p.supplierId() == supplierId)
                .filter(p -> !lowStockOnly || p.isLowStock())
                .sorted(Comparator.comparing(Product::category, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Product::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    // ---------- Core Process: Stock IN & Stock OUT (Business Rules) ----------

    public synchronized StockOperationResult stockIn(long productId, int quantity, String reason, String note) {
        // Business rule 1: quantity must be strictly positive.
        if (quantity <= 0) {
            throw new IllegalArgumentException("Stock-in quantity must be greater than 0.");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with id=" + productId));

        String effectiveReason = (reason == null || reason.isBlank()) ? "SUPPLIER_DELIVERY" : reason.toUpperCase();
        StockMovement movement = new StockMovement(
                movementRepository.nextId(),
                productId,
                MovementType.IN,
                quantity,
                effectiveReason,
                note == null ? "" : note,
                LocalDateTime.now().withNano(0),
                product.unitPrice()
        );
        EntityValidator.validate(movement);

        Product updated = product.withStockQuantity(product.stockQuantity() + quantity);
        productRepository.save(updated);
        movementRepository.save(movement);

        recordActivity("Stock IN +" + quantity + " for #" + product.id() + " [" + product.sku()
                + "] -> " + updated.stockQuantity());

        return new StockOperationResult(updated, movement, Optional.empty());
    }

    public synchronized StockOperationResult stockOut(long productId, int quantity, String reason, String note) {
        // Business rule 1: quantity must be strictly positive.
        if (quantity <= 0) {
            throw new IllegalArgumentException("Stock-out quantity must be greater than 0.");
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Product not found with id=" + productId));

        // Business rule 2: no negative stock allowed.
        int newQuantity = product.stockQuantity() - quantity;
        if (newQuantity < 0) {
            throw new IllegalStateException("Insufficient stock for product #" + productId
                    + " (" + product.name() + "). Available: " + product.stockQuantity()
                    + ", requested: " + quantity + ".");
        }

        String effectiveReason = (reason == null || reason.isBlank()) ? "SALE" : reason.toUpperCase();
        StockMovement movement = new StockMovement(
                movementRepository.nextId(),
                productId,
                MovementType.OUT,
                quantity,
                effectiveReason,
                note == null ? "" : note,
                LocalDateTime.now().withNano(0),
                product.unitPrice()
        );
        EntityValidator.validate(movement);

        Product updated = product.withStockQuantity(newQuantity);
        productRepository.save(updated);
        movementRepository.save(movement);

        // Business rule 3: low-stock warning when stock drops to or below reorderLevel.
        Optional<String> warning = Optional.empty();
        if (updated.isLowStock()) {
            warning = Optional.of("WARNING: Low stock for [" + updated.sku() + "] " + updated.name()
                    + " (current: " + updated.stockQuantity()
                    + ", reorder level: " + updated.reorderLevel() + ").");
        }

        recordActivity("Stock OUT -" + quantity + " for #" + product.id() + " [" + product.sku()
                + "] -> " + updated.stockQuantity());

        return new StockOperationResult(updated, movement, warning);
    }

    public List<StockMovement> getMovementsForProduct(long productId) {
        if (!productRepository.existsById(productId)) {
            throw new IllegalArgumentException("Product not found with id=" + productId);
        }
        return movementRepository.findByProductId(productId);
    }

    public List<StockMovement> listAllMovements() {
        return movementRepository.findAll();
    }
}
