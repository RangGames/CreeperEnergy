package wiki.creeper.creeperEnergy.util;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;

import java.util.Locale;

public final class Strings {

    private Strings() {
    }

    public static String color(String message) {
        if (message == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', message);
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
