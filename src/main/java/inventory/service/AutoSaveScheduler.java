package edu.bim2005.inventory.service;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Background auto-save task powered by {@link ScheduledExecutorService}.
 * Runs periodically and flushes dirty repositories to disk.
 */
public class AutoSaveScheduler implements AutoCloseable {

    private final InventoryService inventoryService;
    private final long intervalSeconds;
    private final ScheduledExecutorService executor;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public AutoSaveScheduler(InventoryService inventoryService, long intervalSeconds) {
        this.inventoryService = inventoryService;
        this.intervalSeconds = Math.max(1L, intervalSeconds);
        this.executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "inventory-auto-save");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void start() {
        if (running.compareAndSet(false, true)) {
            executor.scheduleAtFixedRate(this::runSaveCycle, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
        }
    }

    private void runSaveCycle() {
        try {
            inventoryService.saveIfDirty();
        } catch (Exception e) {
            System.err.println("Auto-save error: " + e.getMessage());
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    @Override
    public void close() {
        if (running.compareAndSet(true, false)) {
            executor.shutdown();
            try {
                if (!executor.awaitTermination(3, TimeUnit.SECONDS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }
            // Final flush on clean shutdown.
            inventoryService.saveAll();
        }
    }
}
