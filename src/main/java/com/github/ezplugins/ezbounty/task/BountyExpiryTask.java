package com.github.ezplugins.ezbounty.task;

import com.github.ezplugins.ezbounty.EzBountyPlugin;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.List;
import java.util.Map;

/**
 * Periodic task that checks for expired bounties, refunds contributors, and broadcasts expiry.
 *
 * <p>Implements {@link Runnable} (not {@link org.bukkit.scheduler.BukkitRunnable BukkitRunnable})
 * so it can be scheduled via {@link com.github.ezplugins.ezbounty.util.SchedulerCompat SchedulerCompat}
 * on both standard Bukkit/Paper servers and Folia.</p>
 */
public class BountyExpiryTask implements Runnable {
    private final EzBountyPlugin plugin;
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public BountyExpiryTask(EzBountyPlugin plugin, BountyManager bountyManager,
                             Economy economy, MessageUtil messages, CurrencyUtil currency) {
        this.plugin = plugin;
        this.bountyManager = bountyManager;
        this.economy = economy;
        this.messages = messages;
        this.currency = currency;
    }

    @Override
    public void run() {
        List<Bounty> expired = bountyManager.processExpiredBounties();

        for (Bounty bounty : expired) {
            // Refund every contributor's stake
            for (Map.Entry<java.util.UUID, Double> contrib : bounty.getContributorsSnapshot().entrySet()) {
                economy.depositPlayer(Bukkit.getOfflinePlayer(contrib.getKey()), contrib.getValue());
            }

            OfflinePlayer target = Bukkit.getOfflinePlayer(bounty.getTargetUuid());
            String targetName = target.getName() != null
                ? target.getName()
                : bounty.getTargetUuid().toString().substring(0, 8);

            String broadcast = messages.getMessage("bounty-expired-broadcast",
                MessageUtil.placeholders().add("target", targetName).build());
            Bukkit.broadcastMessage(broadcast);
        }
    }
}

