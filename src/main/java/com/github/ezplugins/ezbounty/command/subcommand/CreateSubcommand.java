package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.EzBountyPlugin;
import com.github.ezplugins.ezbounty.service.BountyService;
import com.github.ezplugins.ezbounty.util.Amounts;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

public class CreateSubcommand implements Subcommand {
    private final EzBountyPlugin plugin;
    private final BountyService service;
    private final PlayerLookup players;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final com.github.ezplugins.ezbounty.gui.CreateBountyGUI createGui;

    public CreateSubcommand(EzBountyPlugin plugin, BountyService service, PlayerLookup players,
                            MessageUtil messages, CurrencyUtil currency, com.github.ezplugins.ezbounty.gui.CreateBountyGUI createGui) {
        this.plugin = plugin;
        this.service = service;
        this.players = players;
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

        Optional<OfflinePlayer> target = players.find(args[1]);
        if (target.isEmpty()) {
            messages.send(player, "player-never-joined", MessageUtil.placeholders()
                .add("player", args[1])
                .build());
            return true;
        }

        OptionalDouble amount = Amounts.parse(args[2], currency.getDecimalPlaces());
        if (amount.isEmpty()) {
            messages.send(player, "bounty-invalid-amount");
            return true;
        }

        String name = target.get().getName() != null ? target.get().getName() : args[1];
        service.place(player, target.get(), name, amount.getAsDouble(), false);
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
