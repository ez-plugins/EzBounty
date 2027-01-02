package com.github.ezplugins.ezbounty.storage;

import com.github.ezplugins.ezbounty.model.Bounty;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Interface for bounty data storage providers.
 *
 * <p>Operations are carried out in the order they are requested. A failed load completes the
 * future exceptionally rather than returning an empty result.</p>
 */
public interface StorageProvider {
    
    /**
     * Initialize the storage provider.
     * @return true if initialization was successful
     */
    boolean init();
    
    /**
     * Close the storage provider and cleanup resources.
     */
    void close();
    
    /**
     * Load all bounties from storage.
     * @return CompletableFuture with collection of bounties
     */
    CompletableFuture<Collection<Bounty>> loadBounties();
    
    /**
     * Save a bounty to storage.
     * @param bounty The bounty to save
     * @return CompletableFuture that completes when save is done
     */
    CompletableFuture<Void> saveBounty(Bounty bounty);
    
    /**
     * Remove a bounty from storage.
     * @param targetUuid The UUID of the bounty target
     * @return CompletableFuture that completes when removal is done
     */
    CompletableFuture<Void> removeBounty(UUID targetUuid);
    
    /**
     * Save all bounties to storage.
     * @param bounties Collection of bounties to save
     * @return CompletableFuture that completes when save is done
     */
    CompletableFuture<Void> saveAll(Collection<Bounty> bounties);

    /**
     * Load total paid out amounts per player (killer) from storage.
     * @return CompletableFuture with map of player UUID -> total paid out
     */
    CompletableFuture<java.util.Map<java.util.UUID, Double>> loadPaidOuts();

    /**
     * Save total paid out amounts per player (killer) to storage.
     * @param paidOuts map of player UUID -> total paid out
     * @return CompletableFuture that completes when save is done
     */
    CompletableFuture<Void> savePaidOuts(java.util.Map<java.util.UUID, Double> paidOuts);

    /**
     * Load detailed payout history per player (killer) from storage.
     * @return CompletableFuture with map of player UUID -> list of payout records
     */
    CompletableFuture<java.util.Map<java.util.UUID, java.util.List<com.github.ezplugins.ezbounty.model.PayoutRecord>>> loadPayoutHistory();

    /**
     * Save detailed payout history per player (killer) to storage.
     * @param history map of player UUID -> list of payout records
     * @return CompletableFuture that completes when save is done
     */
    CompletableFuture<Void> savePayoutHistory(java.util.Map<java.util.UUID, java.util.List<com.github.ezplugins.ezbounty.model.PayoutRecord>> history);

    /**
     * Load per-player placement stats from storage.
     * Returns a map of UUID -> long[2] where [0] = bountiesPlaced, [1] = totalSpentBits (Double.longBitsToDouble).
     */
    CompletableFuture<java.util.Map<java.util.UUID, long[]>> loadPlayerStats();

    /**
     * Save per-player placement stats to storage.
     * @param stats map of UUID -> long[2] where [0] = bountiesPlaced, [1] = totalSpentBits
     */
    CompletableFuture<Void> savePlayerStats(java.util.Map<java.util.UUID, long[]> stats);

    /**
     * Store one new payout without rewriting the earlier ones.
     *
     * @param player   the killer who was paid
     * @param record   the new history entry
     * @param newTotal the killer's total including this payout
     */
    CompletableFuture<Void> addPayout(java.util.UUID player,
        com.github.ezplugins.ezbounty.model.PayoutRecord record, double newTotal);
}
