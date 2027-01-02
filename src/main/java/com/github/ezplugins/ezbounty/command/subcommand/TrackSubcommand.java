package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.tracker.TrackerManager;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /bounty track &lt;player|stop&gt;: point a compass at a player who has a bounty.
 */
public class TrackSubcommand implements Subcommand {
    private final TrackerManager tracker;
    private final BountyManager bountyManager;
    private final PlayerLookup players;
    private final MessageUtil messages;

    public TrackSubcommand(TrackerManager tracker, BountyManager bountyManager, PlayerLookup players,
                           MessageUtil messages) {
        this.players = players;
        this.tracker = tracker;
        this.bountyManager = bountyManager;
        this.messages = messages;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        Player player = (Player) sender;

        if (args.length < 2) {
            messages.send(player, "usage-bounty-track");
            return true;
        }
        // Stopping stays possible after the feature or the permission is taken away.
        if (args[1].equalsIgnoreCase("stop")) {
            tracker.stop(player);
            return true;
        }

        OfflinePlayer target = players.find(args[1]).orElse(null);
        if (target == null) {
            messages.send(player, "player-never-joined", MessageUtil.placeholders().add("player", args[1]).build());
            return true;
        }
        tracker.start(player, target.getUniqueId(), target.getName() != null ? target.getName() : args[1]);
        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length != 2 || !(sender instanceof Player) || !tracker.settings().enabled()
                || !sender.hasPermission(TrackerManager.PERMISSION)) {
            return options;
        }
        Player player = (Player) sender;
        String prefix = args[1].toLowerCase(Locale.ROOT);
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (player.canSee(online) && bountyManager.hasBounty(online.getUniqueId())
                    && online.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                options.add(online.getName());
            }
        }
        if ("stop".startsWith(prefix)) {
            options.add("stop");
        }
        return options;
    }
}
