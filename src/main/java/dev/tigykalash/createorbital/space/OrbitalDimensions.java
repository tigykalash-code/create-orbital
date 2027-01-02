package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.CreateOrbital;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** Resource keys for the orbital coordinate spaces. */
public final class OrbitalDimensions {
    public static final ResourceKey<Level> DEEP_SPACE = ResourceKey.create(
            Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "deep_space"));

    private OrbitalDimensions() { }
}
