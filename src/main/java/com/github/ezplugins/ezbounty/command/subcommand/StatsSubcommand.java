package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.gui.PlayerStatsGUI;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * /bounty stats [player]: opens the player stats GUI (or chat for console).
 */
public class StatsSubcommand implements Subcommand {
    private final PlayerLookup players;
    private final MessageUtil messages;
    private final PlayerStatsGUI statsGui;

    public StatsSubcommand(PlayerLookup players, MessageUtil messages, PlayerStatsGUI statsGui) {
        this.players = players;
        this.messages = messages;
        this.statsGui = statsGui;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("ezbounty.stats")) {
            messages.send(player, "no-permission");
            return true;
        }

        OfflinePlayer target;
        if (args.length >= 2) {
            OfflinePlayer lookup = players.find(args[1]).orElse(null);
            if (lookup == null) {
                messages.send(player, "player-never-joined", MessageUtil.placeholders()
                    .add("player", args[1])
                    .build());
                return true;
            }
            target = lookup;
        } else {
            target = player;
        }

        statsGui.open(player, target);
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
