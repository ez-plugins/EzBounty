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
        if (!(sender instanceof Player)) {
            sender.sendMessage("This command can only be used by players.");
            return true;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("ezbounty.admin")) {
            messages.send(player, "no-permission");
            return true;
        }

        plugin.reloadConfig();
        plugin.reloadMessages();
        plugin.reloadCurrency();
        messages.send(player, "reload-success");

        return true;
    }
}
