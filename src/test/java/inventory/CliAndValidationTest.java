package edu.bim2005.inventory;

import edu.bim2005.inventory.cli.ArgParser;
import edu.bim2005.inventory.cli.CliConfig;
import edu.bim2005.inventory.cli.CommandRegistry;
import edu.bim2005.inventory.cli.InventoryCommands;
import edu.bim2005.inventory.model.Product;
import edu.bim2005.inventory.model.Supplier;
import edu.bim2005.inventory.repository.ProductRepository;
import edu.bim2005.inventory.repository.StockMovementRepository;
import edu.bim2005.inventory.repository.SupplierRepository;
import edu.bim2005.inventory.service.InventoryService;
import edu.bim2005.inventory.service.ReportService;
import edu.bim2005.inventory.validation.EntityValidator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CliAndValidationTest {

    @TempDir
    Path tempDir;

    @Test
    void validatorRejectsBlankAnnotationField() {
        Supplier invalid = new Supplier(1L, "   ", "mail@test.com", "123", "Ankara");
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                EntityValidator.validate(invalid));
        assertTrue(ex.getMessage().contains("name"));
    }

    @Test
    void validatorRejectsOutOfRangeNumericField() {
        Product invalid = new Product(1L, "TS-1", "Tee", "T-Shirt", "M", "Black", -50.0, 10, 2, 1L);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                EntityValidator.validate(invalid));
        assertTrue(ex.getMessage().contains("unitPrice"));
    }

    @Test
    void argParserTokenizesQuotedStringsAndRejectsUnclosedQuote() {
        List<String> tokens = ArgParser.tokenize("product add --name \"Linen Summer Shirt\" --price 499.90");
        assertEquals(List.of("product", "add", "--name", "Linen Summer Shirt", "--price", "499.90"), tokens);

        assertThrows(IllegalArgumentException.class, () ->
                ArgParser.tokenize("product add --name \"Unclosed"));
    }

    @Test
    void cliConfigParsesFlagsAndRejectsUnknownOption() {
        CliConfig cfg = CliConfig.parse(new String[]{"--data-dir", "./custom-data", "--version"});
        assertEquals(Path.of("./custom-data"), cfg.dataDir());
        assertTrue(cfg.showVersion());
        assertFalse(cfg.showHelp());

        assertThrows(IllegalArgumentException.class, () ->
                CliConfig.parse(new String[]{"--unknown-flag"}));
        assertThrows(IllegalArgumentException.class, () ->
                CliConfig.parse(new String[]{"--data-dir"}));
    }

    @Test
    void commandRegistryDiscoversAnnotatedCommandsAndDispatches() {
        SupplierRepository sRepo = new SupplierRepository(tempDir.resolve("s.csv"));
        ProductRepository pRepo = new ProductRepository(tempDir.resolve("p.csv"));
        StockMovementRepository mRepo = new StockMovementRepository(tempDir.resolve("m.csv"));
        InventoryService service = new InventoryService(sRepo, pRepo, mRepo);
        ReportService reports = new ReportService(pRepo, sRepo, mRepo);

        CommandRegistry registry = new CommandRegistry();
        registry.register(new InventoryCommands(service, reports, registry));

        assertTrue(registry.listCommands().size() >= 15);
        assertTrue(registry.dispatch(ArgParser.tokenize(
                "supplier add --name \"Demo Textile\" --email demo@test.com --phone 0212 --city Istanbul")));
        assertEquals(1, service.listSuppliers().size());
        assertFalse(registry.dispatch(ArgParser.tokenize("nonexistent command")));
    }
}
