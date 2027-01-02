package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

public class InfoSubcommand implements Subcommand {
    private final BountyManager bountyManager;
    private final PlayerLookup players;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public InfoSubcommand(BountyManager bountyManager, PlayerLookup players, MessageUtil messages, CurrencyUtil currency) {
        this.bountyManager = bountyManager;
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

        if (!player.hasPermission("ezbounty.use")) {
            messages.send(player, "no-permission");
            return true;
        }

        if (args.length < 2) {
            messages.send(player, "usage-bounty-info");
            return true;
        }

        Optional<OfflinePlayer> found = players.find(args[1]);
        Optional<Bounty> bountyOpt = found.flatMap(target -> bountyManager.getBounty(target.getUniqueId()));

        if (bountyOpt.isEmpty()) {
            messages.send(player, "no-active-bounty", MessageUtil.placeholders()
                .add("target", args[1])
                .build());
            return true;
        }
        OfflinePlayer target = found.get();

        Bounty bounty = bountyOpt.get();
        player.sendMessage(messages.getMessage("gui-info-target", MessageUtil.placeholders()
            .add("target", target.getName())
            .build()));
        player.sendMessage(messages.getMessage("gui-info-amount", MessageUtil.placeholders()
            .add("amount", currency.format(bounty.getTotalAmount()))
            .build()));
        player.sendMessage(messages.getMessage("gui-info-contributors"));

        for (Map.Entry<UUID, Double> entry : bounty.getContributors().entrySet()) {
            OfflinePlayer contributor = Bukkit.getOfflinePlayer(entry.getKey());
            player.sendMessage(messages.getMessage("gui-info-contributor-entry", MessageUtil.placeholders()
                .add("player", contributor.getName() != null ? contributor.getName() : "Unknown")
                .add("amount", currency.format(entry.getValue()))
                .build()));
        }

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
