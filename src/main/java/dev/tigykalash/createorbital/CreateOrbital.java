package dev.tigykalash.createorbital;

import com.mojang.logging.LogUtils;
import dev.tigykalash.createorbital.compat.IntegrationStatus;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintCommands;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintEditCommands;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Main entry point for Create: Orbital.
 *
 * Stage 2 adds optional-mod diagnostics without making the Create ecosystem
 * a hard dependency. Gameplay systems and adapters are introduced only after
 * their target APIs have been verified.
 */
@Mod(CreateOrbital.MOD_ID)
public final class CreateOrbital {
    public static final String MOD_ID = "create_orbital";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateOrbital() {
        LOGGER.info("Create: Orbital bootstrap initialized.");
        IntegrationStatus.logDetectedMods(LOGGER);
        VehicleBlueprintCommands.register();
        VehicleBlueprintEditCommands.register();
    }
}
