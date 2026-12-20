package com.github.ezplugins.ezbounty.gui;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Leaderboard GUI showing the top bounty earners (by total amount earned).
 * Slot layout: 45-slot inventory, top 45 players.
 */
public class LeaderboardGUI extends BaseGUI {
    private final BountyManager bountyManager;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public LeaderboardGUI(Plugin plugin, BountyManager bountyManager,
                           MessageUtil messages, CurrencyUtil currency) {
        super(plugin);
        this.bountyManager = bountyManager;
        this.messages = messages;
        this.currency = currency;
    }

    @Override
    public void open(Player player) {
        String title = messages.getMessage("gui-leaderboard-title",
            MessageUtil.placeholders().build());
        Inventory inv = Bukkit.createInventory(this, 54, title);

        List<Map.Entry<UUID, Double>> top = bountyManager.getTopPaidOuts(45);
        for (int i = 0; i < top.size(); i++) {
            Map.Entry<UUID, Double> entry = top.get(i);
            OfflinePlayer op = Bukkit.getOfflinePlayer(entry.getKey());
            String name = op.getName() != null ? op.getName() : entry.getKey().toString().substring(0, 8);
            int rank = i + 1;

            ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta) skull.getItemMeta();
            if (meta != null) {
                setSkullOwner(meta, op);
                hideVanillaTooltip(meta);
                meta.setDisplayName(messages.getMessage("gui-leaderboard-item-name",
                    MessageUtil.placeholders()
                        .add("rank", String.valueOf(rank))
                        .add("player", name)
                        .build()));
                meta.setLore(messages.getMessageList("gui-leaderboard-item-lore",
                    MessageUtil.placeholders()
                        .add("amount", currency.format(entry.getValue()))
                        .build()));
                skull.setItemMeta(meta);
            }
            inv.setItem(i, skull);
        }

        // Fill remaining slots with glass panes
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta paneMeta = pane.getItemMeta();
        if (paneMeta != null) { paneMeta.setDisplayName(" "); pane.setItemMeta(paneMeta); }
        for (int i = top.size(); i < 54; i++) {
            inv.setItem(i, pane.clone());
        }

        openInventories.put(player.getUniqueId(), inv);
        player.openInventory(inv);
    }

    @Override
    protected void handleClick(Player player, int slot, ItemStack clicked) {
        // Leaderboard is view-only
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
