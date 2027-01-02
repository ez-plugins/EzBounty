package com.github.ezplugins.ezbounty.gui;

import com.github.ezplugins.ezbounty.util.SchedulerCompat;
import com.github.ezplugins.ezbounty.service.BountyService;
import com.github.ezplugins.ezbounty.util.Amounts;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.Map;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple interactive GUI for creating bounties. Uses chat prompts to collect target and amount.
 */
public class CreateBountyGUI extends BaseGUI {
    private final BountyService service;
    private final PlayerLookup players;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    // Chat arrives off the main thread, and Folia has several main threads
    private final Map<UUID, String> pendingTarget = new ConcurrentHashMap<>();
    private final Map<UUID, Double> pendingAmount = new ConcurrentHashMap<>();
    // awaiting state: "target" or "amount"
    private final Map<UUID, String> awaiting = new ConcurrentHashMap<>();

    private static final int SIZE = 27;
    private static final int SLOT_TARGET = 11;
    private static final int SLOT_AMOUNT = 13;
    private static final int SLOT_CONFIRM = 15;
    private static final int SLOT_CANCEL = 17;

    public CreateBountyGUI(Plugin plugin, BountyService service, PlayerLookup players,
                           MessageUtil messages, CurrencyUtil currency) {
        super(plugin);
        this.service = service;
        this.players = players;
        this.messages = messages;
        this.currency = currency;
    }

    @Override
    public void open(Player player) {
        String title = plugin.getConfig().getString("gui.create.title", "Create Bounty");
        Inventory inv = createInventory(player, title, SIZE);
        UUID id = player.getUniqueId();
        String currentTarget = pendingTarget.get(id);
        Double currentAmount = pendingAmount.get(id);

        // Target input
        ItemStack target = new ItemStack(Material.PAPER);
        ItemMeta tm = target.getItemMeta();
        if (currentTarget == null || currentTarget.isEmpty()) {
            tm.setDisplayName(messages.getMessage("gui-create-target", MessageUtil.placeholders().add("target", "").build()));
        } else {
            tm.setDisplayName(messages.getMessage("gui-create-target-selected", MessageUtil.placeholders().add("target", currentTarget).build()));
        }
        target.setItemMeta(tm);
        inv.setItem(SLOT_TARGET, target);

        // Amount input
        ItemStack amount = new ItemStack(Material.PAPER);
        ItemMeta am = amount.getItemMeta();
        if (currentAmount == null) {
            am.setDisplayName(messages.getMessage("gui-create-amount", MessageUtil.placeholders().add("amount", "").build()));
        } else {
            am.setDisplayName(messages.getMessage("gui-create-amount-selected", MessageUtil.placeholders().add("amount", currency.format(currentAmount)).build()));
        }
        amount.setItemMeta(am);
        inv.setItem(SLOT_AMOUNT, amount);

        // Confirm
        ItemStack confirm = new ItemStack(Material.GREEN_STAINED_GLASS_PANE);
        ItemMeta cm = confirm.getItemMeta();
        cm.setDisplayName(messages.getMessage("gui-create-confirm", null));
        confirm.setItemMeta(cm);
        inv.setItem(SLOT_CONFIRM, confirm);

        // Cancel
        ItemStack cancel = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta xm = cancel.getItemMeta();
        xm.setDisplayName(messages.getMessage("gui-create-cancel", null));
        cancel.setItemMeta(xm);
        inv.setItem(SLOT_CANCEL, cancel);

        registerOpenInventory(player.getUniqueId(), inv);
        player.openInventory(inv);
    }

    @Override
    protected void handleClick(Player player, int slot, ItemStack clicked) {
        UUID id = player.getUniqueId();
        if (slot == SLOT_TARGET) {
            // prompt for target in chat
            awaiting.put(id, "target");
            player.closeInventory();
            messages.send(player, "gui-create-target-prompt");
            return;
        }

        if (slot == SLOT_AMOUNT) {
            awaiting.put(id, "amount");
            player.closeInventory();
            messages.send(player, "gui-create-amount-prompt");
            return;
        }

        if (slot == SLOT_CANCEL) {
            pendingTarget.remove(id);
            pendingAmount.remove(id);
            awaiting.remove(id);
            player.closeInventory();
            messages.send(player, "gui-create-cancelled");
            return;
        }

        if (slot == SLOT_CONFIRM) {
            String targetName = pendingTarget.get(id);
            Double amount = pendingAmount.get(id);

            if (targetName == null || targetName.isEmpty()) {
                messages.send(player, "gui-create-missing-target");
                return;
            }
            if (amount == null) {
                messages.send(player, "gui-create-missing-amount");
                return;
            }

            OfflinePlayer target = players.find(targetName).orElse(null);
            if (target == null) {
                messages.send(player, "player-never-joined", MessageUtil.placeholders().add("player", targetName).build());
                return;
            }

            String name = target.getName() != null ? target.getName() : targetName;
            if (service.place(player, target, name, amount, false)) {
                pendingTarget.remove(id);
                pendingAmount.remove(id);
                awaiting.remove(id);
                player.closeInventory();
            }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        pendingTarget.remove(id);
        pendingAmount.remove(id);
        awaiting.remove(id);
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        String mode = awaiting.get(id);
        if (mode == null) return;
        event.setCancelled(true);
        String message = event.getMessage().trim();
        if (mode.equals("target")) {
            pendingTarget.put(id, message);
            awaiting.remove(id);
            SchedulerCompat.runForEntity(plugin, player, () -> open(player));
            messages.send(player, "gui-create-target-set", MessageUtil.placeholders().add("target", message).build());
            return;
        }
        if (mode.equals("amount")) {
            // Accept common currency input (commas, currency symbols) and parse safely
            String cleaned = message.replace(",", "").replaceAll("[^0-9.\\-]", "");
            OptionalDouble amount = Amounts.parse(cleaned, currency.getDecimalPlaces());
            if (amount.isEmpty()) {
                messages.send(player, "bounty-invalid-amount");
                return;
            }
            pendingAmount.put(id, amount.getAsDouble());
            awaiting.remove(id);
            SchedulerCompat.runForEntity(plugin, player, () -> open(player));
            messages.send(player, "gui-create-amount-set",
                MessageUtil.placeholders().add("amount", currency.format(amount.getAsDouble())).build());
        }
    }
}
