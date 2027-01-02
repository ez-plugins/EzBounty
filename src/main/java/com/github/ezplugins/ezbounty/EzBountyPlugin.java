package com.github.ezplugins.ezbounty;

import java.nio.charset.StandardCharsets;
import java.io.InputStreamReader;
import com.github.ezplugins.ezbounty.tracker.TrackerManager;
import com.github.ezplugins.ezbounty.api.EzBountyAPI;
import com.github.ezplugins.ezbounty.config.BountyConfig;
import com.github.ezplugins.ezbounty.placeholder.EzBountyExpansion;
import com.github.ezplugins.ezbounty.task.BountyExpiryTask;
import com.github.ezplugins.ezbounty.command.BountyCommand;
import com.github.ezplugins.ezbounty.gui.BountyInfoGUI;
import com.github.ezplugins.ezbounty.gui.BountyListGUI;
import com.github.ezplugins.ezbounty.listener.BountyClaimListener;
import com.github.ezplugins.ezbounty.manager.BountyManager;
import com.github.ezplugins.ezbounty.service.BountyService;
import com.github.ezplugins.ezbounty.util.PlayerLookup;
import com.github.ezplugins.ezbounty.storage.JaloquentStorageProvider;
import com.github.ezplugins.ezbounty.storage.StorageProvider;
import com.github.ezplugins.ezbounty.storage.YamlStorageProvider;
import com.github.ezplugins.ezbounty.util.SchedulerCompat;
import com.github.ezplugins.ezbounty.util.CurrencyUtil;
import com.github.ezplugins.ezbounty.util.MessageUtil;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;
import com.github.ezplugins.ezbounty.metrics.MetricsCharts;
import org.bstats.bukkit.Metrics;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.CompletionException;
import java.util.logging.Level;

/**
 * Main plugin class for EzBounty.
 * 
 * Handles initialization, configuration, Vault integration, and manages the bounty system.
 */
public final class EzBountyPlugin extends JavaPlugin {
    
    private static final String DISPLAY_NAME = "EzBounty";
    private static final int BSTATS_PLUGIN_ID = 36298;
    
    private Economy economy;
    private String storageType;
    private StorageProvider storage;
    private BountyManager bountyManager;
    private MessageUtil messageUtil;
    private CurrencyUtil currencyUtil;
    private BountyListGUI listGUI;
    private BountyInfoGUI infoGUI;
    private TrackerManager tracker;
    
    @Override
    public void onEnable() {
        getLogger().info("======================================");
        getLogger().info(DISPLAY_NAME + " is loading...");
        getLogger().info("======================================");
        
        // Save default configs
        saveDefaultConfig();
        saveResource("messages.yml", false);
        
        // Load messages config
        File messagesFile = new File(getDataFolder(), "messages.yml");
        FileConfiguration messagesConfig = loadMessages(messagesFile);
        
        // Initialize utilities
        messageUtil = new MessageUtil(messagesConfig);
        currencyUtil = new CurrencyUtil(getConfig().getConfigurationSection("currency"));
        
        // Setup economy
        if (!setupEconomy()) {
            getLogger().severe("Vault not found or no economy provider detected!");
            getLogger().severe("EzBounty requires Vault and an economy plugin to function.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        
        // Setup storage
        if (!setupStorage()) {
            getLogger().severe("Failed to initialize storage provider!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        
        // Initialize bounty manager
        BountyConfig bountyConfig = new BountyConfig(this::getConfig);
        BountyManager manager = new BountyManager(getLogger(), bountyConfig, storage);
        try {
            manager.init().join(); // Wait for initialization
        } catch (CompletionException e) {
            // bountyManager stays unset, so onDisable cannot save over the data that failed to load
            getLogger().log(Level.SEVERE, "Could not load the stored bounties. Nothing has been changed.", e);
            storage.close();
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        bountyManager = manager;
        BountyService service = new BountyService(getLogger(), bountyConfig, bountyManager, economy,
            messageUtil, currencyUtil);

        // Name lookups that never ask Mojang
        PlayerLookup players = new PlayerLookup();
        getServer().getPluginManager().registerEvents(players, this);
        SchedulerCompat.runTaskAsync(this, players::index);
        
        // Initialize GUI
        listGUI = new BountyListGUI(this, bountyManager, messageUtil, currencyUtil);
        // Create info GUI and link it
        infoGUI = new BountyInfoGUI(this, messageUtil, currencyUtil, listGUI);
        listGUI.setInfoGui(infoGUI);
        
        // Hunter's tracker; does nothing until tracker.enabled is set
        tracker = new TrackerManager(this, bountyManager, economy, messageUtil, currencyUtil);
        infoGUI.setTracker(tracker);
        SchedulerCompat.runTaskTimer(this, tracker, 20L, 20L);

        // Register commands
        BountyCommand bountyCommand = new BountyCommand(this, bountyManager, service, players,
            messageUtil, currencyUtil, listGUI, infoGUI, tracker);
        getCommand("bounty").setExecutor(bountyCommand);
        getCommand("bounty").setTabCompleter(bountyCommand);
        
        // Register listeners
        getServer().getPluginManager().registerEvents(
            new BountyClaimListener(this, bountyConfig, service, messageUtil, currencyUtil), this);
        
        // Setup bStats
        MetricsCharts.register(new Metrics(this, BSTATS_PLUGIN_ID), this,
            storageType, bountyManager.getActivityStats());

        // Register PlaceholderAPI expansion if available
        if (getServer().getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new EzBountyExpansion(this, bountyManager, players, currencyUtil).register();
            getLogger().info("PlaceholderAPI expansion registered.");
        }

        // Register public API
        getServer().getServicesManager().register(
            EzBountyAPI.class,
            new EzBountyAPI(bountyManager),
            this,
            org.bukkit.plugin.ServicePriority.Normal);

        // Refund expired bounties and bounties on banned players, every minute
        long checkIntervalTicks = 20L * 60;
        SchedulerCompat.runTaskTimer(this, new BountyExpiryTask(bountyConfig, bountyManager, service),
            checkIntervalTicks, checkIntervalTicks);

        // Start auto-save task
        int saveInterval = getConfig().getInt("performance.save-interval", 6000);
        if (saveInterval > 0) {
            SchedulerCompat.runTaskTimerAsync(this, () -> bountyManager.saveAll(),
                saveInterval, saveInterval);
        }
        
        getLogger().info("======================================");
        getLogger().info(DISPLAY_NAME + " v" + getDescription().getVersion() + " enabled!");
        getLogger().info("======================================");
    }
    
    @Override
    public void onDisable() {
        getLogger().info("Disabling " + DISPLAY_NAME + "...");
        
        // Save all bounties
        if (bountyManager != null) {
            try {
                bountyManager.saveAll().join();
            } catch (CompletionException e) {
                getLogger().log(Level.SEVERE, "Could not save everything on shutdown", e);
            }
            bountyManager.close();
        }
        if (tracker != null) {
            tracker.clear();
        }
        // Cleanup GUI open inventories to avoid lingering references
        if (listGUI != null) {
            listGUI.cleanup();
        }
        if (infoGUI != null) {
            infoGUI.cleanup();
        }
        
        getLogger().info(DISPLAY_NAME + " disabled successfully.");
    }
    
    private boolean setupEconomy() {
        if (getServer().getPluginManager().getPlugin("Vault") == null) {
            return false;
        }
        
        RegisteredServiceProvider<Economy> rsp = getServer().getServicesManager().getRegistration(Economy.class);
        if (rsp == null) {
            return false;
        }
        
        economy = rsp.getProvider();
        return economy != null;
    }
    
    private boolean setupStorage() {
        String configured = getConfig().getString("storage.type", "yaml").toLowerCase();
        // Unknown values fall back to YAML
        storageType = configured.equals("mysql") || configured.equals("sqlite") ? configured : "yaml";
        
        switch (storageType) {
            case "mysql":
                getLogger().info("Initializing MySQL storage (Jaloquent)...");
                storage = new JaloquentStorageProvider(
                    this, getConfig().getConfigurationSection("storage.mysql"), true);
                break;
            case "sqlite":
                getLogger().info("Initializing SQLite storage (Jaloquent)...");
                storage = new JaloquentStorageProvider(this, null, false);
                break;
            case "yaml":
            default:
                getLogger().info("Initializing YAML storage...");
                storage = new YamlStorageProvider(this);
                break;
        }
        
        return storage.init();
    }

    /** Apply the {@code currency} section of a reloaded config.yml. */
    public void reloadCurrency() {
        currencyUtil.reload(getConfig().getConfigurationSection("currency"));
    }

    /**
     * Reload messages.yml and hot-swap the MessageUtil configuration.
     */
    public void reloadMessages() {
        saveResource("messages.yml", false);
        File messagesFile = new File(getDataFolder(), "messages.yml");
        messageUtil.update(loadMessages(messagesFile));
    }

    /**
     * Loads messages.yml, taking keys the file lacks (added by an update) from the bundled copy.
     */
    private FileConfiguration loadMessages(File file) {
        FileConfiguration loaded = YamlConfiguration.loadConfiguration(file);
        try (InputStream in = getResource("messages.yml")) {
            if (in != null) {
                FileConfiguration bundled = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String key : bundled.getKeys(true)) {
                    if (!loaded.contains(key)) {
                        loaded.set(key, bundled.get(key));
                    }
                }
            }
        } catch (IOException e) {
            getLogger().warning("Could not read the bundled messages.yml: " + e.getMessage());
        }
        return loaded;
    }

    public MessageUtil getMessageUtil() {
        return messageUtil;
    }
    
    @Override
    public void saveResource(String resourcePath, boolean replace) {
        if (resourcePath == null || resourcePath.isEmpty()) {
            throw new IllegalArgumentException("ResourcePath cannot be null or empty");
        }

        resourcePath = resourcePath.replace('\\', '/');
        InputStream in = getResource(resourcePath);
        if (in == null) {
            throw new IllegalArgumentException("The embedded resource '" + resourcePath + "' cannot be found");
        }

        File outFile = new File(getDataFolder(), resourcePath);
        int lastIndex = resourcePath.lastIndexOf('/');
        File outDir = new File(getDataFolder(), resourcePath.substring(0, Math.max(lastIndex, 0)));

        if (!outDir.exists()) {
            outDir.mkdirs();
        }

        try {
            if (replace || !outFile.exists()) {
                if (replace) {
                    java.nio.file.Files.copy(in, outFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } else {
                    java.nio.file.Files.copy(in, outFile.toPath());
                }
            }
        } catch (IOException ex) {
            getLogger().log(Level.SEVERE, "Could not save " + outFile.getName() + " to " + outFile, ex);
        }
    }
}
