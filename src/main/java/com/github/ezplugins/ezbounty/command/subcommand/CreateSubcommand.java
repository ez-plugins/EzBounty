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

public class CreateSubcommand implements Subcommand {
    private final EzBountyPlugin plugin;
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final com.github.ezplugins.ezbounty.gui.CreateBountyGUI createGui;

    public CreateSubcommand(EzBountyPlugin plugin, BountyManager bountyManager, Economy economy,
                            MessageUtil messages, CurrencyUtil currency, com.github.ezplugins.ezbounty.gui.CreateBountyGUI createGui) {
        this.plugin = plugin;
        this.bountyManager = bountyManager;
        this.economy = economy;
        this.messages = messages;
        this.currency = currency;
        this.createGui = createGui;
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

        // Check world blacklist for the creator
        java.util.List<String> blacklistedWorlds = plugin.getConfig().getStringList("bounty.blacklisted-worlds");
        if (!blacklistedWorlds.isEmpty() && blacklistedWorlds.contains(player.getWorld().getName())) {
            messages.send(player, "bounty-world-blacklisted");
            return true;
        }

        // If no extra args (only 'create'), open GUI
        if (args.length == 1) {
            if (!player.hasPermission("ezbounty.create")) {
                messages.send(player, "no-permission");
                return true;
            }
            if (createGui != null) {
                createGui.open(player);
                return true;
            }
            messages.send(player, "usage-bounty-create");
            return true;
        }

        if (args.length < 3) {
            messages.send(player, "usage-bounty-create");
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

        if (target.getUniqueId().equals(player.getUniqueId()) &&
            !plugin.getConfig().getBoolean("bounty.allow-self-bounty", false)) {
            messages.send(player, "bounty-self-not-allowed");
            return true;
        }

        // Check if target is exempt (only when online)
        if (target.isOnline() && ((Player) target).hasPermission("ezbounty.exempt")) {
            messages.send(player, "bounty-exempt-target");
            return true;
        }

        // Check per-player bounty limit
        int perPlayerLimit = plugin.getConfig().getInt("bounty.per-player-limit", 0);
        if (perPlayerLimit > 0 && !bountyManager.hasBounty(target.getUniqueId())) {
            long placed = bountyManager.getAllBounties().stream()
                .filter(b -> b.hasContributor(player.getUniqueId()))
                .count();
            if (placed >= perPlayerLimit) {
                messages.send(player, "bounty-per-player-limit");
                return true;
            }
        }

        double amount;
        try {
            amount = Double.parseDouble(args[2]);
        } catch (NumberFormatException e) {
            messages.send(player, "bounty-invalid-amount");
            return true;
        }

        double minAmount = plugin.getConfig().getDouble("bounty.min-amount", 100.0);
        double maxAmount = plugin.getConfig().getDouble("bounty.max-amount", -1);

        if (amount < minAmount) {
            messages.send(player, "bounty-too-low", MessageUtil.placeholders()
                .add("min", currency.format(minAmount))
                .build());
            return true;
        }

        if (maxAmount > 0 && amount > maxAmount) {
            messages.send(player, "bounty-too-high", MessageUtil.placeholders()
                .add("max", currency.format(maxAmount))
                .build());
            return true;
        }

        int cooldown = plugin.getConfig().getInt("bounty.create-cooldown", 60);
        if (bountyManager.isOnCooldown(player.getUniqueId(), cooldown)) {
            long remaining = bountyManager.getRemainingCooldown(player.getUniqueId(), cooldown);
            messages.send(player, "cooldown-active", MessageUtil.placeholders()
                .add("time", String.valueOf(remaining))
                .build());
            return true;
        }

        if (!economy.has(player, amount)) {
            messages.send(player, "insufficient-funds", MessageUtil.placeholders()
                .add("amount", currency.format(amount))
                .build());
            return true;
        }

        double currentTotal = bountyManager.getTotalBounty(target.getUniqueId());
        double maxTotal = plugin.getConfig().getDouble("bounty.max-total-per-player", -1);

        if (maxTotal > 0 && (currentTotal + amount) > maxTotal) {
            messages.send(player, "bounty-total-too-high", MessageUtil.placeholders()
                .add("max", currency.format(maxTotal))
                .build());
            return true;
        }

        economy.withdrawPlayer(player, amount);

        boolean isNew = !bountyManager.hasBounty(target.getUniqueId());
        bountyManager.createOrAddBounty(target.getUniqueId(), player.getUniqueId(), amount);
        bountyManager.setCooldown(player.getUniqueId());

        if (isNew) {
            messages.send(player, "bounty-created", MessageUtil.placeholders()
                .add("amount", currency.format(amount))
                .add("target", target.getName())
                .build());

            if (plugin.getConfig().getBoolean("bounty.announce-create", true)) {
                String broadcast = messages.getMessage("bounty-created-broadcast", MessageUtil.placeholders()
                    .add("player", player.getName())
                    .add("amount", currency.format(amount))
                    .add("target", target.getName())
                    .build());
                Bukkit.broadcastMessage(broadcast);
            }
        } else {
            double newTotal = bountyManager.getTotalBounty(target.getUniqueId());
            messages.send(player, "bounty-added", MessageUtil.placeholders()
                .add("amount", currency.format(amount))
                .add("target", target.getName())
                .add("total", currency.format(newTotal))
                .build());

            if (plugin.getConfig().getBoolean("bounty.announce-create", true)) {
                String broadcast = messages.getMessage("bounty-added-broadcast", MessageUtil.placeholders()
                    .add("player", player.getName())
                    .add("amount", currency.format(amount))
                    .add("target", target.getName())
                    .add("total", currency.format(newTotal))
                    .build());
                Bukkit.broadcastMessage(broadcast);
            }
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
