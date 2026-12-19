package edu.bim2005.inventory.repository;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Thread-safe generic repository storing entities in a {@link ConcurrentHashMap}
 * and persisting them to a CSV file with atomic temp-file replacement.
 */
public abstract class CsvRepository<T, ID> implements Repository<T, ID> {

    protected final ConcurrentHashMap<ID, T> store = new ConcurrentHashMap<>();
    protected final AtomicBoolean dirty = new AtomicBoolean(false);
    private final Path filePath;
    private final String header;

    protected CsvRepository(Path filePath, String header) {
        this.filePath = filePath;
        this.header = header;
    }

    protected abstract ID extractId(T entity);

    protected abstract String toCsvLine(T entity);

    protected abstract T fromCsvLine(String line);

    protected void afterLoad() {
        // Subclasses may update ID generators or secondary indexes after loading.
    }

    @Override
    public T save(T entity) {
        ID id = extractId(entity);
        store.put(id, entity);
        dirty.set(true);
        return entity;
    }

    @Override
    public Optional<T> findById(ID id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<T> findAll() {
        return new ArrayList<>(store.values());
    }

    @Override
    public boolean deleteById(ID id) {
        if (id == null) {
            return false;
        }
        boolean removed = store.remove(id) != null;
        if (removed) {
            dirty.set(true);
        }
        return removed;
    }

    @Override
    public boolean existsById(ID id) {
        return id != null && store.containsKey(id);
    }

    @Override
    public long count() {
        return store.size();
    }

    public boolean isDirty() {
        return dirty.get();
    }

    public Path getFilePath() {
        return filePath;
    }

    @Override
    public synchronized void saveAll() {
        List<String> lines = new ArrayList<>();
        lines.add(header);
        for (T entity : findAll()) {
            lines.add(toCsvLine(entity));
        }
        try {
            CsvUtil.writeLinesAtomically(filePath, lines);
            dirty.set(false);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to save data to " + filePath, e);
        }
    }

    @Override
    public synchronized void loadAll() {
        store.clear();
        if (!Files.exists(filePath)) {
            dirty.set(false);
            afterLoad();
            return;
        }

        try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    continue; // skip header
                }
                if (line.isBlank()) {
                    continue;
                }
                T entity = fromCsvLine(line);
                store.put(extractId(entity), entity);
            }
            dirty.set(false);
            afterLoad();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to load data from " + filePath, e);
        }
    }
}
