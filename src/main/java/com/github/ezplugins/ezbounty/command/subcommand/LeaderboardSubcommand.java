package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.gui.LeaderboardGUI;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class LeaderboardSubcommand implements Subcommand {
    private final BountyManager bountyManager;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final LeaderboardGUI leaderboardGUI;

    public LeaderboardSubcommand(BountyManager bountyManager, MessageUtil messages,
                                  CurrencyUtil currency, LeaderboardGUI leaderboardGUI) {
        this.bountyManager = bountyManager;
        this.messages = messages;
        this.currency = currency;
        this.leaderboardGUI = leaderboardGUI;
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

        leaderboardGUI.open(player);
        return true;
    }
}
