package wiki.creeper.creeperEnergy.storage;

import wiki.creeper.creeperEnergy.model.EnergyProfile;

import java.sql.SQLException;
import java.util.Collection;
import java.util.UUID;

public interface EnergyStorage {
    void init() throws SQLException;

    EnergyProfile load(UUID uuid) throws SQLException;

    void save(EnergyProfile profile) throws SQLException;

    void saveAll(Collection<EnergyProfile> profiles) throws SQLException;

    void shutdown();
}
