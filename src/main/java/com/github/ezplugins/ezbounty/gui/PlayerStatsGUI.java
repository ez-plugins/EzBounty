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

import java.util.Arrays;
import java.util.UUID;

/**
 * GUI displaying bounty statistics for a single player:
 * - Bounties placed (count)
 * - Total amount spent placing bounties
 * - Bounties claimed (payout history size)
 * - Total amount earned (paidOuts)
 */
public class PlayerStatsGUI extends BaseGUI {
    private final BountyManager bountyManager;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    public PlayerStatsGUI(Plugin plugin, BountyManager bountyManager,
                           MessageUtil messages, CurrencyUtil currency) {
        super(plugin);
        this.bountyManager = bountyManager;
        this.messages = messages;
        this.currency = currency;
    }

    /** Open the stats GUI showing the target's stats to the viewer. */
    public void open(Player viewer, OfflinePlayer target) {
        String title = messages.getMessage("gui-stats-title", MessageUtil.placeholders()
            .add("player", target.getName() != null ? target.getName() : "Unknown")
            .build());
        Inventory inv = Bukkit.createInventory(this, 27, title);

        // Skull of the target
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta skullMeta = (SkullMeta) skull.getItemMeta();
        if (skullMeta != null) {
            setSkullOwner(skullMeta, target);
            hideVanillaTooltip(skullMeta);
            skullMeta.setDisplayName(messages.getMessage("gui-stats-player-name",
                MessageUtil.placeholders().add("player",
                    target.getName() != null ? target.getName() : "Unknown").build()));
            skull.setItemMeta(skullMeta);
        }
        inv.setItem(4, skull);

        UUID uuid = target.getUniqueId();

        // Bounties placed
        ItemStack placedItem = new ItemStack(Material.PAPER);
        ItemMeta placedMeta = placedItem.getItemMeta();
        if (placedMeta != null) {
            placedMeta.setDisplayName(messages.getMessage("gui-stats-bounties-placed-name",
                MessageUtil.placeholders()
                    .add("count", String.valueOf(bountyManager.getBountiesPlaced(uuid)))
                    .build()));
            placedMeta.setLore(Arrays.asList(messages.getMessage("gui-stats-bounties-placed-lore",
                MessageUtil.placeholders()
                    .add("amount", currency.format(bountyManager.getTotalSpent(uuid)))
                    .build())));
            placedItem.setItemMeta(placedMeta);
        }
        inv.setItem(10, placedItem);

        // Total spent
        ItemStack spentItem = new ItemStack(Material.GOLD_INGOT);
        ItemMeta spentMeta = spentItem.getItemMeta();
        if (spentMeta != null) {
            spentMeta.setDisplayName(messages.getMessage("gui-stats-total-spent-name",
                MessageUtil.placeholders()
                    .add("amount", currency.format(bountyManager.getTotalSpent(uuid)))
                    .build()));
            spentItem.setItemMeta(spentMeta);
        }
        inv.setItem(12, spentItem);

        // Bounties claimed
        ItemStack claimedItem = new ItemStack(Material.IRON_SWORD);
        ItemMeta claimedMeta = claimedItem.getItemMeta();
        if (claimedMeta != null) {
            claimedMeta.setDisplayName(messages.getMessage("gui-stats-bounties-claimed-name",
                MessageUtil.placeholders()
                    .add("count", String.valueOf(bountyManager.getPayoutHistorySize(uuid)))
                    .build()));
            claimedMeta.setLore(Arrays.asList(messages.getMessage("gui-stats-bounties-claimed-lore",
                MessageUtil.placeholders()
                    .add("amount", currency.format(bountyManager.getTotalPaidOut(uuid)))
                    .build())));
            // Hide the vanilla "When in Main Hand: +6 Attack Damage ..." tooltip lines
            hideVanillaTooltip(claimedMeta);
            claimedItem.setItemMeta(claimedMeta);
        }
        inv.setItem(14, claimedItem);

        // Total earned
        ItemStack earnedItem = new ItemStack(Material.EMERALD);
        ItemMeta earnedMeta = earnedItem.getItemMeta();
        if (earnedMeta != null) {
            earnedMeta.setDisplayName(messages.getMessage("gui-stats-total-earned-name",
                MessageUtil.placeholders()
                    .add("amount", currency.format(bountyManager.getTotalPaidOut(uuid)))
                    .build()));
            earnedItem.setItemMeta(earnedMeta);
        }
        inv.setItem(16, earnedItem);

        // Fill border with glass panes
        ItemStack pane = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta paneMeta = pane.getItemMeta();
        if (paneMeta != null) { paneMeta.setDisplayName(" "); pane.setItemMeta(paneMeta); }
        for (int i = 0; i < 27; i++) {
            if (inv.getItem(i) == null) inv.setItem(i, pane.clone());
        }

        openInventories.put(viewer.getUniqueId(), inv);
        viewer.openInventory(inv);
    }

    @Override
    public void open(Player player) {
        open(player, player);
    }

    @Override
    protected void handleClick(Player player, int slot, ItemStack clicked) {
        // Stats GUI is view-only
    }

    @Override
    public Inventory getInventory() {
        return null;
    }
}
