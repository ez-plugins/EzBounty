package com.github.ezplugins.ezbounty.command.subcommand;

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

/**
 * Adds to an EXISTING bounty on a player.
 * Uses min-add-amount and add-cooldown, not the creation minimum and cooldown.
 */
public class AddSubcommand implements Subcommand {
    private final BountyService service;
    private final PlayerLookup players;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public AddSubcommand(BountyService service, PlayerLookup players, MessageUtil messages, CurrencyUtil currency) {
        this.service = service;
        this.players = players;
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
        service.place(player, target.get(), name, amount.getAsDouble(), true);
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
