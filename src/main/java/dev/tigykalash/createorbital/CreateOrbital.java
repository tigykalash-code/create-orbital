package dev.tigykalash.createorbital;

import com.mojang.logging.LogUtils;
import dev.tigykalash.createorbital.compat.IntegrationStatus;
import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import dev.tigykalash.createorbital.registry.OrbitalCreativeTabs;
import dev.tigykalash.createorbital.space.CelestialSystemCommands;
import dev.tigykalash.createorbital.space.OrbitalFlightCommands;
import dev.tigykalash.createorbital.space.PlanetaryEnvironmentHandler;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintCommands;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintEditCommands;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Main entry point for Create: Orbital. */
@Mod(CreateOrbital.MOD_ID)
public final class CreateOrbital {
    public static final String MOD_ID = "create_orbital";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateOrbital(IEventBus modEventBus) {
        LOGGER.info("Create: Orbital bootstrap initialized.");
        IntegrationStatus.logDetectedMods(LOGGER);
        OrbitalBlocks.register(modEventBus);
        OrbitalCreativeTabs.register(modEventBus);
        OrbitalBlockEntities.register(modEventBus);
        VehicleBlueprintCommands.register();
        CelestialSystemCommands.register();
        OrbitalFlightCommands.register();
        PlanetaryEnvironmentHandler.register();
        VehicleBlueprintEditCommands.register();
    }
}
