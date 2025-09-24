package wiki.creeper.creeperEnergy.model;

import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;

public class EnergyProfile {
    private final UUID uuid;
    private final ReentrantLock lock = new ReentrantLock(true);

    private int maxEnergy;
    private double currentEnergy;
    private double regenBuffer;
    private long lastSeenEpochSeconds;
    private boolean actionBarEnabled;

    public EnergyProfile(UUID uuid, int maxEnergy, double currentEnergy, double regenBuffer, long lastSeenEpochSeconds, boolean actionBarEnabled) {
        this.uuid = uuid;
        this.maxEnergy = maxEnergy;
        this.currentEnergy = currentEnergy;
        this.regenBuffer = regenBuffer;
        this.lastSeenEpochSeconds = lastSeenEpochSeconds;
        this.actionBarEnabled = actionBarEnabled;
    }

    public UUID getUuid() {
        return uuid;
    }

    public ReentrantLock getLock() {
        return lock;
    }

    public int getMaxEnergy() {
        return maxEnergy;
    }

    public void setMaxEnergy(int maxEnergy) {
        this.maxEnergy = maxEnergy;
    }

    public double getCurrentEnergy() {
        return currentEnergy;
    }

    public void setCurrentEnergy(double currentEnergy) {
        this.currentEnergy = currentEnergy;
    }

    public double getRegenBuffer() {
        return regenBuffer;
    }

    public void setRegenBuffer(double regenBuffer) {
        this.regenBuffer = regenBuffer;
    }

    public long getLastSeenEpochSeconds() {
        return lastSeenEpochSeconds;
    }

    public void setLastSeenEpochSeconds(long lastSeenEpochSeconds) {
        this.lastSeenEpochSeconds = lastSeenEpochSeconds;
    }

    public boolean isActionBarEnabled() {
        return actionBarEnabled;
    }

    public void setActionBarEnabled(boolean actionBarEnabled) {
        this.actionBarEnabled = actionBarEnabled;
    }
}
