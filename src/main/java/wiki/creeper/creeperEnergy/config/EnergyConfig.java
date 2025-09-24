package wiki.creeper.creeperEnergy.config;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import wiki.creeper.creeperEnergy.util.Strings;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class EnergyConfig {

    private final StorageSection storage;
    private final EnergySection energy;
    private final ItemSection items;
    private final RestrictionSection restrictions;
    private final UiSection ui;
    private final LoggingSection logging;

    public EnergyConfig(FileConfiguration config) {
        this.storage = new StorageSection(config);
        this.energy = new EnergySection(config);
        this.items = new ItemSection(config);
        this.restrictions = new RestrictionSection(config);
        this.ui = new UiSection(config);
        this.logging = new LoggingSection(config);
    }

    public StorageSection storage() {
        return storage;
    }

    public EnergySection energy() {
        return energy;
    }

    public ItemSection items() {
        return items;
    }

    public RestrictionSection restrictions() {
        return restrictions;
    }

    public UiSection ui() {
        return ui;
    }

    public LoggingSection logging() {
        return logging;
    }

    public static class StorageSection {
        private final String type;
        private final String host;
        private final int port;
        private final String database;
        private final String user;
        private final String password;
        private final String tablePrefix;

        public StorageSection(FileConfiguration config) {
            this.type = config.getString("storage.type", "sqlite").toLowerCase(Locale.ROOT);
            this.host = config.getString("storage.mysql.host", "127.0.0.1");
            this.port = config.getInt("storage.mysql.port", 3306);
            this.database = config.getString("storage.mysql.database", "giun");
            this.user = config.getString("storage.mysql.user", "user");
            this.password = config.getString("storage.mysql.pass", "pass");
            this.tablePrefix = config.getString("storage.table_prefix", "giun_");
        }

        public boolean isMySql() {
            return type.equalsIgnoreCase("mysql");
        }

        public boolean isSqlite() {
            return type.equalsIgnoreCase("sqlite");
        }

        public String getJdbcUrl() {
            if (isMySql()) {
                return "jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=utf8";
            }
            return "jdbc:sqlite:" + Bukkit.getPluginsFolder().toPath().resolve(database + ".db");
        }

        public String getType() {
            return type;
        }

        public String getHost() {
            return host;
        }

        public int getPort() {
            return port;
        }

        public String getDatabase() {
            return database;
        }

        public String getUser() {
            return user;
        }

        public String getPassword() {
            return password;
        }

        public String getTablePrefix() {
            return tablePrefix;
        }
    }

    public static class EnergySection {
        private final int defaultMax;
        private final boolean defaultCurrentFullOnFirstJoin;
        private final int hardMinMax;
        private final int hardMaxMax;
        private final double regenPerSecond;
        private final int regenIntervalTicks;
        private final boolean offlineRegenEnabled;
        private final int offlineRegenMaxSeconds;

        public EnergySection(FileConfiguration config) {
            this.defaultMax = config.getInt("energy.default_max", 100);
            this.defaultCurrentFullOnFirstJoin = config.getBoolean("energy.default_current_full_on_first_join", true);
            this.hardMinMax = config.getInt("energy.hard_min_max", 1);
            this.hardMaxMax = config.getInt("energy.hard_max_max", 1_000_000);
            this.regenPerSecond = config.getDouble("energy.regen_per_second", 0.5);
            this.regenIntervalTicks = config.getInt("energy.regen_interval_ticks", 20);
            this.offlineRegenEnabled = config.getBoolean("energy.offline_regen.enabled", false);
            this.offlineRegenMaxSeconds = config.getInt("energy.offline_regen.max_seconds_compensated", 3600);
        }

        public int getDefaultMax() {
            return defaultMax;
        }

        public boolean isDefaultCurrentFullOnFirstJoin() {
            return defaultCurrentFullOnFirstJoin;
        }

        public int getHardMinMax() {
            return hardMinMax;
        }

        public int getHardMaxMax() {
            return hardMaxMax;
        }

        public double getRegenPerSecond() {
            return regenPerSecond;
        }

        public int getRegenIntervalTicks() {
            return regenIntervalTicks;
        }

        public boolean isOfflineRegenEnabled() {
            return offlineRegenEnabled;
        }

        public int getOfflineRegenMaxSeconds() {
            return offlineRegenMaxSeconds;
        }
    }

    public static class ItemSection {
        private final boolean requireNbt;
        private final boolean allowDisplayNameColorCodes;
        private final ItemConsumePolicy consumePolicy;
        private final long useCooldownMs;
        private final EnergyItemDefinition shiny;
        private final EnergyItemDefinition faded;

        public ItemSection(FileConfiguration config) {
            this.requireNbt = config.getBoolean("items.require_nbt", false);
            this.allowDisplayNameColorCodes = config.getBoolean("items.allow_displayname_color_codes", false);
            this.consumePolicy = ItemConsumePolicy.from(config.getString("items.consume_policy", "on_attempt"));
            this.useCooldownMs = config.getLong("items.use_cooldown_ms", 300L);
            this.shiny = new EnergyItemDefinition(config, "items.shiny");
            this.faded = new EnergyItemDefinition(config, "items.faded");
        }

        public boolean isRequireNbt() {
            return requireNbt;
        }

        public boolean isAllowDisplayNameColorCodes() {
            return allowDisplayNameColorCodes;
        }

        public ItemConsumePolicy getConsumePolicy() {
            return consumePolicy;
        }

        public long getUseCooldownMs() {
            return useCooldownMs;
        }

        public EnergyItemDefinition getShiny() {
            return shiny;
        }

        public EnergyItemDefinition getFaded() {
            return faded;
        }
    }

    public enum ItemConsumePolicy {
        ON_ATTEMPT,
        ON_SUCCESS;

        public boolean consumeOnAttempt() {
            return this == ON_ATTEMPT;
        }

        public static ItemConsumePolicy from(String raw) {
            if (raw == null) {
                return ON_ATTEMPT;
            }
            return switch (raw.toLowerCase(Locale.ROOT)) {
                case "on_success" -> ON_SUCCESS;
                default -> ON_ATTEMPT;
            };
        }
    }

    public static class EnergyItemDefinition {
        private final Material material;
        private final String displayName;
        private final double successChance;
        private final int addOnSuccess;
        private final FailureDefinition failure;

        public EnergyItemDefinition(FileConfiguration config, String path) {
            this.material = Material.matchMaterial(config.getString(path + ".material", "PAPER"));
            this.displayName = config.getString(path + ".display_name", "");
            this.successChance = config.getDouble(path + ".success_chance", 0.3);
            this.addOnSuccess = config.getInt(path + ".add_on_success", 1);
            if (config.contains(path + ".on_fail")) {
                this.failure = new FailureDefinition(config.getDouble(path + ".on_fail.decrease_chance", 0.0), config.getInt(path + ".on_fail.decrease_amount", 0));
            } else {
                this.failure = new FailureDefinition(0.0, 0);
            }
        }

        public Material getMaterial() {
            return material;
        }

        public String getDisplayName() {
            return displayName;
        }

        public double getSuccessChance() {
            return successChance;
        }

        public int getAddOnSuccess() {
            return addOnSuccess;
        }

        public FailureDefinition getFailure() {
            return failure;
        }

        public static class FailureDefinition {
            private final double decreaseChance;
            private final int decreaseAmount;

            public FailureDefinition(double decreaseChance, int decreaseAmount) {
                this.decreaseChance = decreaseChance;
                this.decreaseAmount = decreaseAmount;
            }

            public double getDecreaseChance() {
                return decreaseChance;
            }

            public int getDecreaseAmount() {
                return decreaseAmount;
            }

            public boolean hasDecrease() {
                return decreaseChance > 0 && decreaseAmount > 0;
            }
        }
    }

    public static class RestrictionSection {
        private final List<String> worldsBlacklist;
        private final Set<GameMode> gamemodeBlacklist;

        public RestrictionSection(FileConfiguration config) {
            this.worldsBlacklist = config.getStringList("restrictions.worlds_blacklist");
            this.gamemodeBlacklist = EnumSet.noneOf(GameMode.class);
            for (String gm : config.getStringList("restrictions.gamemodes_blacklist")) {
                GameMode gameMode = Strings.parseGameMode(gm);
                if (gameMode != null) {
                    gamemodeBlacklist.add(gameMode);
                }
            }
        }

        public List<String> getWorldsBlacklist() {
            return worldsBlacklist;
        }

        public Set<GameMode> getGamemodeBlacklist() {
            return gamemodeBlacklist;
        }
    }

    public static class UiSection {
        private final ActionBarSection actionBar;
        private final BossBarSection bossBar;
        private final SoundSection sounds;

        public UiSection(FileConfiguration config) {
            this.actionBar = new ActionBarSection(config);
            this.bossBar = new BossBarSection(config);
            this.sounds = new SoundSection(config);
        }

        public ActionBarSection actionBar() {
            return actionBar;
        }

        public BossBarSection bossBar() {
            return bossBar;
        }

        public SoundSection sounds() {
            return sounds;
        }

        public static class ActionBarSection {
            private final boolean enabled;
            private final String format;
            private final int intervalTicks;

            public ActionBarSection(FileConfiguration config) {
                this.enabled = config.getBoolean("ui.actionbar.enabled", true);
                this.format = config.getString("ui.actionbar.format", "&b기운 &f%current%&7/&f%max% &7(&f%percent%%&7)");
                this.intervalTicks = config.getInt("ui.actionbar.interval_ticks", 40);
            }

            public boolean isEnabled() {
                return enabled;
            }

            public String getFormat() {
                return format;
            }

            public int getIntervalTicks() {
                return intervalTicks;
            }
        }

        public static class BossBarSection {
            private final boolean enabled;

            public BossBarSection(FileConfiguration config) {
                this.enabled = config.getBoolean("ui.bossbar.enabled", false);
            }

            public boolean isEnabled() {
                return enabled;
            }
        }

        public static class SoundSection {
            private final String success;
            private final String fail;

            public SoundSection(FileConfiguration config) {
                this.success = config.getString("ui.sounds.success", "ui.toast.challenge_complete");
                this.fail = config.getString("ui.sounds.fail", "entity.villager.no");
            }

            public String getSuccess() {
                return success;
            }

            public String getFail() {
                return fail;
            }
        }
    }

    public static class LoggingSection {
        private final boolean logItemUse;
        private final boolean logAdminCommands;
        private final boolean debug;

        public LoggingSection(FileConfiguration config) {
            this.logItemUse = config.getBoolean("logging.item_use", true);
            this.logAdminCommands = config.getBoolean("logging.admin_commands", true);
            this.debug = config.getBoolean("logging.debug", false);
        }

        public boolean isLogItemUse() {
            return logItemUse;
        }

        public boolean isLogAdminCommands() {
            return logAdminCommands;
        }

        public boolean isDebug() {
            return debug;
        }
    }
}
