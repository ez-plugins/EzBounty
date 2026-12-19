package com.github.ezplugins.ezbounty.command.subcommand;

import org.bukkit.command.CommandSender;
import java.util.Collections;
import java.util.List;

/**
 * A single subcommand for the `/bounty` command.
 */
public interface Subcommand {
    /**
     * Execute the subcommand.
     *
     * @param sender the command sender
     * @param args the command arguments (including the subcommand label at index 0)
     * @return true if command was handled, false to show usage
     */
    boolean execute(CommandSender sender, String[] args);

    /**
     * Provide tab-completion options for this subcommand.
     *
     * @param sender the command sender
     * @param args the command arguments
     * @return a list of completions (may be empty)
     */
    default List<String> tabComplete(CommandSender sender, String[] args) {
        return Collections.emptyList();
    }
}
