package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import com.github.ezplugins.ezbounty.gui.PayoutHistoryGUI;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public class HistorySubcommand implements Subcommand {
    private final BountyManager bountyManager;
    private final PlayerLookup players;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final PayoutHistoryGUI historyGui;

    public HistorySubcommand(BountyManager bountyManager, PlayerLookup players, MessageUtil messages,
                             CurrencyUtil currency, PayoutHistoryGUI historyGui) {
        this.bountyManager = bountyManager;
        this.players = players;
        this.messages = messages;
        this.currency = currency;
        this.historyGui = historyGui;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        // Accept both player and console; player path will open GUI, console gets plaintext

        // Target player optional: /bounty history [player] [page] [pagesize]
        String targetName = null;
        int page = 1;
        int pageSize = 10;

        if (args.length >= 2) {
            // If second arg is numeric, treat as page; otherwise treat as player name
            try {
                page = Integer.parseInt(args[1]);
                if (page < 1) page = 1;
            } catch (NumberFormatException e) {
                targetName = args[1];
            }
        }

        if (args.length >= 3) {
            // If targetName was provided, args[2] may be page, else args[2] is pageSize
            if (targetName != null) {
                try {
                    page = Integer.parseInt(args[2]);
                    if (page < 1) page = 1;
                } catch (NumberFormatException ignored) {
                }
            } else {
                try {
                    pageSize = Integer.parseInt(args[2]);
                    if (pageSize < 1) pageSize = 10;
                } catch (NumberFormatException ignored) {
                }
            }
        }

        // If sender is a player, open GUI. Console gets plaintext output.
        if (sender instanceof Player) {
            Player player = (Player) sender;

            if (!player.hasPermission("ezbounty.use")) {
                messages.send(player, "no-permission");
                return true;
            }

            if (targetName == null) {
                // Own history
                int total = bountyManager.getPayoutHistorySize(player.getUniqueId());
                if (total == 0) {
                    messages.send(player, "no-history");
                    return true;
                }
                historyGui.open(player, player.getUniqueId(), Math.max(0, page - 1));
                return true;
            } else {
                // Viewing others' history requires permission
                if (!player.hasPermission("ezbounty.history.others")) {
                    messages.send(player, "no-permission-history-others");
                    return true;
                }
                OfflinePlayer op = players.find(targetName).orElse(null);
                if (op == null) {
                    messages.send(player, "player-not-found", MessageUtil.placeholders().add("player", targetName).build());
                    return true;
                }
                historyGui.open(player, op.getUniqueId(), Math.max(0, page - 1));
                return true;
            }
        } else {
            // Console or non-player sender: fall back to plaintext output
            if (targetName == null) {
                sender.sendMessage("This command can only be used by players for GUI output.");
                return true;
            }
            OfflinePlayer op = players.find(targetName).orElse(null);
            if (op == null) {
                sender.sendMessage(messages.getMessage("player-not-found", MessageUtil.placeholders().add("player", targetName).build()));
                return true;
            }
            int total = bountyManager.getPayoutHistorySize(op.getUniqueId());
            if (total == 0) {
                sender.sendMessage(messages.getMessage("no-history"));
                return true;
            }
            int totalPages = Math.max(1, (total + pageSize - 1) / pageSize);
            if (page > totalPages) page = totalPages;
            List<PayoutRecord> historyPage = bountyManager.getPayoutHistoryPage(op.getUniqueId(), page, pageSize);
            sender.sendMessage(messages.getMessage("history-header") + " &7(Page " + page + "/" + totalPages + ")");
            SimpleDateFormat df = new SimpleDateFormat("yyyy-MM-dd HH:mm");
            for (PayoutRecord r : historyPage) {
                OfflinePlayer target = Bukkit.getOfflinePlayer(r.getTargetUuid());
                String targetDisplay = target.getName() != null ? target.getName() : r.getTargetUuid().toString();
                String line = messages.getMessage("history-entry", MessageUtil.placeholders()
                        .add("date", df.format(new Date(r.getTime())))
                        .add("target", targetDisplay)
                        .add("amount", currency.format(r.getAmount()))
                        .build());
                sender.sendMessage(line);
            }
            sender.sendMessage(messages.getMessage("history-footer") + " &7Showing " + historyPage.size() + " of " + total + " entries.");
            return true;
        }
    }
}
