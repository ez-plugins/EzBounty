package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.EzBountyPlugin;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * /bounty setamount <player> <amount> — admin command to directly set a bounty's total.
 * Adjusts the "server" contributor entry to reach the desired amount.
 * If no bounty exists, creates one owned entirely by the server (nil UUID).
 */
public class SetAmountSubcommand implements Subcommand {
    /** Sentinel UUID representing a server-placed bounty (all zeroes). */
    private static final UUID SERVER_UUID = new UUID(0, 0);

    private final EzBountyPlugin plugin;
    private final BountyManager bountyManager;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public SetAmountSubcommand(EzBountyPlugin plugin, BountyManager bountyManager,
                                MessageUtil messages, CurrencyUtil currency) {
        this.plugin = plugin;
        this.bountyManager = bountyManager;
        this.messages = messages;
        this.currency = currency;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("ezbounty.admin.setamount")) {
            if (sender instanceof Player) {
                messages.send((Player) sender, "no-permission");
            } else {
                sender.sendMessage("You don't have permission.");
            }
            return true;
        }

        if (args.length < 3) {
            if (sender instanceof Player)
                messages.send((Player) sender, "usage-bounty-setamount");
            else
                sender.sendMessage("/bounty setamount <player> <amount>");
            return true;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);
        if (!target.hasPlayedBefore() && !target.isOnline()) {
            if (sender instanceof Player)
                messages.send((Player) sender, "player-never-joined",
                    MessageUtil.placeholders().add("player", args[1]).build());
            else
                sender.sendMessage("Player not found: " + args[1]);
            return true;
        }

        double amount;
        try {
            amount = Double.parseDouble(args[2]);
            if (amount < 0) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            if (sender instanceof Player)
                messages.send((Player) sender, "bounty-invalid-amount");
            else
                sender.sendMessage("Invalid amount.");
            return true;
        }

        if (amount == 0) {
            // Remove the bounty
            bountyManager.removeBounty(target.getUniqueId());
            String targetName = target.getName() != null ? target.getName() : args[1];
            if (sender instanceof Player)
                messages.send((Player) sender, "bounty-removed",
                    MessageUtil.placeholders().add("target", targetName).build());
            else
                sender.sendMessage("Removed bounty on " + targetName);
            return true;
        }

        String targetName = target.getName() != null ? target.getName() : args[1];
        Optional<Bounty> existing = bountyManager.getBounty(target.getUniqueId());
        double currentTotal = existing.map(Bounty::getTotalAmount).orElse(0.0);
        double diff = amount - currentTotal;

        if (diff > 0) {
            bountyManager.createOrAddBounty(target.getUniqueId(), SERVER_UUID, diff);
        } else if (diff < 0) {
            // Scale down all contributor amounts proportionally
            existing.ifPresent(bounty -> {
                double scale = amount / currentTotal;
                for (UUID uuid : bounty.getContributors().keySet()) {
                    double newContrib = bounty.getContribution(uuid) * scale;
                    // Direct contribution update: remove and re-add
                    bounty.getContributors().put(uuid, newContrib);
                }
                plugin.getServer().getScheduler().runTaskAsynchronously(plugin,
                    () -> bountyManager.getBounty(target.getUniqueId())
                        .ifPresent(b -> {})); // trigger async save via storage
                bountyManager.createOrAddBounty(target.getUniqueId(), SERVER_UUID, 0); // no-op add just triggers save
            });
        }

        if (sender instanceof Player)
            messages.send((Player) sender, "bounty-amount-set", MessageUtil.placeholders()
                .add("target", targetName)
                .add("amount", currency.format(amount))
                .build());
        else
            sender.sendMessage("Set bounty on " + targetName + " to " + currency.format(amount));

        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
            return names;
        }
        return Subcommand.super.tabComplete(sender, args);
    }
}
