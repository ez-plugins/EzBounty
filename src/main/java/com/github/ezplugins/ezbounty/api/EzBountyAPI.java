package com.github.ezplugins.ezbounty.api;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Public API for EzBounty.
 * Retrieve via Bukkit.getServicesManager().load(EzBountyAPI.class).
 */
public class EzBountyAPI {
    private final BountyManager bountyManager;

    public EzBountyAPI(BountyManager bountyManager) {
        this.bountyManager = bountyManager;
    }

    /** Get the active bounty on a player, if any. */
    public Optional<Bounty> getBounty(UUID targetUuid) {
        return bountyManager.getBounty(targetUuid);
    }

    /** Check if a player has an active bounty. */
    public boolean hasBounty(UUID targetUuid) {
        return bountyManager.hasBounty(targetUuid);
    }

    /** Get the total bounty amount on a player. */
    public double getTotalBounty(UUID targetUuid) {
        return bountyManager.getTotalBounty(targetUuid);
    }

    /** Get all active bounties. */
    public Collection<Bounty> getAllBounties() {
        return bountyManager.getAllBounties();
    }

    /** Remove a bounty by target UUID. Returns a future completing with true if the bounty existed. */
    public CompletableFuture<Boolean> removeBounty(UUID targetUuid) {
        return bountyManager.removeBounty(targetUuid);
    }

    /** Get total amount earned (from bounty claims) by a player. */
    public double getTotalEarned(UUID playerUuid) {
        return bountyManager.getTotalPaidOut(playerUuid);
    }

    /** Get total amount spent placing bounties by a player. */
    public double getTotalSpent(UUID playerUuid) {
        return bountyManager.getTotalSpent(playerUuid);
    }

    /** Get the number of bounties a player has placed. */
    public int getBountiesPlaced(UUID playerUuid) {
        return bountyManager.getBountiesPlaced(playerUuid);
    }
}
