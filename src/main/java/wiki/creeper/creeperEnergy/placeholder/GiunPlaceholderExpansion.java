package wiki.creeper.creeperEnergy.placeholder;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import wiki.creeper.creeperEnergy.service.EnergyService;
import wiki.creeper.creeperEnergy.util.Formats;
import wiki.creeper.creeperEnergy.util.Strings;

import java.util.Locale;

public class GiunPlaceholderExpansion extends PlaceholderExpansion {
    private final EnergyService energyService;
    private final double regenPerSecond;

    public GiunPlaceholderExpansion(EnergyService energyService, double regenPerSecond) {
        this.energyService = energyService;
        this.regenPerSecond = regenPerSecond;
    }

    @Override
    public String getIdentifier() {
        return "giun";
    }

    @Override
    public String getAuthor() {
        return "Creeper";
    }

    @Override
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onRequest(OfflinePlayer player, String params) {
        if (player == null || player.getUniqueId() == null) {
            return "";
        }
        String identifier = params.toLowerCase(Locale.ROOT);
        double current = energyService.getCurrent(player.getUniqueId());
        int max = energyService.getMax(player.getUniqueId());
        return switch (identifier) {
            case "current" -> Formats.oneDecimal(current);
            case "max" -> String.valueOf(max);
            case "percent" -> Strings.formatPercent(current, max);
            case "regen_per_sec" -> Formats.oneDecimal(regenPerSecond);
            default -> "";
        };
    }
}
