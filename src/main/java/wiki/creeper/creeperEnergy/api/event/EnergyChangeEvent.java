package wiki.creeper.creeperEnergy.api.event;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import wiki.creeper.creeperEnergy.api.EnergyOperationReason;

import java.util.UUID;

public class EnergyChangeEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerUniqueId;
    private final ChangeType changeType;
    private final EnergyOperationReason reason;
    private final double oldValue;
    private double newValue;
    private boolean cancelled;

    public EnergyChangeEvent(UUID playerUniqueId, ChangeType changeType, EnergyOperationReason reason, double oldValue, double newValue) {
        this.playerUniqueId = playerUniqueId;
        this.changeType = changeType;
        this.reason = reason;
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }

    public UUID getPlayerUniqueId() {
        return playerUniqueId;
    }

    public ChangeType getChangeType() {
        return changeType;
    }

    public EnergyOperationReason getReason() {
        return reason;
    }

    public double getOldValue() {
        return oldValue;
    }

    public double getNewValue() {
        return newValue;
    }

    public void setNewValue(double newValue) {
        this.newValue = newValue;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    public enum ChangeType {
        CURRENT,
        MAX
    }
}
