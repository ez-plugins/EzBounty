package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.UUID;

public class ListSubcommand implements Subcommand {
    private final BountyManager bountyManager;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public ListSubcommand(BountyManager bountyManager, MessageUtil messages, CurrencyUtil currency) {
        this.bountyManager = bountyManager;
        this.messages = messages;
        this.currency = currency;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("ezbounty.use")) {
            messages.send(player, "no-permission");
            return true;
        }

        Collection<Bounty> bounties = bountyManager.getAllBounties();

        if (bounties.isEmpty()) {
            messages.send(player, "no-bounties");
            return true;
        }

        player.sendMessage(messages.getMessage("bounty-list-header"));
        for (Bounty bounty : bounties) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(bounty.getTargetUuid());
            String contributor;
            if (bounty.getContributorCount() == 1) {
                UUID singleUuid = bounty.getContributors().keySet().iterator().next();
                OfflinePlayer cp = Bukkit.getOfflinePlayer(singleUuid);
                contributor = cp.getName() != null ? cp.getName() : "Unknown";
            } else {
                contributor = bounty.getContributorCount() + " contributors";
            }
            String entry = messages.getMessage("bounty-list-entry", MessageUtil.placeholders()
                .add("target", target.getName() != null ? target.getName() : "Unknown")
                .add("amount", currency.format(bounty.getTotalAmount()))
                .add("player", contributor)
                .build());
            player.sendMessage(entry);
        }
        player.sendMessage(messages.getMessage("bounty-list-footer"));

        return true;
    }
}
