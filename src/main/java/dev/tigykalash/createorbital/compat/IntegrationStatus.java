package dev.tigykalash.createorbital.compat;

import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/** Reports the availability of the required Create physics and space-transfer stack. */
public final class IntegrationStatus {
    private IntegrationStatus() {
    }

    public static void logDetectedMods(final Logger logger) {
        final ModList mods = ModList.get();

        final boolean create = isLoaded(mods, logger, "create", "Create");
        final boolean sable = isLoaded(mods, logger, "sable", "Sable");
        final boolean simulated = isLoaded(mods, logger, "simulated", "Create Simulated");
        final boolean aeronautics = isLoaded(mods, logger, "aeronautics", "Create Aeronautics");
        final boolean propulsion = isLoaded(mods, logger, "createpropulsion",
                "Create Propulsion: Simulated");
        final boolean copycats = isLoaded(mods, logger, "copycats", "Copycats+");
        final boolean dimensionalSable = isLoaded(mods, logger, "dimensional_sable", "Dimensional Sable");

        final boolean physicsStackAvailable = create && sable && simulated && aeronautics
                && propulsion && dimensionalSable;

        if (physicsStackAvailable) {
            logger.info("Create: Orbital detected the complete Create / Sable / Simulated / Aeronautics / Propulsion / Dimensional Sable stack.");
        } else {
            logger.info("Create: Orbital physics integration is incomplete; check the required Create ecosystem dependencies and startup log.");
        }

        if (propulsion && !physicsStackAvailable) {
            logger.warn("Create Propulsion: Simulated is installed, but its Create / Sable / Aeronautics base is incomplete.");
        }

        if (!propulsion) {
            logger.info("Create Propulsion: Simulated was not detected; propulsion integration will remain disabled.");
        }
        logger.info(copycats
                ? "Copycats+ detected; thermal shielding reads the selected copycat material."
                : "Copycats+ not detected; dedicated Orbital thermal tiles remain available.");
        logger.info(dimensionalSable
                ? "Required Dimensional Sable detected; cross-dimension physical ship transfers are available."
                : "Required Dimensional Sable is missing; check the NeoForge dependency error before loading a world.");
    }

    private static boolean isLoaded(final ModList mods, final Logger logger,
                                    final String modId, final String displayName) {
        final boolean loaded = mods.isLoaded(modId);
        logger.info("{}: {}", displayName, loaded ? "detected" : "not installed");
        return loaded;
    }
}
