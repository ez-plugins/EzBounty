package com.github.ezplugins.ezbounty.gui;

import com.github.ezplugins.ezbounty.util.SchedulerCompat;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Small GUI showing details for a single payout record when no active bounty exists.
 */
public class PayoutDetailGUI extends BaseGUI {
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final String title;
    private PayoutHistoryGUI historyGui;

    public PayoutDetailGUI(JavaPlugin plugin, MessageUtil messages, CurrencyUtil currency) {
        super(plugin);
        this.messages = messages;
        this.currency = currency;
        String t = messages.getMessage("gui-history-title");
        if (t == null || t.isEmpty()) {
            t = "Payout Details";
        }
        this.title = t;
    }

    public void setHistoryGui(PayoutHistoryGUI historyGui) {
        this.historyGui = historyGui;
    }

    public void open(Player player, PayoutRecord record) {
        Inventory inv = createInventory(player, title, 27);

        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta sm = (SkullMeta) skull.getItemMeta();
        setSkullOwner(sm, Bukkit.getOfflinePlayer(record.getTargetUuid()));
        hideVanillaTooltip(sm);
        String targetName = Bukkit.getOfflinePlayer(record.getTargetUuid()).getName();
        if (targetName == null) targetName = record.getTargetUuid().toString();
        sm.setDisplayName(messages.getMessage("gui-bounty-item-name",
            MessageUtil.placeholders().add("target", targetName).build()));
        List<String> lore = new ArrayList<>();
        String dateFormat = ((org.bukkit.plugin.java.JavaPlugin) plugin).getConfig().getString("gui.history.date-format", "yyyy-MM-dd HH:mm");
        String date = new java.text.SimpleDateFormat(dateFormat).format(new java.util.Date(record.getTime()));
        lore.add(messages.getMessage("history-entry", MessageUtil.placeholders().add("date", date).add("target", targetName).add("amount", currency.format(record.getAmount())).build()));
        sm.setLore(lore);
        skull.setItemMeta(sm);
        inv.setItem(13, skull);

        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta bm = back.getItemMeta();
        bm.setDisplayName(messages.getMessage("gui-previous-page"));
        back.setItemMeta(bm);
        inv.setItem(inv.getSize() - 1, back);

        registerOpenInventory(player.getUniqueId(), inv);
        player.openInventory(inv);
        clearCursorAndResync(player);
    }

    @Override
    protected void handleClick(Player player, int slot, ItemStack clicked) {
        // Back button closes the details GUI
        if (slot == 27 - 1) {
            if (historyGui != null) {
                // open history on next tick after clearing cursor to avoid desync
                SchedulerCompat.runForEntity(plugin, player, () -> historyGui.reopen(player));
            } else {
                player.closeInventory();
            }
        }
    }

    @Override
    public void open(Player player) {
        // not used
    }
}
