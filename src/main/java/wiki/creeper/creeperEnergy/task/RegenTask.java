package wiki.creeper.creeperEnergy.task;

import wiki.creeper.creeperEnergy.service.EnergyService;

public class RegenTask implements Runnable {
    private final EnergyService energyService;
    private long lastRunMillis;

    public RegenTask(EnergyService energyService) {
        this.energyService = energyService;
        this.lastRunMillis = System.currentTimeMillis();
    }

    @Override
    public void run() {
        long now = System.currentTimeMillis();
        long deltaMs = now - lastRunMillis;
        if (deltaMs < 0) {
            deltaMs = 0;
        }
        lastRunMillis = now;
        double deltaSeconds = deltaMs / 1000.0;
        energyService.tickRegen(deltaSeconds);
    }
}
