package com.github.ezplugins.ezbounty.gui;

import com.github.ezplugins.ezbounty.util.SchedulerCompat;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Simple interactive GUI for creating bounties. Uses chat prompts to collect target and amount.
 */
public class CreateBountyGUI extends BaseGUI {
    private final BountyManager bountyManager;
    private final Economy economy;
    private final MessageUtil messages;
    private final CurrencyUtil currency;

    private final Map<UUID, String> pendingTarget = new HashMap<>();
    private final Map<UUID, Double> pendingAmount = new HashMap<>();
    // awaiting state: "target" or "amount"
    private final Map<UUID, String> awaiting = new HashMap<>();

    private static final int SIZE = 27;
    private static final int SLOT_TARGET = 11;
    private static final int SLOT_AMOUNT = 13;
    private static final int SLOT_CONFIRM = 15;
    private static final int SLOT_CANCEL = 17;

    public CreateBountyGUI(Plugin plugin, BountyManager bountyManager, Economy economy,
                           MessageUtil messages, CurrencyUtil currency) {
        super(plugin);
        this.bountyManager = bountyManager;
        this.economy = economy;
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
            // Validate and perform create
            if (!player.hasPermission("ezbounty.create")) {
                messages.send(player, "no-permission");
                return;
            }

            String targetName = pendingTarget.get(id);
            Double amt = pendingAmount.get(id);

            if (targetName == null || targetName.isEmpty()) {
                messages.send(player, "gui-create-missing-target");
                return;
            }
            if (amt == null) {
                messages.send(player, "gui-create-missing-amount");
                return;
            }

            @SuppressWarnings("deprecation")
            OfflinePlayer target = Bukkit.getOfflinePlayer(targetName);
            if (!target.hasPlayedBefore() && !target.isOnline()) {
                messages.send(player, "player-never-joined", MessageUtil.placeholders().add("player", targetName).build());
                return;
            }

            if (target.getUniqueId().equals(player.getUniqueId()) &&
                !plugin.getConfig().getBoolean("bounty.allow-self-bounty", false)) {
                messages.send(player, "bounty-self-not-allowed");
                return;
            }

            double minAmount = plugin.getConfig().getDouble("bounty.min-amount", 100.0);
            double maxAmount = plugin.getConfig().getDouble("bounty.max-amount", -1);
            if (amt < minAmount) {
                messages.send(player, "bounty-too-low", MessageUtil.placeholders().add("min", currency.format(minAmount)).build());
                return;
            }
            if (maxAmount > 0 && amt > maxAmount) {
                messages.send(player, "bounty-too-high", MessageUtil.placeholders().add("max", currency.format(maxAmount)).build());
                return;
            }

            int cooldown = plugin.getConfig().getInt("bounty.create-cooldown", 60);
            if (bountyManager.isOnCooldown(player.getUniqueId(), cooldown)) {
                long remaining = bountyManager.getRemainingCooldown(player.getUniqueId(), cooldown);
                messages.send(player, "cooldown-active", MessageUtil.placeholders().add("time", String.valueOf(remaining)).build());
                return;
            }

            double currentTotal = bountyManager.getTotalBounty(target.getUniqueId());
            double maxTotal = plugin.getConfig().getDouble("bounty.max-total-per-player", -1);
            if (maxTotal > 0 && (currentTotal + amt) > maxTotal) {
                messages.send(player, "bounty-total-too-high", MessageUtil.placeholders().add("max", currency.format(maxTotal)).build());
                return;
            }

            // Attempt economy withdraw on main thread
            if (!economy.has(player, amt)) {
                messages.send(player, "insufficient-funds", MessageUtil.placeholders().add("amount", currency.format(amt)).build());
                return;
            }

            economy.withdrawPlayer(player, amt);

            boolean isNew = !bountyManager.hasBounty(target.getUniqueId());
            bountyManager.createOrAddBounty(target.getUniqueId(), player.getUniqueId(), amt)
                .whenComplete((res, ex) -> {
                    // schedule UI updates on main thread
                    SchedulerCompat.runForEntity(plugin, player, () -> {
                        if (ex != null) {
                            messages.send(player, "gui-create-failure");
                        } else {
                            bountyManager.setCooldown(player.getUniqueId());
                            if (isNew) {
                                messages.send(player, "bounty-created", MessageUtil.placeholders().add("amount", currency.format(amt)).add("target", target.getName()).build());
                                if (plugin.getConfig().getBoolean("bounty.announce-create", true)) {
                                    String broadcast = messages.getMessage("bounty-created-broadcast", MessageUtil.placeholders().add("player", player.getName()).add("amount", currency.format(amt)).add("target", target.getName()).build());
                                    Bukkit.broadcastMessage(broadcast);
                                }
                            } else {
                                double newTotal = bountyManager.getTotalBounty(target.getUniqueId());
                                messages.send(player, "bounty-added", MessageUtil.placeholders().add("amount", currency.format(amt)).add("target", target.getName()).add("total", currency.format(newTotal)).build());
                                if (plugin.getConfig().getBoolean("bounty.announce-create", true)) {
                                    String broadcast = messages.getMessage("bounty-added-broadcast", MessageUtil.placeholders().add("player", player.getName()).add("amount", currency.format(amt)).add("target", target.getName()).add("total", currency.format(newTotal)).build());
                                    Bukkit.broadcastMessage(broadcast);
                                }
                            }
                        }
                        // cleanup pending state
                        pendingTarget.remove(id);
                        pendingAmount.remove(id);
                        awaiting.remove(id);
                    });
                });

            player.closeInventory();
        }
    }

    @EventHandler
    public void onPlayerChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        if (!awaiting.containsKey(id)) return;
        String mode = awaiting.get(id);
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
            if (cleaned.isEmpty()) {
                messages.send(player, "bounty-invalid-amount");
                return;
            }
            try {
                double amt = Double.parseDouble(cleaned);
                pendingAmount.put(id, amt);
                awaiting.remove(id);
                SchedulerCompat.runForEntity(plugin, player, () -> open(player));
                messages.send(player, "gui-create-amount-set", MessageUtil.placeholders().add("amount", currency.format(amt)).build());
            } catch (NumberFormatException e) {
                messages.send(player, "bounty-invalid-amount");
            }
        }
    }
}
