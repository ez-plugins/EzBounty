package com.github.ezplugins.ezbounty.gui;

import org.bukkit.plugin.java.JavaPlugin;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.event.inventory.InventoryCloseEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GUI for viewing all active bounties with sorting support.
 */
public class BountyListGUI extends BaseGUI {

    public enum SortOrder {
        AMOUNT_DESC("Highest Amount"),
        AMOUNT_ASC("Lowest Amount"),
        TIME_DESC("Newest First"),
        TIME_ASC("Oldest First");

        private final String label;
        SortOrder(String label) { this.label = label; }
        public String getLabel() { return label; }
        public SortOrder next() {
            SortOrder[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    private final BountyManager bountyManager;
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final int itemsPerPage;
    private final String title;
    private final int size;
    private final Map<UUID, Integer> playerPages = new ConcurrentHashMap<>();
    private final Map<UUID, Map<Integer, Bounty>> playerSlotMap = new ConcurrentHashMap<>();
    private final Map<UUID, SortOrder> playerSortOrders = new ConcurrentHashMap<>();

    private BountyInfoGUI infoGui;

    public BountyListGUI(JavaPlugin plugin, BountyManager bountyManager,
                         MessageUtil messages, CurrencyUtil currency) {
        super(plugin);
        this.bountyManager = bountyManager;
        this.messages = messages;
        this.currency = currency;
        this.infoGui = null;
        this.title = ChatColor.translateAlternateColorCodes('&',
            plugin.getConfig().getString("gui.list.title", "&6&lActive Bounties"));
        // The bottom row holds the buttons, so there have to be at least two rows
        this.size = Math.max(2, Math.min(6, plugin.getConfig().getInt("gui.list.size", 54) / 9)) * 9;
        this.itemsPerPage = Math.max(1, Math.min(size - 9, plugin.getConfig().getInt("gui.list.items-per-page", 45)));
    }

    public void setInfoGui(BountyInfoGUI infoGui) {
        this.infoGui = infoGui;
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) return;
        Player player = (Player) event.getPlayer();
        if (isCurrentInventory(player, event.getInventory())) {
            playerSlotMap.remove(player.getUniqueId());
        }
        super.onInventoryClose(event);
    }

    @Override
    public void open(Player player) {
        open(player, 0);
    }

    public void open(Player player, int requestedPage) {
        // Bounties may have gone since the page was chosen
        int lastPage = Math.max(0, (bountyManager.getAllBounties().size() - 1) / itemsPerPage);
        int page = Math.max(0, Math.min(requestedPage, lastPage));
        playerPages.put(player.getUniqueId(), page);
        SortOrder sortOrder = playerSortOrders.computeIfAbsent(player.getUniqueId(), k -> SortOrder.AMOUNT_DESC);

        Inventory inventory = createInventory(title, size);
        Map<Integer, Bounty> slotMap = new HashMap<>();
        playerSlotMap.put(player.getUniqueId(), slotMap);

        Collection<Bounty> bounties = bountyManager.getAllBounties();

        if (bounties.isEmpty()) {
            ItemStack noBounties = new ItemStack(Material.BARRIER);
            ItemMeta meta = noBounties.getItemMeta();
            meta.setDisplayName(messages.getMessage("gui-no-bounties-item"));
            meta.setLore(messages.getMessageList("gui-no-bounties-lore"));
            noBounties.setItemMeta(meta);
            inventory.setItem(Math.min(22, size - 10), noBounties);
        } else {
            List<Bounty> bountyList = new ArrayList<>(bounties);
            sortBounties(bountyList, sortOrder);

            int startIndex = page * itemsPerPage;
            int endIndex = Math.min(startIndex + itemsPerPage, bountyList.size());

            for (int i = startIndex; i < endIndex; i++) {
                Bounty bounty = bountyList.get(i);
                int slot = i - startIndex;
                inventory.setItem(slot, createBountyItem(bounty));
                slotMap.put(slot, bounty);
            }

            // Navigation buttons
            if (page > 0) {
                inventory.setItem(size - 9, createNavigationItem(Material.ARROW,
                    messages.getMessage("gui-previous-page")));
            }
            if (endIndex < bountyList.size()) {
                inventory.setItem(size - 1, createNavigationItem(Material.ARROW,
                    messages.getMessage("gui-next-page")));
            }
        }

        // Sort button (always visible)
        inventory.setItem(size - 7, createSortButton(sortOrder));
        // Close button
        inventory.setItem(size - 5, createNavigationItem(Material.BARRIER,
            messages.getMessage("gui-close")));

        registerOpenInventory(player.getUniqueId(), inventory);
        player.openInventory(inventory);
    }

    private void sortBounties(List<Bounty> list, SortOrder order) {
        switch (order) {
            case AMOUNT_DESC: list.sort(Comparator.comparingDouble(Bounty::getTotalAmount).reversed()); break;
            case AMOUNT_ASC:  list.sort(Comparator.comparingDouble(Bounty::getTotalAmount)); break;
            case TIME_DESC:   list.sort(Comparator.comparingLong(Bounty::getCreatedTime).reversed()); break;
            case TIME_ASC:    list.sort(Comparator.comparingLong(Bounty::getCreatedTime)); break;
        }
    }

    private ItemStack createBountyItem(Bounty bounty) {
        OfflinePlayer target = Bukkit.getOfflinePlayer(bounty.getTargetUuid());
        ItemStack item = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) item.getItemMeta();
        setSkullOwner(meta, target);
        hideVanillaTooltip(meta);

        meta.setDisplayName(messages.getMessage("gui-bounty-item-name",
            MessageUtil.placeholders()
                .add("target", target.getName() != null ? target.getName() : "Unknown")
                .build()));

        meta.setLore(messages.getMessageList("gui-bounty-item-lore",
            MessageUtil.placeholders()
                .add("amount", currency.format(bounty.getTotalAmount()))
                .add("count", String.valueOf(bounty.getContributorCount()))
                .build()));

        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createSortButton(SortOrder order) {
        ItemStack item = new ItemStack(Material.HOPPER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(messages.getMessage("gui-sort-button-name",
            MessageUtil.placeholders().add("sort", order.getLabel()).build()));
        meta.setLore(messages.getMessageList("gui-sort-button-lore"));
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
        Map<Integer, Bounty> slotMap = playerSlotMap.get(player.getUniqueId());

        if (slotMap != null && slotMap.containsKey(slot)) {
            Bounty bounty = slotMap.get(slot);
            if (infoGui != null) infoGui.open(player, bounty);
            return;
        }

        if (slot == size - 7) {
            // Cycle sort order
            SortOrder current = playerSortOrders.getOrDefault(player.getUniqueId(), SortOrder.AMOUNT_DESC);
            playerSortOrders.put(player.getUniqueId(), current.next());
            open(player, 0);
        } else if (slot == size - 9 && page > 0) {
            open(player, page - 1);
        } else if (slot == size - 1) {
            Collection<Bounty> bounties = bountyManager.getAllBounties();
            int maxPage = (bounties.size() - 1) / itemsPerPage;
            if (page < maxPage) open(player, page + 1);
        } else if (slot == size - 5) {
            player.closeInventory();
        }
    }
}

