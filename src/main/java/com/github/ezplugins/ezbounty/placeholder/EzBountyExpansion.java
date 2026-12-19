package com.github.ezplugins.ezbounty.placeholder;

import com.github.ezplugins.ezbounty.EzBountyPlugin;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * PlaceholderAPI expansion for EzBounty.
 *
 * Supported placeholders:
 *   %ezbounty_active_count%            - number of active bounties
 *   %ezbounty_top_<n>_name%            - name of the n-th top earner
 *   %ezbounty_top_<n>_amount%          - amount earned by n-th top earner
 *   %ezbounty_target_bounty_<player>%  - current bounty on <player>
 *   %ezbounty_stats_earned_<player>%   - total amount earned by <player>
 */
public class EzBountyExpansion extends PlaceholderExpansion {
    private final EzBountyPlugin plugin;
    private final BountyManager bountyManager;
    private final CurrencyUtil currency;

    public EzBountyExpansion(EzBountyPlugin plugin, BountyManager bountyManager, CurrencyUtil currency) {
        this.plugin = plugin;
        this.bountyManager = bountyManager;
        this.currency = currency;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "ezbounty";
    }

    @Override
    public @NotNull String getAuthor() {
        return "SkyBlockExp";
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, @NotNull String params) {
        if (params.equals("active_count")) {
            return String.valueOf(bountyManager.getAllBounties().size());
        }

        // %ezbounty_top_<n>_name% or %ezbounty_top_<n>_amount%
        if (params.startsWith("top_")) {
            String rest = params.substring(4); // e.g. "1_name" or "3_amount"
            int underscoreIdx = rest.indexOf('_');
            if (underscoreIdx > 0) {
                String rankStr = rest.substring(0, underscoreIdx);
                String field = rest.substring(underscoreIdx + 1);
                try {
                    int rank = Integer.parseInt(rankStr);
                    List<Map.Entry<UUID, Double>> top = bountyManager.getTopPaidOuts(rank);
                    if (top.size() < rank) return "N/A";
                    Map.Entry<UUID, Double> entry = top.get(rank - 1);
                    if (field.equals("name")) {
                        OfflinePlayer op = Bukkit.getOfflinePlayer(entry.getKey());
                        return op.getName() != null ? op.getName() : "Unknown";
                    } else if (field.equals("amount")) {
                        return currency.format(entry.getValue());
                    }
                } catch (NumberFormatException ignored) {}
            }
        }

        // %ezbounty_target_bounty_<player>%
        if (params.startsWith("target_bounty_")) {
            String playerName = params.substring("target_bounty_".length());
            @SuppressWarnings("deprecation")
            OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
            double amount = bountyManager.getTotalBounty(target.getUniqueId());
            return currency.format(amount);
        }

        // %ezbounty_stats_earned_<player>%
        if (params.startsWith("stats_earned_")) {
            String playerName = params.substring("stats_earned_".length());
            @SuppressWarnings("deprecation")
            OfflinePlayer target = Bukkit.getOfflinePlayer(playerName);
            return currency.format(bountyManager.getTotalPaidOut(target.getUniqueId()));
        }

        return null;
    }
}
