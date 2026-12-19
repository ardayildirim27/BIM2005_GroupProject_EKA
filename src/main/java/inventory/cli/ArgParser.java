package edu.bim2005.inventory.cli;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tokenizes terminal input (supporting double-quoted values) and parses {@code --flag value} options.
 */
public final class ArgParser {

    private ArgParser() {
    }

    public static List<String> tokenize(String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean escaping = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (escaping) {
                current.append(c);
                escaping = false;
            } else if (c == '\\') {
                escaping = true;
            } else if (c == '"') {
                inQuotes = !inQuotes;
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (!current.isEmpty()) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }

        if (inQuotes) {
            throw new IllegalArgumentException("Unclosed quotation mark in command.");
        }
        if (!current.isEmpty()) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    public static Map<String, String> parseOptions(List<String> args) {
        Map<String, String> options = new LinkedHashMap<>();
        for (int i = 0; i < args.size(); i++) {
            String token = args.get(i);
            if (!token.startsWith("--")) {
                throw new IllegalArgumentException("Unexpected argument '" + token + "'. Expected --option.");
            }
            String key = token.substring(2).toLowerCase();
            if (key.isBlank()) {
                throw new IllegalArgumentException("Invalid empty option '--'.");
            }
            if (i + 1 < args.size() && !args.get(i + 1).startsWith("--")) {
                options.put(key, args.get(++i));
            } else {
                options.put(key, "true");
            }
        }
        return options;
    }

    public static String requireString(Map<String, String> options, String key) {
        String value = options.get(key);
        if (value == null || value.isBlank() || "true".equals(value)) {
            throw new IllegalArgumentException("Missing required option: --" + key + " <value>");
        }
        return value.trim();
    }

    public static long requireLong(Map<String, String> options, String key) {
        String raw = requireString(options, key);
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Option --" + key + " must be a whole number, got: " + raw);
        }
    }

    public static int requireInt(Map<String, String> options, String key) {
        String raw = requireString(options, key);
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Option --" + key + " must be an integer, got: " + raw);
        }
    }

    public static double requireDouble(Map<String, String> options, String key) {
        String raw = requireString(options, key);
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Option --" + key + " must be a number, got: " + raw);
        }
    }

    public static Long optionalLong(Map<String, String> options, String key) {
        String raw = options.get(key);
        if (raw == null) {
            return null;
        }
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Option --" + key + " must be a whole number, got: " + raw);
        }
    }

    public static Integer optionalInt(Map<String, String> options, String key) {
        String raw = options.get(key);
        if (raw == null) {
            return null;
        }
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Option --" + key + " must be an integer, got: " + raw);
        }
    }

    public static Double optionalDouble(Map<String, String> options, String key) {
        String raw = options.get(key);
        if (raw == null) {
            return null;
        }
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Option --" + key + " must be a number, got: " + raw);
        }
    }
}
