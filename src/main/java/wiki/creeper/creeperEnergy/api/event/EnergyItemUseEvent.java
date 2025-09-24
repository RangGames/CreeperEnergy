package wiki.creeper.creeperEnergy.api.event;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import wiki.creeper.creeperEnergy.api.EnergyItemType;

import java.util.UUID;

public class EnergyItemUseEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerUniqueId;
    private final EnergyItemType itemType;
    private final double randomRoll;
    private final double successChance;
    private final double decreaseRoll;
    private final double decreaseChance;
    private final int successAmount;
    private final int decreaseAmount;
    private boolean success;
    private boolean decreased;
    private boolean cancelled;

    public EnergyItemUseEvent(UUID playerUniqueId,
                              EnergyItemType itemType,
                              double randomRoll,
                              double successChance,
                              double decreaseRoll,
                              double decreaseChance,
                              int successAmount,
                              int decreaseAmount,
                              boolean success,
                              boolean decreased) {
        this.playerUniqueId = playerUniqueId;
        this.itemType = itemType;
        this.randomRoll = randomRoll;
        this.successChance = successChance;
        this.decreaseRoll = decreaseRoll;
        this.decreaseChance = decreaseChance;
        this.successAmount = successAmount;
        this.decreaseAmount = decreaseAmount;
        this.success = success;
        this.decreased = decreased;
    }

    public UUID getPlayerUniqueId() {
        return playerUniqueId;
    }

    public EnergyItemType getItemType() {
        return itemType;
    }

    public double getRandomRoll() {
        return randomRoll;
    }

    public double getSuccessChance() {
        return successChance;
    }

    public double getDecreaseRoll() {
        return decreaseRoll;
    }

    public double getDecreaseChance() {
        return decreaseChance;
    }

    public int getSuccessAmount() {
        return successAmount;
    }

    public int getDecreaseAmount() {
        return decreaseAmount;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public boolean isDecreased() {
        return decreased;
    }

    public void setDecreased(boolean decreased) {
        this.decreased = decreased;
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
