package edu.bim2005.inventory;

import edu.bim2005.inventory.cli.ArgParser;
import edu.bim2005.inventory.cli.CliConfig;
import edu.bim2005.inventory.cli.CommandRegistry;
import edu.bim2005.inventory.cli.InventoryCommands;
import edu.bim2005.inventory.repository.ProductRepository;
import edu.bim2005.inventory.repository.StockMovementRepository;
import edu.bim2005.inventory.repository.SupplierRepository;
import edu.bim2005.inventory.service.AutoSaveScheduler;
import edu.bim2005.inventory.service.InventoryService;
import edu.bim2005.inventory.service.ReportService;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;

/**
 * Application entry point for the Clothing Store Inventory & Stock MIS.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        CliConfig config;
        try {
            config = CliConfig.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("Error: " + e.getMessage());
            System.err.println("Use --help to see valid options.");
            System.exit(2);
            return;
        }

        if (config.showHelp()) {
            System.out.print(CliConfig.usageText());
            System.exit(0);
            return;
        }

        if (config.showVersion()) {
            System.out.println("clothing-inventory " + CliConfig.VERSION);
            System.exit(0);
            return;
        }

        Path dataDir = config.dataDir();
        SupplierRepository supplierRepo = new SupplierRepository(dataDir.resolve("suppliers.csv"));
        ProductRepository productRepo = new ProductRepository(dataDir.resolve("products.csv"));
        StockMovementRepository movementRepo = new StockMovementRepository(dataDir.resolve("movements.csv"));

        InventoryService inventoryService = new InventoryService(supplierRepo, productRepo, movementRepo);
        ReportService reportService = new ReportService(productRepo, supplierRepo, movementRepo);

        try {
            inventoryService.loadAll();
        } catch (Exception e) {
            System.err.println("Error loading data from " + dataDir + ": " + e.getMessage());
            System.exit(1);
            return;
        }

        CommandRegistry registry = new CommandRegistry();
        InventoryCommands commands = new InventoryCommands(inventoryService, reportService, registry);
        registry.register(commands);

        AutoSaveScheduler autoSave = new AutoSaveScheduler(inventoryService, config.autoSaveSeconds());
        autoSave.start();
        Runtime.getRuntime().addShutdownHook(new Thread(autoSave::close, "shutdown-hook-save"));

        System.out.println("Clothing Store Inventory & Stock MIS v" + CliConfig.VERSION);
        System.out.println("Data dir: " + dataDir.toAbsolutePath()
                + " | Auto-save: every " + config.autoSaveSeconds() + "s"
                + " | Type 'help' or 'exit'.");

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            while (true) {
                System.out.print("inventory> ");
                System.out.flush();
                String line = reader.readLine();
                if (line == null) {
                    break; // EOF
                }
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (trimmed.equalsIgnoreCase("exit") || trimmed.equalsIgnoreCase("quit")) {
                    break;
                }
                try {
                    List<String> tokens = ArgParser.tokenize(trimmed);
                    registry.dispatch(tokens);
                } catch (IllegalArgumentException e) {
                    System.err.println("Error: " + e.getMessage());
                } catch (Exception e) {
                    System.err.println("Unexpected error: " + e.getMessage());
                }
            }
        } catch (IOException e) {
            System.err.println("Input error: " + e.getMessage());
        } finally {
            autoSave.close();
        }

        System.out.println("Data saved. Goodbye!");
    }
}
