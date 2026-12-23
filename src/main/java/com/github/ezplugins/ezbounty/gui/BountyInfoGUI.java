package com.github.ezplugins.ezbounty.gui;

import org.bukkit.plugin.java.JavaPlugin;
import com.github.ezplugins.ezbounty.model.Bounty;
import com.github.ezplugins.ezbounty.tracker.TrackerManager;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import com.github.ezplugins.ezbounty.util.SchedulerCompat;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * GUI showing detailed info for a single bounty.
 */
public class BountyInfoGUI extends BaseGUI {
    private final MessageUtil messages;
    private final CurrencyUtil currency;
    private final JavaPlugin plugin;
    private final BountyListGUI listGui;
    private final Map<UUID, UUID> viewedTargets = new ConcurrentHashMap<>();
    private TrackerManager tracker;

    private static final int TRACK_SLOT = 15;

    public BountyInfoGUI(JavaPlugin plugin, MessageUtil messages, CurrencyUtil currency, BountyListGUI listGui) {
        super(plugin);
        this.plugin = plugin;
        this.messages = messages;
        this.currency = currency;
        this.listGui = listGui;
    }

    public void setTracker(TrackerManager tracker) {
        this.tracker = tracker;
    }

    public void open(Player player, Bounty bounty) {
        Inventory inv = createInventory(player, messages.getMessage("gui-info-title"), 27);

        OfflinePlayer target = Bukkit.getOfflinePlayer(bounty.getTargetUuid());

        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta skullMeta = (SkullMeta) skull.getItemMeta();
        setSkullOwner(skullMeta, target);
        hideVanillaTooltip(skullMeta);
        String targetName = target.getName() != null ? target.getName() : "Unknown";
        skullMeta.setDisplayName(messages.getMessage("gui-info-target",
            MessageUtil.placeholders().add("target", targetName).build()));

        List<String> skullLore = new ArrayList<>();
        skullLore.add(messages.getMessage("gui-info-amount",
            MessageUtil.placeholders().add("amount", currency.format(bounty.getTotalAmount())).build()));
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm");
        skullLore.add(messages.getMessage("gui-info-created",
            MessageUtil.placeholders().add("date", sdf.format(new Date(bounty.getCreatedTime()))).build()));
        if (bounty.getExpiryTime() > 0) {
            skullLore.add(messages.getMessage("gui-info-expires",
                MessageUtil.placeholders().add("date", formatRelativeTime(bounty.getExpiryTime())).build()));
        }
        skullMeta.setLore(skullLore);
        skull.setItemMeta(skullMeta);
        inv.setItem(13, skull);

        ItemStack paper = new ItemStack(Material.PAPER);
        ItemMeta paperMeta = paper.getItemMeta();
        paperMeta.setDisplayName(messages.getMessage("gui-info-contributors"));
        List<String> contribLore = new ArrayList<>();
        for (Map.Entry<UUID, Double> e : bounty.getContributors().entrySet()) {
            OfflinePlayer p = Bukkit.getOfflinePlayer(e.getKey());
            String name = p.getName() != null ? p.getName() : "Unknown";
            contribLore.add(messages.getMessage("gui-info-contributor-entry",
                MessageUtil.placeholders().add("player", name).add("amount", currency.format(e.getValue())).build()));
        }
        if (contribLore.isEmpty()) {
            contribLore.add(messages.getMessage("gui-info-no-contributors"));
        }
        paperMeta.setLore(contribLore);
        paper.setItemMeta(paperMeta);
        inv.setItem(22, paper);

        viewedTargets.put(player.getUniqueId(), bounty.getTargetUuid());
        if (canTrack(player, bounty.getTargetUuid())) {
            ItemStack compass = new ItemStack(Material.COMPASS);
            ItemMeta compassMeta = compass.getItemMeta();
            compassMeta.setDisplayName(messages.getMessage("gui-info-track"));
            compassMeta.setLore(List.of(messages.getMessage("gui-info-track-price",
                MessageUtil.placeholders().add("price", currency.format(tracker.settings().price())).build())));
            compass.setItemMeta(compassMeta);
            inv.setItem(TRACK_SLOT, compass);
        }

        // Back button (bottom-right)
        ItemStack back = new ItemStack(Material.ARROW);
        ItemMeta backMeta = back.getItemMeta();
        backMeta.setDisplayName(messages.getMessage("gui-previous-page"));
        back.setItemMeta(backMeta);
        inv.setItem(inv.getSize() - 1, back);

        // Open immediately in tests; schedule only cursor clear/resync to avoid client desync
        registerOpenInventory(player.getUniqueId(), inv);
        player.openInventory(inv);
        clearCursorAndResync(player);
    }

    @Override
    protected void handleClick(Player player, int slot, ItemStack clicked) {
        // Back button: open the list GUI
        if (slot == (27 - 1)) {
            clearCursorAndResync(player);
            // open list on next tick to avoid client desync
            SchedulerCompat.runForEntity(plugin, player, () -> listGui.open(player));
            return;
        }
        UUID targetId = viewedTargets.get(player.getUniqueId());
        if (slot == TRACK_SLOT && targetId != null && canTrack(player, targetId)) {
            String name = Bukkit.getOfflinePlayer(targetId).getName();
            SchedulerCompat.runForEntity(plugin, player, () -> {
                player.closeInventory();
                tracker.start(player, targetId, name != null ? name : "Unknown");
            });
        }
        // Otherwise read-only
    }

    private boolean canTrack(Player player, UUID targetId) {
        return tracker != null && tracker.settings().enabled()
            && player.hasPermission(TrackerManager.PERMISSION)
            && !player.getUniqueId().equals(targetId);
    }

    @Override
    public void open(Player player) {
        // Not used; info GUI is opened via open(player, bounty)
    }

    private String formatRelativeTime(long epochMs) {
        long now = System.currentTimeMillis();
        long diff = epochMs - now;
        if (diff <= 0) return "Expired";
        long seconds = diff / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;
        if (days > 0) return days + "d " + (hours % 24) + "h";
        if (hours > 0) return hours + "h " + (minutes % 60) + "m";
        if (minutes > 0) return minutes + "m";
        return seconds + "s";
    }
}
