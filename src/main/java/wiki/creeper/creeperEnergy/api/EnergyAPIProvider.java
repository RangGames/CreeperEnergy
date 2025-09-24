package wiki.creeper.creeperEnergy.api;

import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.util.Optional;

/**
 * Utility access point for retrieving the {@link EnergyAPI} implementation exposed by the CreeperEnergy plugin.
 */
public final class EnergyAPIProvider {
    private EnergyAPIProvider() {
    }

    /**
     * Attempts to retrieve the current {@link EnergyAPI} implementation.
     *
     * @return optional containing the API if the plugin is loaded and registered
     */
    public static Optional<EnergyAPI> optional() {
        RegisteredServiceProvider<EnergyAPI> provider = Bukkit.getServicesManager().getRegistration(EnergyAPI.class);
        return provider == null ? Optional.empty() : Optional.ofNullable(provider.getProvider());
    }

    /**
     * Retrieves the current {@link EnergyAPI} implementation or throws if not available.
     *
     * @return the active API provider
     * @throws IllegalStateException if CreeperEnergy is not enabled or failed to register the API
     */
    public static EnergyAPI get() {
        return optional().orElseThrow(() -> new IllegalStateException("CreeperEnergy API is not available"));
    }
}
