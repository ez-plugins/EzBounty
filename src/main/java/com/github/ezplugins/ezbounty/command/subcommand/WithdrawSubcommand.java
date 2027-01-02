package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.service.BountyService;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * /bounty withdraw <player>: withdraw the sender's contribution from a bounty.
 * An optional fee (bounty.withdraw-fee-percentage) is deducted before refunding.
 */
public class WithdrawSubcommand implements Subcommand {
    private final BountyService service;
    private final PlayerLookup players;
    private final MessageUtil messages;

    public WithdrawSubcommand(BountyService service, PlayerLookup players, MessageUtil messages) {
        this.service = service;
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

        if (!player.hasPermission("ezbounty.withdraw")) {
            messages.send(player, "no-permission");
            return true;
        }

        if (args.length < 2) {
            messages.send(player, "usage-bounty-withdraw");
            return true;
        }

        Optional<OfflinePlayer> target = players.find(args[1]);
        if (target.isEmpty()) {
            messages.send(player, "player-never-joined", MessageUtil.placeholders()
                .add("player", args[1])
                .build());
            return true;
        }

        service.withdraw(player, target.get(), target.get().getName() != null ? target.get().getName() : args[1]);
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
