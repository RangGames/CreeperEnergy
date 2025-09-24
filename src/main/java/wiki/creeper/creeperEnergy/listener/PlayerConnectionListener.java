package wiki.creeper.creeperEnergy.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import wiki.creeper.creeperEnergy.service.EnergyService;

public class PlayerConnectionListener implements Listener {
    private final EnergyService energyService;

    public PlayerConnectionListener(EnergyService energyService) {
        this.energyService = energyService;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        energyService.handlePlayerJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        energyService.handlePlayerQuit(event.getPlayer().getUniqueId());
    }
}
