package com.github.ezplugins.ezbounty.task;

import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.service.BountyService;
import org.bukkit.Bukkit;

/**
 * Periodic task that refunds expired bounties and bounties on banned players.
 *
 * <p>It always runs, so that enabling expiry with {@code /bounty reload} needs no restart, and so
 * that a ban issued while the target is offline is noticed.</p>
 *
 * <p>Implements {@link Runnable} (not {@link org.bukkit.scheduler.BukkitRunnable BukkitRunnable})
 * so it can be scheduled via {@link com.github.ezplugins.ezbounty.util.SchedulerCompat SchedulerCompat}
 * on both standard Bukkit/Paper servers and Folia.</p>
 */
public class BountyExpiryTask implements Runnable {
    private final BountyConfig config;
    private final BountyManager bountyManager;
    private final BountyService service;

    public BountyExpiryTask(BountyConfig config, BountyManager bountyManager, BountyService service) {
        this.config = config;
        this.bountyManager = bountyManager;
        this.service = service;
    }

    @Override
    public void run() {
        bountyManager.getExpiredBounties().forEach(service::expire);

        if (config.refundOnBan()) {
            for (Bounty bounty : bountyManager.getAllBounties()) {
                if (Bukkit.getOfflinePlayer(bounty.getTargetUuid()).isBanned()) {
                    service.refund(bounty.getTargetUuid(), "bounty-refunded-ban");
                }
            }
        }
    }
}
