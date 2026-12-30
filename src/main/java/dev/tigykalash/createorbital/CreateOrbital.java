package dev.tigykalash.createorbital;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Main entry point for Create: Orbital.
 *
 * Stage 1 intentionally contains only the mod bootstrap. Registries,
 * integrations, and gameplay systems will be added in later milestones.
 */
@Mod(CreateOrbital.MOD_ID)
public final class CreateOrbital {
    public static final String MOD_ID = "create_orbital";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateOrbital() {
        LOGGER.info("Create: Orbital bootstrap initialized.");
    }
}
