package inventory.model;

import java.math.BigDecimal;

/** One size and colour of an item is one product. Stock is computed from movements. */
public record Product(long id, String sku, String name, Category category,
                      Size size, String color, BigDecimal price,
                      int minStock, long supplierId) {}
