package wiki.creeper.creeperEnergy;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.scheduler.BukkitTask;
import wiki.creeper.creeperEnergy.command.GiunCommand;
import wiki.creeper.creeperEnergy.config.EnergyConfig;
import wiki.creeper.creeperEnergy.config.MessageService;
import wiki.creeper.creeperEnergy.config.Messages;
import wiki.creeper.creeperEnergy.api.EnergyAPI;
import wiki.creeper.creeperEnergy.listener.EnergyItemListener;
import wiki.creeper.creeperEnergy.listener.PlayerConnectionListener;
import wiki.creeper.creeperEnergy.placeholder.GiunPlaceholderExpansion;
import wiki.creeper.creeperEnergy.service.EnergyItemService;
import wiki.creeper.creeperEnergy.service.EnergyService;
import wiki.creeper.creeperEnergy.service.EnergyServiceImpl;
import wiki.creeper.creeperEnergy.storage.EnergyStorage;
import wiki.creeper.creeperEnergy.storage.JdbcEnergyStorage;
import wiki.creeper.creeperEnergy.task.ActionBarTask;
import wiki.creeper.creeperEnergy.task.RegenTask;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.logging.Level;

public class CreeperEnergy extends JavaPlugin {
    private static CreeperEnergy instance;

    private EnergyConfig energyConfig;
    private Messages messages;
    private MessageService messageService;
    private EnergyStorage energyStorage;
    private EnergyServiceImpl energyService;
    private EnergyItemService energyItemService;
    private BukkitTask regenTask;
    private BukkitTask actionBarTask;
    private PlaceholderExpansion placeholderExpansion;

    public static CreeperEnergy getInstance() {
        return instance;
    }

    public EnergyService getEnergyService() {
        return energyService;
    }

    public EnergyItemService getEnergyItemService() {
        return energyItemService;
    }

    public MessageService getMessageService() {
        return messageService;
    }

    public EnergyConfig getPluginConfig() {
        return energyConfig;
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Failed to create data folder");
        }
        try {
            initialise(true);
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Failed to initialise CreeperEnergy", ex);
            Bukkit.getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        stopTasks();
        if (placeholderExpansion != null) {
            placeholderExpansion.unregister();
            placeholderExpansion = null;
        }
        if (energyService != null) {
            Bukkit.getServicesManager().unregister(EnergyAPI.class, energyService);
            energyService.disable();
        }
        if (energyStorage != null) {
            energyStorage.shutdown();
        }
        energyItemService = null;
        messageService = null;
        energyStorage = null;
        energyConfig = null;
        instance = null;
    }

    public void reloadPlugin() {
        try {
            initialise(false);
            getLogger().info("CreeperEnergy configuration reloaded.");
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Failed to reload CreeperEnergy", ex);
        }
    }

    private void initialise(boolean firstLoad) throws IOException, SQLException {
        stopTasks();
        HandlerList.unregisterAll(this);
        Bukkit.getServicesManager().unregisterAll(this);
        if (!firstLoad) {
            if (placeholderExpansion != null) {
                placeholderExpansion.unregister();
                placeholderExpansion = null;
            }
            if (energyService != null) {
                energyService.disable();
            }
            if (energyStorage != null) {
                energyStorage.shutdown();
            }
        }

        reloadConfig();
        this.energyConfig = new EnergyConfig(getConfig());

        File messagesFile = new File(getDataFolder(), "messages.yml");
        if (!messagesFile.exists()) {
            saveResource("messages.yml", false);
        }

        if (messages == null) {
            messages = new Messages();
        }
        try {
            messages.load(getDataFolder(), "messages.yml");
        } catch (IOException e) {
            throw new IOException("Failed to load messages.yml", e);
        }
        this.messageService = new MessageService(messages);

        this.energyStorage = new JdbcEnergyStorage(this, energyConfig);
        energyStorage.init();

        this.energyService = new EnergyServiceImpl(this, energyConfig, energyStorage);
        Bukkit.getServicesManager().register(EnergyAPI.class, energyService, this, ServicePriority.Normal);
        this.energyService.enable();

        this.energyItemService = new EnergyItemService(this, energyConfig, messageService, energyService);

        registerListeners();
        registerCommands();
        startTasks();
        registerPlaceholder();
    }

    private void registerListeners() {
        Bukkit.getPluginManager().registerEvents(new PlayerConnectionListener(energyService), this);
        Bukkit.getPluginManager().registerEvents(new EnergyItemListener(energyItemService), this);
    }

    private void registerCommands() {
        PluginCommand command = getCommand("giun");
        if (command != null) {
            GiunCommand executor = new GiunCommand(energyService, energyItemService, this::getMessageService, this::getPluginConfig, this::reloadPlugin, getLogger());
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            getLogger().warning("Command 'giun' not defined in plugin.yml");
        }
    }

    private void startTasks() {
        RegenTask regen = new RegenTask(energyService);
        int intervalTicks = Math.max(1, energyConfig.energy().getRegenIntervalTicks());
        this.regenTask = Bukkit.getScheduler().runTaskTimer(this, regen, intervalTicks, intervalTicks);

        ActionBarTask actionBar = new ActionBarTask(energyConfig, energyService);
        int actionBarInterval = Math.max(1, energyConfig.ui().actionBar().getIntervalTicks());
        this.actionBarTask = Bukkit.getScheduler().runTaskTimer(this, actionBar, actionBarInterval, actionBarInterval);
    }

    private void stopTasks() {
        if (regenTask != null) {
            regenTask.cancel();
            regenTask = null;
        }
        if (actionBarTask != null) {
            actionBarTask.cancel();
            actionBarTask = null;
        }
    }

    private void registerPlaceholder() {
        if (Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            placeholderExpansion = new GiunPlaceholderExpansion(energyService, energyConfig.energy().getRegenPerSecond());
            placeholderExpansion.register();
        }
    }
}
