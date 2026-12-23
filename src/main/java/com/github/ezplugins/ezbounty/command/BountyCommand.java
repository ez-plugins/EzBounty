package com.github.ezplugins.ezbounty.command;

import com.github.ezplugins.ezbounty.EzBountyPlugin;
import com.github.ezplugins.ezbounty.gui.BountyListGUI;
import com.github.ezplugins.ezbounty.gui.PlayerStatsGUI;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.command.subcommand.TrackSubcommand;
import com.github.ezplugins.ezbounty.tracker.TrackerManager;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.github.ezplugins.ezbounty.command.subcommand.Subcommand;
import com.github.ezplugins.ezbounty.command.subcommand.ListSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.CreateSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.AddSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.InfoSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.RemoveSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.ReloadSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.LeaderboardSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.HistorySubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.WithdrawSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.StatsSubcommand;
import com.github.ezplugins.ezbounty.command.subcommand.SetAmountSubcommand;
import com.github.ezplugins.ezbounty.gui.LeaderboardGUI;
import com.github.ezplugins.ezbounty.gui.PayoutHistoryGUI;

/**
 * Main command handler for /bounty command.
 */
public class BountyCommand implements CommandExecutor, TabCompleter {
    private final EzBountyPlugin plugin;
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final BountyListGUI listGUI;
    private final Map<String, Subcommand> subcommands = new HashMap<>();
    
    public BountyCommand(EzBountyPlugin plugin, BountyManager bountyManager, Economy economy,
                         MessageUtil messages, CurrencyUtil currency, BountyListGUI listGUI,
                         com.github.ezplugins.ezbounty.gui.BountyInfoGUI infoGUI,
                         TrackerManager tracker) {
        this.plugin = plugin;
        this.bountyManager = bountyManager;
        this.economy = economy;
        this.messages = messages;
        this.currency = currency;
        this.listGUI = listGUI;

        // Create payout history GUI and register it for use by the history subcommand
        PayoutHistoryGUI payoutHistoryGUI = new PayoutHistoryGUI(plugin, bountyManager, messages, currency);
        payoutHistoryGUI.setInfoGui(infoGUI);
        com.github.ezplugins.ezbounty.gui.PayoutDetailGUI detailGui =
            new com.github.ezplugins.ezbounty.gui.PayoutDetailGUI(plugin, messages, currency);
        payoutHistoryGUI.setDetailGui(detailGui);
        detailGui.setHistoryGui(payoutHistoryGUI);

        com.github.ezplugins.ezbounty.gui.CreateBountyGUI createGui =
            new com.github.ezplugins.ezbounty.gui.CreateBountyGUI(plugin, bountyManager, economy, messages, currency);

        PlayerStatsGUI statsGui = new PlayerStatsGUI(plugin, bountyManager, messages, currency);
        LeaderboardGUI leaderboardGUI = new LeaderboardGUI(plugin, bountyManager, messages, currency);

        // register subcommands
        subcommands.put("list", new ListSubcommand(bountyManager, messages, currency));
        subcommands.put("create", new CreateSubcommand(plugin, bountyManager, economy, messages, currency, createGui));
        subcommands.put("add", new AddSubcommand(plugin, bountyManager, economy, messages, currency));
        subcommands.put("info", new InfoSubcommand(bountyManager, messages, currency));
        subcommands.put("remove", new RemoveSubcommand(bountyManager, messages));
        subcommands.put("leaderboard", new LeaderboardSubcommand(bountyManager, messages, currency, leaderboardGUI));
        subcommands.put("history", new HistorySubcommand(bountyManager, messages, currency, payoutHistoryGUI));
        subcommands.put("reload", new ReloadSubcommand(plugin, messages));
        subcommands.put("withdraw", new WithdrawSubcommand(plugin, bountyManager, economy, messages, currency));
        subcommands.put("stats", new StatsSubcommand(bountyManager, messages, currency, statsGui));
        subcommands.put("setamount", new SetAmountSubcommand(plugin, bountyManager, messages, currency));
        subcommands.put("track", new TrackSubcommand(tracker, bountyManager, messages));
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }
        
        Player player = (Player) sender;
        
        // No args - open GUI
        if (args.length == 0) {
            if (!player.hasPermission("ezbounty.use")) {
                messages.send(player, "no-permission");
                return true;
            }
            listGUI.open(player);
            return true;
        }
        
        String key = args[0].toLowerCase();
        Subcommand cmd = subcommands.get(key);
        if (cmd == null) {
            messages.send(player, "usage-bounty");
            return true;
        }

        return cmd.execute(player, args);
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            return new ArrayList<>(subcommands.keySet());
        }

        Subcommand cmd = subcommands.get(args[0].toLowerCase());
        if (cmd != null) {
            return cmd.tabComplete(sender, args);
        }

        return Collections.emptyList();
    }
}
