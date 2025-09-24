package wiki.creeper.creeperEnergy.task;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import wiki.creeper.creeperEnergy.config.EnergyConfig;
import wiki.creeper.creeperEnergy.service.EnergyService;
import wiki.creeper.creeperEnergy.util.Formats;
import wiki.creeper.creeperEnergy.util.Strings;

import java.util.UUID;

public class ActionBarTask implements Runnable {
    private final EnergyConfig config;
    private final EnergyService energyService;

    public ActionBarTask(EnergyConfig config, EnergyService energyService) {
        this.config = config;
        this.energyService = energyService;
    }

    @Override
    public void run() {
        if (!config.ui().actionBar().isEnabled()) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            if (!energyService.isActionBarEnabled(uuid)) {
                continue;
            }
            double current = energyService.getCurrent(uuid);
            int max = energyService.getMax(uuid);
            String message = config.ui().actionBar().getFormat()
                    .replace("%current%", Formats.oneDecimal(current))
                    .replace("%max%", String.valueOf(max))
                    .replace("%percent%", Strings.formatPercent(current, max));
            String colored = Strings.color(message);
            player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(colored));
        }
    }
}
