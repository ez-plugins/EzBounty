package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.manager.BountyManager;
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
 * /bounty setamount <player> <amount>: admin command to directly set a bounty's total.
 * Adjusts the "server" contributor entry to reach the desired amount.
 * If no bounty exists, creates one owned entirely by the server (nil UUID).
 */
public class SetAmountSubcommand implements Subcommand {
    private final BountyManager bountyManager;
    private final PlayerLookup players;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public SetAmountSubcommand(BountyManager bountyManager, PlayerLookup players,
                                MessageUtil messages, CurrencyUtil currency) {
        this.bountyManager = bountyManager;
        this.players = players;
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

        Optional<OfflinePlayer> found = players.find(args[1]);
        if (found.isEmpty()) {
            if (sender instanceof Player)
                messages.send((Player) sender, "player-never-joined",
                    MessageUtil.placeholders().add("player", args[1]).build());
            else
                sender.sendMessage("Player not found: " + args[1]);
            return true;
        }
        OfflinePlayer target = found.get();

        OptionalDouble parsed = Amounts.parse(args[2], currency.getDecimalPlaces());
        if (parsed.isEmpty()) {
            if (sender instanceof Player)
                messages.send((Player) sender, "bounty-invalid-amount");
            else
                sender.sendMessage("Invalid amount.");
            return true;
        }
        double amount = parsed.getAsDouble();
        String targetName = target.getName() != null ? target.getName() : args[1];
        bountyManager.setTotal(target.getUniqueId(), amount);

        if (amount == 0) {
            if (sender instanceof Player)
                messages.send((Player) sender, "bounty-removed",
                    MessageUtil.placeholders().add("target", targetName).build());
            else
                sender.sendMessage("Removed bounty on " + targetName);
            return true;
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
