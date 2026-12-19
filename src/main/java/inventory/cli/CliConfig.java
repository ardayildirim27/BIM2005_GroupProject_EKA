package edu.bim2005.inventory.cli;

import java.nio.file.Path;

/**
 * Startup configuration parsed from command-line arguments and environment variables.
 */
public record CliConfig(
        Path dataDir,
        long autoSaveSeconds,
        boolean showHelp,
        boolean showVersion
) {
    public static final String VERSION = "1.0.0";
    public static final String ENV_AUTO_SAVE_SECONDS = "INVENTORY_AUTO_SAVE_SECONDS";
    public static final long DEFAULT_AUTO_SAVE_SECONDS = 60L;
    public static final Path DEFAULT_DATA_DIR = Path.of("data");

    public static CliConfig parse(String[] args) {
        Path dataDir = DEFAULT_DATA_DIR;
        boolean showHelp = false;
        boolean showVersion = false;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            switch (arg) {
                case "--help", "-h" -> showHelp = true;
                case "--version", "-v" -> showVersion = true;
                case "--data-dir" -> {
                    if (i + 1 >= args.length || args[i + 1].isBlank()) {
                        throw new IllegalArgumentException("Missing directory path after --data-dir.");
                    }
                    dataDir = Path.of(args[++i]);
                }
                default -> {
                    if (arg.startsWith("--data-dir=")) {
                        String val = arg.substring("--data-dir=".length());
                        if (val.isBlank()) {
                            throw new IllegalArgumentException("Missing directory path in --data-dir=...");
                        }
                        dataDir = Path.of(val);
                    } else {
                        throw new IllegalArgumentException("Unknown option: " + arg);
                    }
                }
            }
        }

        long autoSaveSeconds = readAutoSaveSecondsFromEnv();
        return new CliConfig(dataDir, autoSaveSeconds, showHelp, showVersion);
    }

    private static long readAutoSaveSecondsFromEnv() {
        String env = System.getenv(ENV_AUTO_SAVE_SECONDS);
        if (env == null || env.isBlank()) {
            return DEFAULT_AUTO_SAVE_SECONDS;
        }
        try {
            long parsed = Long.parseLong(env.trim());
            if (parsed <= 0) {
                throw new IllegalArgumentException(
                        ENV_AUTO_SAVE_SECONDS + " must be a positive integer, got: " + env);
            }
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "Invalid " + ENV_AUTO_SAVE_SECONDS + " value '" + env + "'. Must be a positive integer.");
        }
    }

    public static String usageText() {
        return """
                Clothing Store Inventory & Stock MIS (v%s)
                Usage:
                  java -jar target/clothing-inventory.jar [options]

                Options:
                  --data-dir <path>   Directory for CSV data files (default: ./data)
                  --version, -v       Show version information and exit
                  --help, -h          Show this help message and exit

                Environment variables:
                  %s   Auto-save interval in seconds (default: %d)
                """.formatted(VERSION, ENV_AUTO_SAVE_SECONDS, DEFAULT_AUTO_SAVE_SECONDS);
    }
}
