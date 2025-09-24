package wiki.creeper.creeperEnergy.util;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;

import java.util.Locale;

public final class Strings {
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private Strings() {
    }

    public static Component coloredComponent(String message) {
        return LEGACY.deserialize(message);
    }

    public static String color(String message) {
        if (message == null) {
            return "";
        }
        return LEGACY.serialize(LEGACY.deserialize(message));
    }

    public static GameMode parseGameMode(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            return GameMode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            Bukkit.getLogger().warning("Unknown gamemode in config: " + raw);
            return null;
        }
    }

    public static String formatPercent(double numerator, double denominator) {
        if (denominator <= 0) {
            return "0";
        }
        double percent = (numerator / denominator) * 100.0;
        return String.format(Locale.US, "%.1f", percent);
    }
}
