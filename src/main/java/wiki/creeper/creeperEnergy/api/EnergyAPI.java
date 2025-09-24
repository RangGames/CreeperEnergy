package wiki.creeper.creeperEnergy.api;

import java.util.UUID;

public interface EnergyAPI {
    double getCurrent(UUID uuid);

    int getMax(UUID uuid);

    boolean has(UUID uuid, double amount);

    boolean consume(UUID uuid, double amount, EnergyOperationReason reason);

    void addCurrent(UUID uuid, double amount);

    void setCurrent(UUID uuid, double value);

    void addMax(UUID uuid, int delta);

    void setMax(UUID uuid, int value);
}
