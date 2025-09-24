package wiki.creeper.creeperEnergy.service;

import org.bukkit.entity.Player;
import wiki.creeper.creeperEnergy.api.EnergyAPI;
import wiki.creeper.creeperEnergy.api.EnergyOperationReason;
import wiki.creeper.creeperEnergy.model.EnergyProfile;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface EnergyService extends EnergyAPI {
    void enable();

    void disable();

    Optional<EnergyProfile> getProfile(UUID uuid);

    EnergyProfile getProfileOrCreate(UUID uuid);

    void handlePlayerJoin(Player player);

    void handlePlayerQuit(UUID uuid);

    void tickRegen(double deltaSeconds);

    Collection<EnergyProfile> getLoadedProfiles();

    void addCurrent(UUID uuid, double amount, EnergyOperationReason reason);

    void setCurrent(UUID uuid, double value, EnergyOperationReason reason);

    void addMax(UUID uuid, int delta, EnergyOperationReason reason);

    void setMax(UUID uuid, int value, EnergyOperationReason reason);

    @Override
    default void addCurrent(UUID uuid, double amount) {
        addCurrent(uuid, amount, EnergyOperationReason.SYSTEM);
    }

    @Override
    default void setCurrent(UUID uuid, double value) {
        setCurrent(uuid, value, EnergyOperationReason.SYSTEM);
    }

    @Override
    default void addMax(UUID uuid, int delta) {
        addMax(uuid, delta, EnergyOperationReason.SYSTEM);
    }

    @Override
    default void setMax(UUID uuid, int value) {
        setMax(uuid, value, EnergyOperationReason.SYSTEM);
    }


    boolean isActionBarEnabled(UUID uuid);

    void setActionBarEnabled(UUID uuid, boolean enabled);

    default boolean consume(UUID uuid, double amount) {
        return consume(uuid, amount, EnergyOperationReason.UNKNOWN);
    }
}
