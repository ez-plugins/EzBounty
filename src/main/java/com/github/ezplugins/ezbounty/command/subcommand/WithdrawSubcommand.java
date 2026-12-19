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
 * /bounty withdraw <player> — withdraw the sender's contribution from a bounty.
 * An optional fee (bounty.withdraw-fee-percentage) is deducted before refunding.
 */
public class WithdrawSubcommand implements Subcommand {
    private final EzBountyPlugin plugin;
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public WithdrawSubcommand(EzBountyPlugin plugin, BountyManager bountyManager,
                               Economy economy, MessageUtil messages, CurrencyUtil currency) {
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

        if (!player.hasPermission("ezbounty.withdraw")) {
            messages.send(player, "no-permission");
            return true;
        }

        if (args.length < 2) {
            messages.send(player, "usage-bounty-withdraw");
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

        if (!bountyManager.hasBounty(target.getUniqueId())) {
            messages.send(player, "no-active-bounty", MessageUtil.placeholders()
                .add("target", target.getName() != null ? target.getName() : args[1])
                .build());
            return true;
        }

        double feePercent = plugin.getConfig().getDouble("bounty.withdraw-fee-percentage", 0.0);
        double refunded = bountyManager.withdrawContribution(
            target.getUniqueId(), player.getUniqueId(), feePercent);

        if (refunded < 0) {
            messages.send(player, "bounty-not-contributor", MessageUtil.placeholders()
                .add("target", target.getName() != null ? target.getName() : args[1])
                .build());
            return true;
        }

        economy.depositPlayer(player, refunded);

        double stake = refunded / (1.0 - feePercent / 100.0);
        String targetName = target.getName() != null ? target.getName() : args[1];

        if (feePercent > 0) {
            double fee = stake - refunded;
            messages.send(player, "bounty-withdraw-fee", MessageUtil.placeholders()
                .add("amount", currency.format(fee))
                .add("percent", String.format("%.0f", feePercent))
                .build());
        }

        messages.send(player, "bounty-withdrawn", MessageUtil.placeholders()
            .add("amount", currency.format(refunded))
            .add("target", targetName)
            .build());

        if (plugin.getConfig().getBoolean("bounty.announce-create", true)) {
            String broadcast = messages.getMessage("bounty-withdrawn-broadcast", MessageUtil.placeholders()
                .add("player", player.getName())
                .add("target", targetName)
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
