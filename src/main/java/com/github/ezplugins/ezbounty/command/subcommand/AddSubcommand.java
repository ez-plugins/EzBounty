package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.EzBountyPlugin;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Adds to an EXISTING bounty on a player.
 * Uses min-add-amount config key (not min-amount).
 * Does not apply the creation cooldown.
 */
public class AddSubcommand implements Subcommand {
    private final EzBountyPlugin plugin;
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public AddSubcommand(EzBountyPlugin plugin, BountyManager bountyManager, Economy economy,
                         MessageUtil messages, CurrencyUtil currency) {
        this.plugin = plugin;
        this.bountyManager = bountyManager;
        this.economy = economy;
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

        if (!player.hasPermission("ezbounty.create")) {
            messages.send(player, "no-permission");
            return true;
        }

        if (args.length < 3) {
            messages.send(player, "usage-bounty-add");
            return true;
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer target = Bukkit.getOfflinePlayer(args[1]);

        if (!target.hasPlayedBefore() && !target.isOnline()) {
            messages.send(player, "player-never-joined", MessageUtil.placeholders()
                .add("player", args[1])
                .build());
            return true;
        }

        // Must have an existing bounty to add to
        if (!bountyManager.hasBounty(target.getUniqueId())) {
            messages.send(player, "no-active-bounty", MessageUtil.placeholders()
                .add("target", target.getName() != null ? target.getName() : args[1])
                .build());
            return true;
        }

        double amount;
        try {
            amount = Double.parseDouble(args[2]);
        } catch (NumberFormatException e) {
            messages.send(player, "bounty-invalid-amount");
            return true;
        }

        double minAddAmount = plugin.getConfig().getDouble("bounty.min-add-amount", 50.0);
        if (amount < minAddAmount) {
            messages.send(player, "bounty-add-too-low", MessageUtil.placeholders()
                .add("min", currency.format(minAddAmount))
                .build());
            return true;
        }

        double maxTotal = plugin.getConfig().getDouble("bounty.max-total-per-player", -1);
        double currentTotal = bountyManager.getTotalBounty(target.getUniqueId());
        if (maxTotal > 0 && (currentTotal + amount) > maxTotal) {
            messages.send(player, "bounty-total-too-high", MessageUtil.placeholders()
                .add("max", currency.format(maxTotal))
                .build());
            return true;
        }

        if (!economy.has(player, amount)) {
            messages.send(player, "insufficient-funds", MessageUtil.placeholders()
                .add("amount", currency.format(amount))
                .build());
            return true;
        }

        economy.withdrawPlayer(player, amount);
        bountyManager.createOrAddBounty(target.getUniqueId(), player.getUniqueId(), amount);

        double newTotal = bountyManager.getTotalBounty(target.getUniqueId());
        messages.send(player, "bounty-added", MessageUtil.placeholders()
            .add("amount", currency.format(amount))
            .add("target", target.getName() != null ? target.getName() : args[1])
            .add("total", currency.format(newTotal))
            .build());

        if (plugin.getConfig().getBoolean("bounty.announce-create", true)) {
            String broadcast = messages.getMessage("bounty-added-broadcast", MessageUtil.placeholders()
                .add("player", player.getName())
                .add("amount", currency.format(amount))
                .add("target", target.getName() != null ? target.getName() : args[1])
                .add("total", currency.format(newTotal))
                .build());
            Bukkit.broadcastMessage(broadcast);
        }

        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            return names;
        }
        return Subcommand.super.tabComplete(sender, args);
    }
}
