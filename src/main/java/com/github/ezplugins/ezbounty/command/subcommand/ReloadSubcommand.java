package com.github.ezplugins.ezbounty.command.subcommand;

import com.github.ezplugins.ezbounty.EzBountyPlugin;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class ReloadSubcommand implements Subcommand {
    private final EzBountyPlugin plugin;
    private final MessageUtil messages;

    public ReloadSubcommand(EzBountyPlugin plugin, MessageUtil messages) {
        this.plugin = plugin;
        this.messages = messages;
    }

    @Override
    public boolean execute(CommandSender sender, String[] args) {
        if (!sender.hasPermission("ezbounty.admin")) {
            if (sender instanceof Player player) {
                messages.send(player, "no-permission");
            } else {
                sender.sendMessage("You don't have permission.");
            }
            return true;
        }

        plugin.reloadConfig();
        plugin.reloadMessages();
        plugin.reloadCurrency();
        sender.sendMessage(messages.getMessage("reload-success"));

        return true;
    }
}
