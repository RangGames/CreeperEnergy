package wiki.creeper.creeperEnergy.service;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import wiki.creeper.creeperEnergy.api.EnergyOperationReason;
import wiki.creeper.creeperEnergy.config.EnergyConfig;
import wiki.creeper.creeperEnergy.api.event.EnergyChangeEvent;
import wiki.creeper.creeperEnergy.api.event.EnergyConsumeEvent;
import wiki.creeper.creeperEnergy.model.EnergyProfile;
import wiki.creeper.creeperEnergy.storage.EnergyStorage;

import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

public class EnergyServiceImpl implements EnergyService {
    private final Plugin plugin;
    private final EnergyConfig config;
    private final EnergyStorage storage;
    private final Map<UUID, EnergyProfile> profiles = new ConcurrentHashMap<>();
    private final double regenPerSecond;
    private final int hardMinMax;
    private final int hardMaxMax;
    private final AtomicBoolean enabled = new AtomicBoolean(false);

    public EnergyServiceImpl(Plugin plugin, EnergyConfig config, EnergyStorage storage) {
        this.plugin = plugin;
        this.config = config;
        this.storage = storage;
        this.regenPerSecond = config.energy().getRegenPerSecond();
        this.hardMinMax = config.energy().getHardMinMax();
        this.hardMaxMax = config.energy().getHardMaxMax();
    }

    @Override
    public void enable() {
        if (!enabled.compareAndSet(false, true)) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            handlePlayerJoin(player);
        }
    }

    @Override
    public void disable() {
        if (!enabled.compareAndSet(true, false)) {
            return;
        }
        saveAllSync();
        profiles.clear();
    }

    @Override
    public Optional<EnergyProfile> getProfile(UUID uuid) {
        return Optional.ofNullable(profiles.get(uuid));
    }

    @Override
    public EnergyProfile getProfileOrCreate(UUID uuid) {
        return profiles.computeIfAbsent(uuid, id -> createDefaultProfile(id, config.energy().isDefaultCurrentFullOnFirstJoin()));
    }

    @Override
    public void handlePlayerJoin(Player player) {
        UUID uuid = player.getUniqueId();
        String playerName = player.getName();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            EnergyProfile profile;
            boolean created = false;
            try {
                profile = storage.load(uuid);
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load energy profile for " + playerName, e);
                profile = null;
            }
            if (profile == null) {
                profile = createDefaultProfile(uuid, config.energy().isDefaultCurrentFullOnFirstJoin());
                created = true;
            } else {
                applyOfflineRegen(profile);
                clampProfile(profile);
            }
            EnergyProfile result = profile;
            boolean finalCreated = created;
            Bukkit.getScheduler().runTask(plugin, () -> {
                EnergyProfile existing = profiles.get(uuid);
                if (existing != null) {
                    existing.getLock().lock();
                    try {
                        existing.setMaxEnergy(result.getMaxEnergy());
                        existing.setCurrentEnergy(result.getCurrentEnergy());
                        existing.setRegenBuffer(result.getRegenBuffer());
                        existing.setLastSeenEpochSeconds(result.getLastSeenEpochSeconds());
                        existing.setActionBarEnabled(result.isActionBarEnabled());
                    } finally {
                        existing.getLock().unlock();
                    }
                } else {
                    profiles.put(uuid, result);
                }
                if (finalCreated) {
                    plugin.getLogger().fine("Created default energy profile for " + playerName);
                }
            });
        });
    }

    @Override
    public void handlePlayerQuit(UUID uuid) {
        EnergyProfile profile = profiles.get(uuid);
        if (profile == null) {
            return;
        }
        profile.getLock().lock();
        try {
            profile.setLastSeenEpochSeconds(Instant.now().getEpochSecond());
        } finally {
            profile.getLock().unlock();
        }
        BukkitScheduler scheduler = Bukkit.getScheduler();
        scheduler.runTaskAsynchronously(plugin, () -> {
            try {
                storage.save(profile);
            } catch (SQLException e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save energy profile for " + uuid, e);
            } finally {
                Runnable remover = () -> profiles.remove(uuid);
                if (plugin.isEnabled()) {
                    try {
                        Bukkit.getScheduler().runTask(plugin, remover);
                        return;
                    } catch (IllegalStateException | IllegalArgumentException ignored) {
                        // falls through to direct removal when scheduler rejects task (e.g. during shutdown)
                    }
                }
                remover.run();
            }
        });
    }

    @Override
    public void tickRegen(double deltaSeconds) {
        if (deltaSeconds <= 0) {
            return;
        }
        for (EnergyProfile profile : profiles.values()) {
            profile.getLock().lock();
            try {
                if (profile.getCurrentEnergy() >= profile.getMaxEnergy()) {
                    profile.setRegenBuffer(0);
                    continue;
                }
                double buffer = profile.getRegenBuffer() + deltaSeconds * regenPerSecond;
                int whole = (int) Math.floor(buffer);
                if (whole <= 0) {
                    profile.setRegenBuffer(buffer);
                    continue;
                }
                double oldCurrent = profile.getCurrentEnergy();
                double newCurrent = Math.min(profile.getMaxEnergy(), oldCurrent + whole);
                buffer -= whole;

                EnergyChangeEvent event = new EnergyChangeEvent(profile.getUuid(), EnergyChangeEvent.ChangeType.CURRENT, EnergyOperationReason.SYSTEM, oldCurrent, newCurrent);
                Bukkit.getPluginManager().callEvent(event);
                if (!event.isCancelled()) {
                    profile.setCurrentEnergy(Math.min(event.getNewValue(), profile.getMaxEnergy()));
                    profile.setRegenBuffer(buffer);
                } else {
                    profile.setRegenBuffer(0);
                }
            } finally {
                profile.getLock().unlock();
            }
        }
    }

    @Override
    public Collection<EnergyProfile> getLoadedProfiles() {
        return profiles.values();
    }

    @Override
    public boolean isActionBarEnabled(UUID uuid) {
        return getProfile(uuid).map(EnergyProfile::isActionBarEnabled).orElse(true);
    }

    @Override
    public void setActionBarEnabled(UUID uuid, boolean enabledFlag) {
        EnergyProfile profile = getProfileOrCreate(uuid);
        profile.getLock().lock();
        try {
            profile.setActionBarEnabled(enabledFlag);
        } finally {
            profile.getLock().unlock();
        }
    }

    @Override
    public double getCurrent(UUID uuid) {
        return getProfileOrCreate(uuid).getCurrentEnergy();
    }

    @Override
    public int getMax(UUID uuid) {
        return getProfileOrCreate(uuid).getMaxEnergy();
    }

    @Override
    public boolean has(UUID uuid, double amount) {
        return getCurrent(uuid) >= amount;
    }

    @Override
    public boolean consume(UUID uuid, double amount, EnergyOperationReason reason) {
        if (amount <= 0) {
            return true;
        }
        EnergyProfile profile = getProfileOrCreate(uuid);
        profile.getLock().lock();
        try {
            if (profile.getCurrentEnergy() < amount) {
                return false;
            }
            EnergyConsumeEvent consumeEvent = new EnergyConsumeEvent(uuid, amount, reason);
            Bukkit.getPluginManager().callEvent(consumeEvent);
            if (consumeEvent.isCancelled()) {
                return false;
            }
            double oldValue = profile.getCurrentEnergy();
            double newValue = Math.max(0, oldValue - amount);
            EnergyChangeEvent changeEvent = new EnergyChangeEvent(uuid, EnergyChangeEvent.ChangeType.CURRENT, reason, oldValue, newValue);
            Bukkit.getPluginManager().callEvent(changeEvent);
            if (changeEvent.isCancelled()) {
                return false;
            }
            profile.setCurrentEnergy(Math.max(0, changeEvent.getNewValue()));
            return true;
        } finally {
            profile.getLock().unlock();
        }
    }

    @Override
    public void addCurrent(UUID uuid, double amount, EnergyOperationReason reason) {
        if (amount == 0) {
            return;
        }
        EnergyProfile profile = getProfileOrCreate(uuid);
        profile.getLock().lock();
        try {
            double oldValue = profile.getCurrentEnergy();
            double newValue = Math.max(0, Math.min(profile.getMaxEnergy(), oldValue + amount));
            EnergyChangeEvent event = new EnergyChangeEvent(uuid, EnergyChangeEvent.ChangeType.CURRENT, reason, oldValue, newValue);
            Bukkit.getPluginManager().callEvent(event);
            if (!event.isCancelled()) {
                profile.setCurrentEnergy(Math.max(0, Math.min(profile.getMaxEnergy(), event.getNewValue())));
            }
        } finally {
            profile.getLock().unlock();
        }
    }

    @Override
    public void setCurrent(UUID uuid, double value, EnergyOperationReason reason) {
        EnergyProfile profile = getProfileOrCreate(uuid);
        profile.getLock().lock();
        try {
            double newValue = Math.max(0, Math.min(profile.getMaxEnergy(), value));
            EnergyChangeEvent event = new EnergyChangeEvent(uuid, EnergyChangeEvent.ChangeType.CURRENT, reason, profile.getCurrentEnergy(), newValue);
            Bukkit.getPluginManager().callEvent(event);
            if (!event.isCancelled()) {
                profile.setCurrentEnergy(Math.max(0, Math.min(profile.getMaxEnergy(), event.getNewValue())));
            }
        } finally {
            profile.getLock().unlock();
        }
    }

    @Override
    public void addMax(UUID uuid, int delta, EnergyOperationReason reason) {
        if (delta == 0) {
            return;
        }
        EnergyProfile profile = getProfileOrCreate(uuid);
        profile.getLock().lock();
        try {
            int oldMax = profile.getMaxEnergy();
            int newMax = clampMax(oldMax + delta);
            EnergyChangeEvent event = new EnergyChangeEvent(uuid, EnergyChangeEvent.ChangeType.MAX, reason, oldMax, newMax);
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                return;
            }
            int finalMax = clampMax((int) Math.round(event.getNewValue()));
            profile.setMaxEnergy(finalMax);
            if (profile.getCurrentEnergy() > finalMax) {
                profile.setCurrentEnergy(finalMax);
            }
        } finally {
            profile.getLock().unlock();
        }
    }

    @Override
    public void setMax(UUID uuid, int value, EnergyOperationReason reason) {
        EnergyProfile profile = getProfileOrCreate(uuid);
        profile.getLock().lock();
        try {
            int newMax = clampMax(value);
            EnergyChangeEvent event = new EnergyChangeEvent(uuid, EnergyChangeEvent.ChangeType.MAX, reason, profile.getMaxEnergy(), newMax);
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                return;
            }
            int finalMax = clampMax((int) Math.round(event.getNewValue()));
            profile.setMaxEnergy(finalMax);
            if (profile.getCurrentEnergy() > finalMax) {
                profile.setCurrentEnergy(finalMax);
            }
        } finally {
            profile.getLock().unlock();
        }
    }

    private void saveAllSync() {
        try {
            storage.saveAll(new ArrayList<>(profiles.values()));
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to bulk save energy profiles", e);
        }
    }

    private EnergyProfile createDefaultProfile(UUID uuid, boolean fullCurrent) {
        int defaultMax = clampMax(config.energy().getDefaultMax());
        double current = fullCurrent ? defaultMax : 0.0;
        long now = Instant.now().getEpochSecond();
        return new EnergyProfile(uuid, defaultMax, current, 0.0, now, true);
    }


    private int clampMax(int value) {
        if (value < hardMinMax) {
            return hardMinMax;
        }
        if (value > hardMaxMax) {
            return hardMaxMax;
        }
        return value;
    }

    private void applyOfflineRegen(EnergyProfile profile) {
        if (!config.energy().isOfflineRegenEnabled()) {
            return;
        }
        long lastSeen = profile.getLastSeenEpochSeconds();
        if (lastSeen <= 0) {
            return;
        }
        long now = Instant.now().getEpochSecond();
        long delta = Math.max(0, now - lastSeen);
        long maxSeconds = config.energy().getOfflineRegenMaxSeconds();
        if (maxSeconds > 0) {
            delta = Math.min(delta, maxSeconds);
        }
        double gain = delta * regenPerSecond;
        if (gain <= 0) {
            return;
        }
        double oldCurrent = profile.getCurrentEnergy();
        double newCurrent = Math.min(profile.getMaxEnergy(), oldCurrent + gain);
        profile.setCurrentEnergy(newCurrent);
    }

    private void clampProfile(EnergyProfile profile) {
        profile.setMaxEnergy(clampMax(profile.getMaxEnergy()));
        if (profile.getCurrentEnergy() > profile.getMaxEnergy()) {
            profile.setCurrentEnergy(profile.getMaxEnergy());
        }
        if (profile.getCurrentEnergy() < 0) {
            profile.setCurrentEnergy(0);
        }
    }
}
