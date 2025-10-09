package wiki.creeper.creeperEnergy.storage;

import org.bukkit.plugin.Plugin;
import wiki.creeper.creeperEnergy.config.EnergyConfig;
import wiki.creeper.creeperEnergy.model.EnergyProfile;

import java.io.File;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public class JdbcEnergyStorage implements EnergyStorage {
    private final Plugin plugin;
    private final EnergyConfig.StorageSection storageConfig;
    private final EnergyConfig.EnergySection energyConfig;
    private final String tablePlayers;
    private final String tableSchema;
    private Connection persistentConnection;
    private final Object connectionLock = new Object();
    private String sqliteUrl;

    public JdbcEnergyStorage(Plugin plugin, EnergyConfig energyConfig) {
        this.plugin = plugin;
        this.storageConfig = energyConfig.storage();
        this.energyConfig = energyConfig.energy();
        String prefix = storageConfig.getTablePrefix();
        this.tablePlayers = prefix + "players";
        this.tableSchema = prefix + "schema";
    }

    @Override
    public void init() throws SQLException {
        if (storageConfig.isSqlite()) {
            try {
                Class.forName("org.sqlite.JDBC");
            } catch (ClassNotFoundException e) {
                throw new SQLException("SQLite driver not found", e);
            }
            File dbFile = new File(plugin.getDataFolder(), storageConfig.getDatabase() + ".db");
            if (!dbFile.getParentFile().exists() && !dbFile.getParentFile().mkdirs()) {
                throw new SQLException("Unable to create database directory: " + dbFile.getParentFile().getAbsolutePath());
            }
            this.sqliteUrl = "jdbc:sqlite:" + dbFile.getAbsolutePath();
            this.persistentConnection = DriverManager.getConnection(sqliteUrl);
        } else if (storageConfig.isMySql()) {
            try {
                Class.forName("com.mysql.cj.jdbc.Driver");
            } catch (ClassNotFoundException e) {
                plugin.getLogger().warning("MySQL driver not found in classpath; ensure it is provided by the server.");
            }
        }

        Connection connection = getConnection();
        try (Statement statement = connection.createStatement()) {
            String schemaSql = "CREATE TABLE IF NOT EXISTS " + tableSchema + " (version INT NOT NULL)";
            statement.execute(schemaSql);
            String playersSql = "CREATE TABLE IF NOT EXISTS " + tablePlayers + " (" +
                    "uuid CHAR(36) PRIMARY KEY, " +
                    "max_energy INT NOT NULL, " +
                    "current_energy DOUBLE NOT NULL, " +
                    "regen_buffer DOUBLE NOT NULL, " +
                    "last_seen BIGINT NOT NULL, " +
                    "actionbar_enabled TINYINT NOT NULL DEFAULT 1" +
                    ")";
            statement.execute(playersSql);
        } finally {
            closeIfTransient(connection);
        }
    }

    @Override
    public EnergyProfile load(UUID uuid) throws SQLException {
        String sql = "SELECT max_energy, current_energy, regen_buffer, last_seen, actionbar_enabled FROM " + tablePlayers + " WHERE uuid = ?";
        Connection connection = getConnection();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    int max = rs.getInt("max_energy");
                    double current = rs.getDouble("current_energy");
                    double regen = rs.getDouble("regen_buffer");
                    long lastSeen = rs.getLong("last_seen");
                    boolean actionbar = rs.getInt("actionbar_enabled") != 0;
                    return new EnergyProfile(uuid, max, current, regen, lastSeen, actionbar);
                }
            }
        } finally {
            closeIfTransient(connection);
        }
        return null;
    }

    @Override
    public void save(EnergyProfile profile) throws SQLException {
        updateTimestamp(profile);
        String updateSql = "UPDATE " + tablePlayers + " SET max_energy=?, current_energy=?, regen_buffer=?, last_seen=?, actionbar_enabled=? WHERE uuid=?";
        Connection connection = getConnection();
        try (PreparedStatement ps = connection.prepareStatement(updateSql)) {
            ps.setInt(1, profile.getMaxEnergy());
            ps.setDouble(2, profile.getCurrentEnergy());
            ps.setDouble(3, profile.getRegenBuffer());
            ps.setLong(4, profile.getLastSeenEpochSeconds());
            ps.setInt(5, profile.isActionBarEnabled() ? 1 : 0);
            ps.setString(6, profile.getUuid().toString());
            int updated = ps.executeUpdate();
            if (updated == 0) {
                insert(profile, connection);
            }
        } finally {
            closeIfTransient(connection);
        }
    }

    @Override
    public void saveAll(Collection<EnergyProfile> profiles) throws SQLException {
        if (profiles.isEmpty()) {
            return;
        }
        Connection connection = getConnection();
        try {
            connection.setAutoCommit(false);
            try {
                String updateSql = "UPDATE " + tablePlayers + " SET max_energy=?, current_energy=?, regen_buffer=?, last_seen=?, actionbar_enabled=? WHERE uuid=?";
                try (PreparedStatement update = connection.prepareStatement(updateSql);
                     PreparedStatement insert = connection.prepareStatement("INSERT INTO " + tablePlayers + " (uuid,max_energy,current_energy,regen_buffer,last_seen,actionbar_enabled) VALUES (?,?,?,?,?,?)")) {
                    for (EnergyProfile profile : profiles) {
                        updateTimestamp(profile);
                        update.setInt(1, profile.getMaxEnergy());
                        update.setDouble(2, profile.getCurrentEnergy());
                        update.setDouble(3, profile.getRegenBuffer());
                        update.setLong(4, profile.getLastSeenEpochSeconds());
                        update.setInt(5, profile.isActionBarEnabled() ? 1 : 0);
                        update.setString(6, profile.getUuid().toString());
                        int updated = update.executeUpdate();
                        if (updated == 0) {
                            insert.setString(1, profile.getUuid().toString());
                            insert.setInt(2, profile.getMaxEnergy());
                            insert.setDouble(3, profile.getCurrentEnergy());
                            insert.setDouble(4, profile.getRegenBuffer());
                            insert.setLong(5, profile.getLastSeenEpochSeconds());
                            insert.setInt(6, profile.isActionBarEnabled() ? 1 : 0);
                            insert.addBatch();
                        }
                    }
                    insert.executeBatch();
                }
                connection.commit();
            } catch (SQLException ex) {
                connection.rollback();
                throw ex;
            } finally {
                connection.setAutoCommit(true);
            }
        } finally {
            closeIfTransient(connection);
        }
    }

    private void insert(EnergyProfile profile, Connection connection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("INSERT INTO " + tablePlayers + " (uuid,max_energy,current_energy,regen_buffer,last_seen,actionbar_enabled) VALUES (?,?,?,?,?,?)")) {
            ps.setString(1, profile.getUuid().toString());
            ps.setInt(2, profile.getMaxEnergy());
            ps.setDouble(3, profile.getCurrentEnergy());
            ps.setDouble(4, profile.getRegenBuffer());
            ps.setLong(5, profile.getLastSeenEpochSeconds());
            ps.setInt(6, profile.isActionBarEnabled() ? 1 : 0);
            ps.executeUpdate();
        }
    }

    private Connection getConnection() throws SQLException {
        if (storageConfig.isSqlite()) {
            synchronized (connectionLock) {
                if (persistentConnection == null || persistentConnection.isClosed()) {
                    if (sqliteUrl == null) {
                        throw new SQLException("SQLite connection URL not initialized");
                    }
                    persistentConnection = DriverManager.getConnection(sqliteUrl);
                }
                return persistentConnection;
            }
        }
        return DriverManager.getConnection(storageConfig.getJdbcUrl(), storageConfig.getUser(), storageConfig.getPassword());
    }

    private void updateTimestamp(EnergyProfile profile) {
        profile.setLastSeenEpochSeconds(Instant.now().getEpochSecond());
    }

    @Override
    public void shutdown() {
        synchronized (connectionLock) {
            if (persistentConnection != null) {
                try {
                    persistentConnection.close();
                } catch (SQLException e) {
                    plugin.getLogger().log(Level.SEVERE, "Error closing SQLite connection", e);
                } finally {
                    persistentConnection = null;
                }
            }
        }
    }

    public List<EnergyProfile> loadAll() {
        List<EnergyProfile> profiles = new ArrayList<>();
        String sql = "SELECT uuid, max_energy, current_energy, regen_buffer, last_seen, actionbar_enabled FROM " + tablePlayers;
        Connection connection = null;
        try {
            connection = getConnection();
            try (PreparedStatement ps = connection.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    UUID uuid = UUID.fromString(rs.getString("uuid"));
                    int max = rs.getInt("max_energy");
                    double current = rs.getDouble("current_energy");
                    double regen = rs.getDouble("regen_buffer");
                    long lastSeen = rs.getLong("last_seen");
                    boolean actionbar = rs.getInt("actionbar_enabled") != 0;
                    profiles.add(new EnergyProfile(uuid, max, current, regen, lastSeen, actionbar));
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to load all profiles", e);
        } finally {
            closeIfTransient(connection);
        }
        return profiles;
    }

    private void closeIfTransient(Connection connection) {
        if (!storageConfig.isSqlite() && connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                plugin.getLogger().log(Level.WARNING, "Failed to close SQL connection", e);
            }
        }
    }
}
