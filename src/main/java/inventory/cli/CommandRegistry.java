package edu.bim2005.inventory.cli;

import edu.bim2005.inventory.annotation.Command;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Discovers methods annotated with {@link Command} via reflection and routes terminal input to them.
 */
public class CommandRegistry {

    public record RegisteredCommand(String name, String description, String usage, Object target, Method method) {
    }

    private final Map<String, RegisteredCommand> commands = new TreeMap<>();

    public void register(Object handler) {
        for (Method method : handler.getClass().getDeclaredMethods()) {
            if (method.isAnnotationPresent(Command.class)) {
                Command meta = method.getAnnotation(Command.class);
                if (method.getParameterCount() != 1 || method.getParameterTypes()[0] != List.class) {
                    throw new IllegalStateException(
                            "@Command method " + method.getName() + " must accept a single List<String> parameter.");
                }
                commands.put(meta.name().toLowerCase(),
                        new RegisteredCommand(meta.name(), meta.description(), meta.usage(), handler, method));
            }
        }
    }

    /**
     * Dispatches a tokenized command line. Supports both two-word commands (e.g. {@code product add})
     * and single-word commands (e.g. {@code help}).
     */
    public boolean dispatch(List<String> tokens) {
        if (tokens.isEmpty()) {
            return true;
        }

        String twoWord = tokens.size() >= 2 ? (tokens.get(0) + " " + tokens.get(1)).toLowerCase() : null;
        RegisteredCommand matched = twoWord != null ? commands.get(twoWord) : null;
        int argsStart = 2;

        if (matched == null) {
            matched = commands.get(tokens.get(0).toLowerCase());
            argsStart = 1;
        }

        if (matched == null) {
            System.err.println("Unknown command: " + String.join(" ", tokens)
                    + ". Type 'help' to see available commands.");
            return false;
        }

        List<String> args = tokens.subList(argsStart, tokens.size());
        try {
            Object result = matched.method().invoke(matched.target(), args);
            if (result instanceof Boolean b) {
                return b;
            }
            return true;
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            System.err.println("Error: " + (cause != null ? cause.getMessage() : e.getMessage()));
            return false;
        } catch (IllegalAccessException e) {
            System.err.println("Internal error executing command: " + e.getMessage());
            return false;
        }
    }

    public List<RegisteredCommand> listCommands() {
        return commands.values().stream()
                .sorted(Comparator.comparing(RegisteredCommand::name))
                .toList();
    }
}
