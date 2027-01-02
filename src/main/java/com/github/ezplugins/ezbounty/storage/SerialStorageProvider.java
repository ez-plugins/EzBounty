package com.github.ezplugins.ezbounty.storage;

import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.model.PayoutRecord;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Base class that runs every read and write on one thread, in the order they were requested.
 *
 * <p>Arguments are copied on the calling thread, so the caller may keep changing its own
 * collections. Subclasses implement the {@code do...} methods and never need to synchronise.</p>
 */
abstract class SerialStorageProvider implements StorageProvider {

    private static final long SHUTDOWN_TIMEOUT_SECONDS = 30;

    private final Logger logger;
    private final ExecutorService executor;

    SerialStorageProvider(Logger logger) {
        this.logger = logger;
        this.executor = Executors.newSingleThreadExecutor(runnable -> new Thread(runnable, "EzBounty-Storage"));
    }

    /** A write to run on the storage thread. */
    interface Write {
        void run() throws Exception;
    }

    // ── subclass operations, all called on the storage thread ──────────────

    abstract Collection<Bounty> doLoadBounties() throws Exception;

    abstract void doSaveBounty(Bounty bounty) throws Exception;

    abstract void doRemoveBounty(UUID targetUuid) throws Exception;

    abstract void doSaveAll(Collection<Bounty> bounties) throws Exception;

    abstract Map<UUID, Double> doLoadPaidOuts() throws Exception;

    abstract void doSavePaidOuts(Map<UUID, Double> paidOuts) throws Exception;

    abstract Map<UUID, List<PayoutRecord>> doLoadPayoutHistory() throws Exception;

    abstract void doSavePayoutHistory(Map<UUID, List<PayoutRecord>> history) throws Exception;

    abstract void doAddPayout(UUID player, PayoutRecord record, double newTotal) throws Exception;

    abstract Map<UUID, long[]> doLoadPlayerStats() throws Exception;

    abstract void doSavePlayerStats(Map<UUID, long[]> stats) throws Exception;

    /** Releases connections or files, after the last write has finished. */
    abstract void release();

    // ── StorageProvider ─────────────────────────────────────────────────────

    @Override
    public final CompletableFuture<Collection<Bounty>> loadBounties() {
        return read(this::doLoadBounties);
    }

    @Override
    public final CompletableFuture<Void> saveBounty(Bounty bounty) {
        Bounty copy = bounty.copy();
        return write("save bounty " + copy.getTargetUuid(), () -> doSaveBounty(copy));
    }

    @Override
    public final CompletableFuture<Void> removeBounty(UUID targetUuid) {
        return write("remove bounty " + targetUuid, () -> doRemoveBounty(targetUuid));
    }

    @Override
    public final CompletableFuture<Void> saveAll(Collection<Bounty> bounties) {
        List<Bounty> copies = new ArrayList<>(bounties.size());
        bounties.forEach(bounty -> copies.add(bounty.copy()));
        return write("save all bounties", () -> doSaveAll(copies));
    }

    @Override
    public final CompletableFuture<Map<UUID, Double>> loadPaidOuts() {
        return read(this::doLoadPaidOuts);
    }

    @Override
    public final CompletableFuture<Void> savePaidOuts(Map<UUID, Double> paidOuts) {
        Map<UUID, Double> copy = new HashMap<>(paidOuts);
        return write("save payout totals", () -> doSavePaidOuts(copy));
    }

    @Override
    public final CompletableFuture<Map<UUID, List<PayoutRecord>>> loadPayoutHistory() {
        return read(this::doLoadPayoutHistory);
    }

    @Override
    public final CompletableFuture<Void> savePayoutHistory(Map<UUID, List<PayoutRecord>> history) {
        Map<UUID, List<PayoutRecord>> copy = new HashMap<>();
        history.forEach((player, records) -> copy.put(player, new ArrayList<>(records)));
        return write("save payout history", () -> doSavePayoutHistory(copy));
    }

    @Override
    public final CompletableFuture<Void> addPayout(UUID player, PayoutRecord record, double newTotal) {
        return write("save payout to " + player, () -> doAddPayout(player, record, newTotal));
    }

    @Override
    public final CompletableFuture<Map<UUID, long[]>> loadPlayerStats() {
        return read(this::doLoadPlayerStats);
    }

    @Override
    public final CompletableFuture<Void> savePlayerStats(Map<UUID, long[]> stats) {
        Map<UUID, long[]> copy = new HashMap<>();
        stats.forEach((player, values) -> copy.put(player, values.clone()));
        return write("save player stats", () -> doSavePlayerStats(copy));
    }

    @Override
    public final void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                logger.severe("Timed out waiting for pending storage writes");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        release();
    }

    // ── helpers ─────────────────────────────────────────────────────────────

    /** Failures complete the future exceptionally: a failed load must never look like "no data". */
    private <T> CompletableFuture<T> read(Callable<T> action) {
        CompletableFuture<T> result = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    result.complete(action.call());
                } catch (Exception e) {
                    result.completeExceptionally(e);
                }
            });
        } catch (RejectedExecutionException e) {
            result.completeExceptionally(e);
        }
        return result;
    }

    private CompletableFuture<Void> write(String what, Write action) {
        CompletableFuture<Void> result = read(() -> {
            action.run();
            return null;
        });
        result.whenComplete((ignored, error) -> {
            if (error != null) {
                logger.log(Level.SEVERE, "Failed to " + what, error);
            }
        });
        return result;
    }
}
