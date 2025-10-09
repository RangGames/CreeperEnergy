package wiki.creeper.creeperEnergy.listener;

import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import wiki.creeper.creeperEnergy.service.EnergyItemService;

public class EnergyItemListener implements Listener {
    private final EnergyItemService energyItemService;

    public EnergyItemListener(EnergyItemService energyItemService) {
        this.energyItemService = energyItemService;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = false)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        // debug: Bukkit.getServer().broadcastMessage(action.name());
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (energyItemService.handleInteract(event)) {
            event.setCancelled(true);
        }
    }
}
