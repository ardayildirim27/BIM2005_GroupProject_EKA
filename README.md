# Clothing Store Inventory & Stock MIS

**Course:** BIM2005 Computer Programming III — Term Project (Fall 2026)  
**Topic:** Inventory and Stock Management (Giyim Mağazası / Clothing Store)

A terminal-based Management Information System (MIS) built in Java 25 and Maven for managing a clothing store's suppliers, products (SKU, category, size, color, price, reorder level), and stock movements (`IN` / `OUT`). All records are persisted safely to CSV files using atomic temp-file replacement, with periodic background auto-saving.

---

## Build & Run

### Prerequisites
- Java 25 (JDK 25)
- Internet access on first run of `./mvnw` (if Maven is not already installed locally)

### Build & Test
```bash
./mvnw clean package
./mvnw test
```

### Run
```bash
# Default data directory (./data) and auto-save every 60 seconds
java -jar target/clothing-inventory.jar

# Custom data directory
java -jar target/clothing-inventory.jar --data-dir ./my-store-data

# Custom auto-save interval via environment variable (in seconds)
INVENTORY_AUTO_SAVE_SECONDS=30 java -jar target/clothing-inventory.jar --data-dir ./data

# Help and version
java -jar target/clothing-inventory.jar --help
java -jar target/clothing-inventory.jar --version
```

### Exit Codes
- `0`: Normal exit (`--help`, `--version`, or `exit`/`quit`)
- `1`: Runtime data-loading error
- `2`: Invalid CLI usage (unknown flag, missing `--data-dir` path, invalid env var)

All normal results are printed to `stdout`; errors and low-stock warnings are printed to `stderr`.

---

## Commands Reference

### Supplier CRUD
| Command | Usage |
| :--- | :--- |
| `supplier add` | `supplier add --name "..." --email "..." --phone "..." --city "..."` |
| `supplier list` | `supplier list [--city Istanbul] [--name Textile]` |
| `supplier find` | `supplier find --id 1` |
| `supplier update` | `supplier update --id 1 [--name ...] [--email ...] [--phone ...] [--city ...]` |
| `supplier delete` | `supplier delete --id 1` *(blocked if linked products exist)* |

### Product CRUD & Search
| Command | Usage |
| :--- | :--- |
| `product add` | `product add --sku TS-01 --name "Cotton Tee" --category T-Shirt --size M --color Black --price 299.90 --stock 20 --reorder 5 --supplier 1` |
| `product list` | `product list` |
| `product find` | `product find --id 1` or `product find --sku TS-01` |
| `product update` | `product update --id 1 [--name ...] [--category ...] [--size ...] [--color ...] [--price ...] [--reorder ...] [--supplier ...]` |
| `product delete` | `product delete --id 1` *(blocked while stockQuantity > 0)* |
| `product search` | `product search [--name ...] [--category ...] [--size M] [--color Black] [--min-price 100] [--max-price 500] [--supplier 1] [--low-stock]` |
| `product categories` | `product categories` |

### Core Process: Stock Movements
| Command | Usage |
| :--- | :--- |
| `stock in` | `stock in --product 1 --qty 15 [--reason SUPPLIER_DELIVERY] [--note "..."]` |
| `stock out` | `stock out --product 1 --qty 5 [--reason SALE] [--note "..."]` |
| `stock history` | `stock history [--product 1]` |

**Business Rules:**
1. Stock movement quantity must be strictly positive (`quantity >= 1`).
2. **No negative stock:** `stock out` is rejected if requested quantity exceeds available stock.
3. **Low-stock warning:** After `stock out`, if `stockQuantity <= reorderLevel`, a warning is emitted to `stderr`.
4. **Referential integrity:** A supplier cannot be deleted while products reference it; a product cannot be deleted while `stockQuantity > 0`.

### Reports (Streams API) & Utility Commands
| Command | Usage |
| :--- | :--- |
| `report low-stock` | Products at or below reorder level, sorted by largest deficit first |
| `report valuation` | Total stock units and monetary value grouped by category + grand total |
| `report top-moved` | `report top-moved [--limit 5]` — products ranked by total `IN + OUT` volume |
| `report suppliers` | Product count, total units, and inventory value per supplier |
| `report export` | `report export --report low-stock --file exports/low-stock.csv` |
| `history` | Shows the last 20 session actions (backed by `ArrayDeque`) |
| `save` | Immediately saves all CSV files atomically |
| `help` | Lists all commands discovered via `@Command` reflection |
| `exit` / `quit` | Stops the background auto-save scheduler cleanly and saves all data |

---

## Example Session

```text
$ java -jar target/clothing-inventory.jar --data-dir ./data
Clothing Store Inventory & Stock MIS v1.0.0
Data dir: /path/to/data | Auto-save: every 60s | Type 'help' or 'exit'.
inventory> supplier add --name "Anadolu Tekstil" --email info@anadolu.com --phone 0212-555-0101 --city Istanbul
Supplier 1 added: Anadolu Tekstil (Istanbul).
inventory> product add --sku TS-101 --name "Oversize Cotton Tee" --category T-Shirt --size L --color Black --price 349.90 --stock 8 --reorder 5 --supplier 1
Product 1 added: [TS-101] Oversize Cotton Tee (L/Black) stock=8 price=349.90
inventory> stock out --product 1 --qty 4 --reason SALE --note "Store checkout"
Movement #2 recorded (OUT -4). New stock for [TS-101] Oversize Cotton Tee: 4
WARNING: Low stock for [TS-101] Oversize Cotton Tee (current: 4, reorder level: 5).
inventory> stock out --product 1 --qty 10 --reason SALE
Error: Insufficient stock for product #1 (Oversize Cotton Tee). Available: 4, requested: 10.
inventory> product search --category T-Shirt --color Black --low-stock
ID   SKU        NAME                   CATEGORY     SIZE  COLOR           PRICE  STOCK     MIN SUP
1    TS-101     Oversize Cotton Tee    T-Shirt      L     Black          349.90      4       5 1 !
inventory> report valuation
CATEGORY           SKUS   TOTAL UNITS     TOTAL VALUE
T-Shirt            1      4                   1399.60
Grand Total Inventory Value: 1399.60
inventory> report export --report low-stock --file exports/low-stock.csv
Report 'low-stock' exported to /path/to/exports/low-stock.csv
inventory> exit
Data saved. Goodbye!
```

---

## Data Structure Choices

| Data Structure | Where Used | Why Chosen |
| :--- | :--- | :--- |
| `ConcurrentHashMap<ID, T>` | `CsvRepository` | O(1) lookup, insert, and delete by ID with thread safety for background auto-save and concurrent operations. |
| `TreeMap<String, RegisteredCommand>` | `CommandRegistry` | Keeps CLI commands sorted alphabetically for clean `help` output and O(log n) lookup. |
| `TreeSet<String>` | `ProductRepository.findAllCategories()` | Automatically deduplicates clothing categories and keeps them sorted. |
| `ArrayDeque<String>` (`Deque`) | `InventoryService.recentActivity` | Bounded FIFO ring buffer of the last 20 actions — O(1) `pollFirst()` and `addLast()`. |
| `ArrayList<T>` (`List`) | Queries, CSV parsing, reports | Compact, ordered results for filtering, sorting, and iteration. |
| Java `record` | `Supplier`, `Product`, `StockMovement` | Immutable data carriers with automatic, bug-free `equals()`, `hashCode()`, and `toString()`. |
| `AtomicLong` / `AtomicBoolean` | Repositories & `AutoSaveScheduler` | Lock-free thread-safe ID generation and dirty/running flags. |

---

## Course Topic Mapping

- **Command line:** `CliConfig` (`--help`, `--version`, `--data-dir`, `INVENTORY_AUTO_SAVE_SECONDS`, exit codes `0`/`2`, `stdout`/`stderr`)
- **Git:** Shared repository with structured commits and `v1.0.0` tag
- **Maven:** `pom.xml` + Maven Wrapper (`./mvnw`), Java 25, runnable JAR via `maven-jar-plugin`
- **Data structures:** `ConcurrentHashMap`, `TreeMap`, `TreeSet`, `ArrayDeque`, `ArrayList`, Java `record`
- **Files:** `java.nio.file` + `try-with-resources`, CSV escaping/parsing, safe atomic save (`temp file + ATOMIC_MOVE`), CSV report export
- **Generics:** `Repository<T, ID>` interface and `CsvRepository<T, ID>` base class
- **Annotations:** `@Override` throughout, `@Command` (reflection-based command registration), `@NotBlank` & `@Range` (reflection-based `EntityValidator`)
- **Functional programming:** Lambdas, method references, `Comparator.comparing`, `Optional`
- **Testing:** 22 JUnit 5 tests (`InventoryServiceTest`, `ReportAndPersistenceTest`, `CliAndValidationTest`) including failure cases and concurrency
- **Streams:** 4 reports built with Streams API (`low-stock`, `valuation`, `top-moved`, `suppliers`)
- **Concurrency:** `AutoSaveScheduler` using `ScheduledExecutorService` with clean shutdown & JVM shutdown hook
- **Atomic variables:** `AtomicLong` ID sequences, `AtomicBoolean` dirty/running flags, `ConcurrentHashMap`

---

## Team Members & Responsibilities

| Member | Student ID | Responsibilities |
| :--- | :--- | :--- |
| Kübra Sevim | 32983223596 | Domain models (`Supplier`, `Product`, `StockMovement`), `@NotBlank`/`@Range` annotations, `EntityValidator`, `InventoryService` CRUD & business rules |
| Efe Tütüncü | 26677438700 | Generics (`Repository<T, ID>`, `CsvRepository`), `CsvUtil` atomic file persistence, `ReportService` (Streams & CSV export), `AutoSaveScheduler` |
| Arda Yıldırım | 10865869216 | CLI (`CliConfig`, `ArgParser`, `@Command`, `CommandRegistry`, `InventoryCommands`, `Main`), JUnit 5 test suite, `README.md` |
