package com.github.ezplugins.ezbounty.util;

import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;

/**
 * Scheduler abstraction that routes task scheduling to either the standard
 * {@link org.bukkit.scheduler.BukkitScheduler Bukkit} scheduler or the Folia
 * region-based schedulers, depending on the detected runtime.
 *
 * <h2>Detection</h2>
 * Folia is identified by the presence of
 * {@code io.papermc.paper.threadedregions.RegionizedServer} on the class-path.
 * When that class is absent, all calls delegate to the Bukkit scheduler as usual.
 *
 * <h2>Usage</h2>
 * <pre>{@code
 * // one-shot main-thread task
 * SchedulerCompat.runTask(plugin, () -> player.sendMessage("Hello"));
 *
 * // repeating async task
 * SchedulerCompat.runTaskTimerAsync(plugin, this::autoSave, 0L, 6000L);
 * }</pre>
 */
public final class SchedulerCompat {

    /** {@code true} when running inside a Folia server. */
    public static final boolean IS_FOLIA;

    static {
        boolean folia;
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            folia = true;
        } catch (ClassNotFoundException ignored) {
            folia = false;
        }
        IS_FOLIA = folia;
    }

    private SchedulerCompat() {}

    // ── main-thread tasks ────────────────────────────────────────────────────

    /**
     * Schedules a one-shot task on the main thread (or global-region thread on Folia).
     *
     * @param plugin owning plugin
     * @param task   task to execute
     */
    public static void runTask(Plugin plugin, Runnable task) {
        if (IS_FOLIA) {
            plugin.getServer().getGlobalRegionScheduler().run(plugin, t -> task.run());
        } else {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }

    /**
     * Schedules a repeating task on the main thread (or global-region thread on Folia).
     *
     * @param plugin      owning plugin
     * @param task        task to execute
     * @param delayTicks  initial delay in ticks
     * @param periodTicks repeat period in ticks
     */
    public static void runTaskTimer(Plugin plugin, Runnable task, long delayTicks, long periodTicks) {
        if (IS_FOLIA) {
            plugin.getServer().getGlobalRegionScheduler()
                .runAtFixedRate(plugin, t -> task.run(), Math.max(1L, delayTicks), periodTicks);
        } else {
            plugin.getServer().getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks);
        }
    }

    // ── entity-bound tasks ───────────────────────────────────────────────────

    /**
     * Schedules a one-shot task that touches an entity, such as opening a player's inventory.
     * Runs on the main thread, or on the thread owning the entity's region on Folia.
     *
     * @param plugin owning plugin
     * @param entity entity the task acts on
     * @param task   task to execute; dropped on Folia if the entity is removed first
     */
    public static void runForEntity(Plugin plugin, Entity entity, Runnable task) {
        if (IS_FOLIA) {
            entity.getScheduler().run(plugin, t -> task.run(), null);
        } else {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }

    /**
     * Delayed variant of {@link #runForEntity(Plugin, Entity, Runnable)}.
     *
     * @param plugin     owning plugin
     * @param entity     entity the task acts on
     * @param task       task to execute
     * @param delayTicks delay in ticks (at least 1 on Folia)
     */
    public static void runForEntityLater(Plugin plugin, Entity entity, Runnable task, long delayTicks) {
        if (IS_FOLIA) {
            entity.getScheduler().runDelayed(plugin, t -> task.run(), null, Math.max(1L, delayTicks));
        } else {
            plugin.getServer().getScheduler().runTaskLater(plugin, task, delayTicks);
        }
    }

    // ── async tasks ──────────────────────────────────────────────────────────

    /**
     * Schedules a one-shot async task.
     *
     * @param plugin owning plugin
     * @param task   task to execute
     */
    public static void runTaskAsync(Plugin plugin, Runnable task) {
        if (IS_FOLIA) {
            plugin.getServer().getAsyncScheduler().runNow(plugin, t -> task.run());
        } else {
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, task);
        }
    }

    /**
     * Schedules a repeating async task.
     *
     * @param plugin      owning plugin
     * @param task        task to execute
     * @param delayTicks  initial delay in ticks (converted to ms on Folia)
     * @param periodTicks repeat period in ticks (converted to ms on Folia)
     */
    public static void runTaskTimerAsync(Plugin plugin, Runnable task,
                                          long delayTicks, long periodTicks) {
        if (IS_FOLIA) {
            // Folia async scheduler uses milliseconds (50 ms per tick)
            long delayMs  = delayTicks  * 50L;
            long periodMs = periodTicks * 50L;
            plugin.getServer().getAsyncScheduler().runAtFixedRate(
                plugin, t -> task.run(),
                Math.max(1L, delayMs),
                periodMs,
                java.util.concurrent.TimeUnit.MILLISECONDS
            );
        } else {
            plugin.getServer().getScheduler()
                .runTaskTimerAsynchronously(plugin, task, delayTicks, periodTicks);
        }
    }
}
