package wiki.creeper.creeperEnergy.api.event;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import wiki.creeper.creeperEnergy.api.EnergyOperationReason;

import java.util.UUID;

public class EnergyConsumeEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerUniqueId;
    private final double amountRequested;
    private final EnergyOperationReason reason;
    private boolean cancelled;

    public EnergyConsumeEvent(UUID playerUniqueId, double amountRequested, EnergyOperationReason reason) {
        this.playerUniqueId = playerUniqueId;
        this.amountRequested = amountRequested;
        this.reason = reason;
    }

    public UUID getPlayerUniqueId() {
        return playerUniqueId;
    }

    public double getAmountRequested() {
        return amountRequested;
    }

    public EnergyOperationReason getReason() {
        return reason;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
