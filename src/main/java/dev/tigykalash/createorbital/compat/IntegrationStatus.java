package dev.tigykalash.createorbital.compat;

import net.neoforged.fml.ModList;
import org.slf4j.Logger;

/**
 * Reports which optional Create ecosystem integrations are available.
 *
 * This class deliberately depends only on NeoForge. The project can still
 * load without any of the optional Create ecosystem mods while compatibility
 * work is in progress.
 */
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
        final boolean dimensionalSable = isLoaded(mods, logger, "dimensionalsable", "Dimensional Sable");

        final boolean physicsStackAvailable = create && sable && simulated && aeronautics;

        if (physicsStackAvailable) {
            logger.info("Create: Orbital detected the Create / Sable / Simulated / Aeronautics stack.");
        } else {
            logger.info("Create: Orbital physics integration is not active; required optional mods are missing.");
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
                ? "Dimensional Sable detected; cross-dimension physical ship transfers are available."
                : "Dimensional Sable not detected; deep-space ship transfers remain disabled.");
    }

    private static boolean isLoaded(final ModList mods, final Logger logger,
                                    final String modId, final String displayName) {
        final boolean loaded = mods.isLoaded(modId);
        logger.info("{}: {}", displayName, loaded ? "detected" : "not installed");
        return loaded;
    }
}
