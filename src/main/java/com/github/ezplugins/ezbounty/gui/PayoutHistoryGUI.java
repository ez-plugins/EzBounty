package com.github.ezplugins.ezbounty.gui;

import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.PayoutRecord;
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
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GUI for viewing a player's payout history.
 */
public class PayoutHistoryGUI extends BaseGUI {
    private final BountyManager bountyManager;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final int itemsPerPage;
    private final String title;
    private final int size;

    private final Map<UUID, Integer> playerPages = new ConcurrentHashMap<>();
    /** Whose history each viewer is looking at. */
    private final Map<UUID, UUID> playerTargets = new ConcurrentHashMap<>();
    private final Map<UUID, Map<Integer, PayoutRecord>> playerSlotMap = new ConcurrentHashMap<>();
    private BountyInfoGUI infoGui;
    private PayoutDetailGUI detailGui;

    public PayoutHistoryGUI(JavaPlugin plugin, BountyManager bountyManager, MessageUtil messages, CurrencyUtil currency) {
        super(plugin);
        this.bountyManager = bountyManager;
        this.messages = messages;
        this.currency = currency;
        this.title = plugin.getConfig().getString("gui.history.title", "&6&lPayout History");
        this.size = Math.max(2, Math.min(6, plugin.getConfig().getInt("gui.list.size", 54) / 9)) * 9;
        this.itemsPerPage = Math.max(1, Math.min(size - 9, plugin.getConfig().getInt("gui.history.items-per-page",
            plugin.getConfig().getInt("gui.list.items-per-page", 45))));
    }

    public void setInfoGui(BountyInfoGUI infoGui) {
        this.infoGui = infoGui;
    }

    public void setDetailGui(PayoutDetailGUI detailGui) {
        this.detailGui = detailGui;
    }

    @Override
    public void open(Player player) {
        open(player, player.getUniqueId(), 0);
    }

    /** Shows the viewer the page they were last on, for the back button. */
    public void reopen(Player viewer) {
        open(viewer, playerTargets.getOrDefault(viewer.getUniqueId(), viewer.getUniqueId()),
            playerPages.getOrDefault(viewer.getUniqueId(), 0));
    }

    public void open(Player player, int page) {
        open(player, player.getUniqueId(), page);
    }
    
    /**
     * Open the history GUI for a viewer showing the target player's history.
     * viewer - the player who will see the GUI
     * targetUuid - the UUID of the player whose history to display
     * page - 0-based page index
     */
    public void open(Player viewer, java.util.UUID targetUuid, int page) {
        if (page < 0) page = 0;
        playerPages.put(viewer.getUniqueId(), page);
        playerTargets.put(viewer.getUniqueId(), targetUuid);

        // Title may include target placeholder
        String targetName = org.bukkit.Bukkit.getOfflinePlayer(targetUuid).getName();
        if (targetName == null) targetName = targetUuid.toString();
        Map<String, String> titlePh = MessageUtil.placeholders().add("target", targetName).add("page", String.valueOf(page + 1)).build();
        String invTitle = messages.getMessage("gui-history-title", titlePh);
        if (invTitle == null || invTitle.isEmpty()) {
            invTitle = title;
        }

        Inventory inv = createInventory(viewer, invTitle, size);

        // Fill background with decorative panes for polish
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        fillerMeta.setDisplayName(" ");
        filler.setItemMeta(fillerMeta);
        for (int s = 0; s < size; s++) {
            inv.setItem(s, filler);
        }

        Map<Integer, PayoutRecord> slotMap = new HashMap<>();
        playerSlotMap.put(viewer.getUniqueId(), slotMap);

        int total = bountyManager.getPayoutHistorySize(targetUuid);
        if (total == 0) {
            ItemStack no = new ItemStack(Material.BARRIER);
            ItemMeta meta = no.getItemMeta();
            meta.setDisplayName(messages.getMessage("no-history"));
            meta.setLore(messages.getMessageList("gui-history-empty-lore"));
            no.setItemMeta(meta);
            inv.setItem(Math.min(22, size - 10), no);
            registerOpenInventory(viewer.getUniqueId(), inv);
            viewer.openInventory(inv);
            clearCursorAndResync(viewer);
            return;
        }

        // Fetch page from manager (manager uses 1-based pages)
        List<PayoutRecord> records = bountyManager.getPayoutHistoryPage(targetUuid, page + 1, itemsPerPage);
        for (int slot = 0; slot < records.size(); slot++) {
            PayoutRecord r = records.get(slot);
            inv.setItem(slot, createHistoryItem(r));
            slotMap.put(slot, r);
        }

        // Navigation buttons
        if (page > 0) {
            inv.setItem(size - 9, createNavigationItem(Material.ARROW, messages.getMessage("gui-previous-page")));
        }

        int maxPage = Math.max(0, (total - 1) / itemsPerPage);
        if (page < maxPage) {
            inv.setItem(size - 1, createNavigationItem(Material.ARROW, messages.getMessage("gui-next-page")));
        }

        inv.setItem(size - 5, createNavigationItem(Material.BARRIER, messages.getMessage("gui-close")));

        registerOpenInventory(viewer.getUniqueId(), inv);
        viewer.openInventory(inv);
        clearCursorAndResync(viewer);
    }

    private ItemStack createHistoryItem(PayoutRecord record) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(record.getTargetUuid());
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        setSkullOwner(meta, target);
        hideVanillaTooltip(meta);

        String name = target.getName() != null ? target.getName() : record.getTargetUuid().toString();
        meta.setDisplayName(messages.getMessage("gui-bounty-item-name",
            MessageUtil.placeholders().add("target", name).build()));

        String dateFormat = ((org.bukkit.plugin.java.JavaPlugin) plugin).getConfig().getString("gui.history.date-format", "yyyy-MM-dd HH:mm");
        String date = new java.text.SimpleDateFormat(dateFormat).format(new java.util.Date(record.getTime()));
        Map<String, String> ph = MessageUtil.placeholders()
            .add("date", date)
            .add("target", name)
            .add("amount", currency.format(record.getAmount()))
            .build();

        java.util.List<String> lore = messages.getMessageList("gui-history-item-lore", ph);
        if (lore.isEmpty()) {
            lore = java.util.Collections.singletonList(messages.getMessage("history-entry", ph));
        }
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createNavigationItem(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }

    @Override
    protected void handleClick(Player player, int slot, ItemStack clicked) {
        int page = playerPages.getOrDefault(player.getUniqueId(), 0);
        Map<Integer, PayoutRecord> slotMap = playerSlotMap.get(player.getUniqueId());
        if (slotMap != null && slotMap.containsKey(slot)) {
            PayoutRecord rec = slotMap.get(slot);
            // If an active bounty exists for the target, open the bounty info GUI
            java.util.Optional<com.github.ezplugins.ezbounty.model.Bounty> maybe = bountyManager.getBounty(rec.getTargetUuid());
            if (maybe.isPresent() && infoGui != null) {
                infoGui.open(player, maybe.get());
                return;
            }

            // If no active bounty, open the payout detail GUI if available
            if (detailGui != null) {
                detailGui.open(player, rec);
                return;
            }

            // Otherwise just resync cursor to avoid desync
            clearCursorAndResync(player);
            return;
        }

        UUID target = playerTargets.getOrDefault(player.getUniqueId(), player.getUniqueId());
        if (slot == size - 9 && page > 0) {
            open(player, target, page - 1);
        } else if (slot == size - 1) {
            int total = bountyManager.getPayoutHistorySize(target);
            int maxPage = Math.max(0, (total - 1) / itemsPerPage);
            if (page < maxPage) open(player, target, page + 1);
        } else if (slot == size - 5) {
            player.closeInventory();
        }
    }
}
