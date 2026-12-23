package com.github.ezplugins.ezbounty.gui;

import com.github.ezplugins.ezbounty.util.SchedulerCompat;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.OfflinePlayer;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.plugin.Plugin;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.InventoryHolder;
import java.util.ArrayList;
import java.util.Set;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.bukkit.ChatColor;

/**
 * Base class for GUI management.
 */
public abstract class BaseGUI implements Listener, InventoryHolder {
    protected final Plugin plugin;
    protected final Map<UUID, Inventory> openInventories = new HashMap<>();
    // Note: inventories created by this BaseGUI will use the GUI instance as their InventoryHolder.
    
    public BaseGUI(Plugin plugin) {
        this.plugin = plugin;
        this.plugin.getServer().getPluginManager().registerEvents(this, (org.bukkit.plugin.Plugin) plugin);
    }
    
    /**
     * Open the GUI for a player.
     */
    public abstract void open(Player player);
    
    /**
     * Handle a click in the GUI.
     */
    protected abstract void handleClick(Player player, int slot, ItemStack clicked);
    
    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getWhoClicked();
        Inventory tracked = openInventories.get(player.getUniqueId());

        // Determine if this click belongs to this GUI by checking InventoryHolder.
        Inventory top = event.getView().getTopInventory();
        Inventory clickedInv = event.getClickedInventory();

        boolean isGuiClick = false;

        if (top != null && top.getHolder() == this) {
            isGuiClick = true;
            tracked = top;
        } else if (clickedInv != null && clickedInv.getHolder() == this) {
            isGuiClick = true;
            tracked = clickedInv;
        } else if (tracked != null) {
            int raw = event.getRawSlot();
            if (raw >= 0 && raw < tracked.getSize()) {
                isGuiClick = true;
            }
        }

        if (!isGuiClick) return;
        // Use reference equality checks (==) against tracked inventories and their sizes.

        // Cancel all GUI interactions to prevent item pickup/movement
        event.setCancelled(true);

        // If the click produced or involved a cursor item or a risky action, clear cursor and resync
        InventoryAction action = event.getAction();
        ClickType clickType = event.getClick();

        boolean risky = action == InventoryAction.MOVE_TO_OTHER_INVENTORY
                || action == InventoryAction.HOTBAR_MOVE_AND_READD
                || action == InventoryAction.HOTBAR_SWAP
                || action == InventoryAction.SWAP_WITH_CURSOR
                || clickType == ClickType.NUMBER_KEY
                || clickType == ClickType.DOUBLE_CLICK;

        if (event.getCurrentItem() == null) {
            // Nothing actionable
            if (event.getCursor() != null || risky) {
                // clear cursor and resync client next tick
                SchedulerCompat.runForEntity(plugin, player, () -> {
                    ((HumanEntity) player).setItemOnCursor(null);
                    player.updateInventory();
                });
            }
            return;
        }

        if (event.getCursor() != null || risky) {
            SchedulerCompat.runForEntity(plugin, player, () -> {
                ((HumanEntity) player).setItemOnCursor(null);
                player.updateInventory();
            });
        }

        // Use raw slot index so handlers receive slots matching top inventory layout
        handleClick(player, event.getRawSlot(), event.getCurrentItem());
    }

    @Override
    public Inventory getInventory() {
        return null;
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();
        Inventory inventory = openInventories.get(player.getUniqueId());
        if (inventory == null) return;

        // If any dragged raw slot falls inside the GUI inventory, cancel the drag
        Set<Integer> rawSlots = event.getRawSlots();
        for (int raw : rawSlots) {
            if (raw >= 0 && raw < inventory.getSize()) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onInventoryMoveItem(InventoryMoveItemEvent event) {
        if (event.getDestination() == null) return;
        // Cancel automated transfers into any GUI inventory (holder-based)
        if (event.getDestination().getHolder() instanceof BaseGUI) {
            event.setCancelled(true);
        }
    }
    
    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player)) {
            return;
        }
        
        Player player = (Player) event.getPlayer();
        // remove mapping for this player
        unregisterOpenInventory(player.getUniqueId());
    }
    
    /**
     * Hides vanilla-generated tooltip lines (attribute modifiers such as "+6 Attack Damage",
     * and the extra profile line newer clients add to player heads) so GUI items only show
     * the plugin's own text.
     */
    /**
     * Sets the owner of a player head. Uses a profile that carries the player's name when it
     * is known: a name-less profile makes recent clients add a stray "Dynamic" line to the
     * tooltip. Falls back to {@link SkullMeta#setOwningPlayer} when the name is unknown.
     */
    protected static void setSkullOwner(SkullMeta meta, OfflinePlayer player) {
        String name = player.getName();
        if (name == null) {
            meta.setOwningPlayer(player);
            return;
        }
        PlayerProfile profile = Bukkit.createPlayerProfile(player.getUniqueId(), name);
        meta.setOwnerProfile(profile);
    }

    protected static void hideVanillaTooltip(ItemMeta meta) {
        if (meta == null) return;
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
    }

    protected Inventory createInventory(String title, int size) {
        String safeTitle = title == null ? "" : ChatColor.translateAlternateColorCodes('&', title);
        return Bukkit.createInventory(this, size, safeTitle);
    }

    /**
     * Create an inventory owned by a specific HumanEntity. Prefer using this for GUI inventories.
     */
    protected Inventory createInventory(HumanEntity owner, String title, int size) {
        // Create an inventory whose holder is this GUI instance. The "owner" parameter
        // is kept for compatibility but does not become the inventory holder.
        String safeTitle = title == null ? "" : ChatColor.translateAlternateColorCodes('&', title);
        return Bukkit.createInventory(this, size, safeTitle);
    }

    /**
     * Register an opened inventory for a player and mark this GUI as its owner.
     */
    protected void registerOpenInventory(java.util.UUID playerId, Inventory inv) {
        openInventories.put(playerId, inv);
    }

    /**
     * Unregister an opened inventory for a player and remove owner mapping.
     */
    protected void unregisterOpenInventory(java.util.UUID playerId) {
        Inventory inv = openInventories.remove(playerId);
        if (inv != null) {
            // nothing else to do; holder-based ownership avoids static maps
        }
    }

    /**
     * Clear any open inventories for this GUI and attempt to close them for players.
     * Call from plugin shutdown to avoid lingering references.
     */
    public void cleanup() {
        for (UUID id : new ArrayList<>(openInventories.keySet())) {
            Player p = plugin.getServer().getPlayer(id);
            if (p != null && p.getOpenInventory() != null) {
                p.closeInventory();
            }
        }
        openInventories.clear();
    }

    /**
     * Helper to clear the player's cursor and resync client-side inventory on the next tick.
     */
    protected void clearCursorAndResync(Player player) {
        SchedulerCompat.runForEntity(plugin, player, () -> {
            ((HumanEntity) player).setItemOnCursor(null);
            player.updateInventory();
        });
    }
}
