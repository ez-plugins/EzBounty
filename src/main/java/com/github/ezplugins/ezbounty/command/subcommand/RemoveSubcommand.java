package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class RemoveSubcommand implements Subcommand {
    private final BountyManager bountyManager;
    private final PlayerLookup players;
    private final MessageUtil messages;

    public RemoveSubcommand(BountyManager bountyManager, PlayerLookup players, MessageUtil messages) {
        this.bountyManager = bountyManager;
        this.players = players;
        this.messages = messages;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("ezbounty.admin.remove")) {
            messages.send(player, "no-permission");
            return true;
        }

        if (args.length < 2) {
            messages.send(player, "usage-bounty-remove");
            return true;
        }

        Optional<OfflinePlayer> found = players.find(args[1]);
        if (found.isEmpty() || !bountyManager.hasBounty(found.get().getUniqueId())) {
            messages.send(player, "bounty-not-exists", MessageUtil.placeholders()
                .add("target", args[1])
                .build());
            return true;
        }

        OfflinePlayer target = found.get();
        bountyManager.removeBounty(target.getUniqueId());
        messages.send(player, "bounty-removed-admin", MessageUtil.placeholders()
            .add("target", target.getName() != null ? target.getName() : args[1])
            .build());

        return true;
    }

    @Override
    public List<String> tabComplete(CommandSender sender, String[] args) {
        if (args.length == 2) {
            List<String> names = new ArrayList<>();
            for (org.bukkit.entity.Player p : Bukkit.getOnlinePlayers()) {
                names.add(p.getName());
            }
            return names;
        }
        return Subcommand.super.tabComplete(sender, args);
    }
}
