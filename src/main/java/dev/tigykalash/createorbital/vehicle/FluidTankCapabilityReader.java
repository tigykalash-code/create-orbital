package dev.tigykalash.createorbital.vehicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Reads standard NeoForge fluid capabilities without depending on Create
 * implementation classes. This works with Create Fluid Tanks and other
 * blocks that expose Capabilities.FluidHandler.BLOCK.
 */
public final class FluidTankCapabilityReader {
    public static final int MAX_TANK_COMPARTMENTS = 64;

    private FluidTankCapabilityReader() {
    }

    /**
     * Reads one block capability. For a Create multiblock tank, use one
     * representative/controller position: all sections may expose the same
     * combined handler, so scanning every section would double-count it.
     */
    public static Optional<FluidSourceSnapshot> read(
            final Level level,
            final BlockPos position,
            final Direction side
    ) {
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(position, "position");

        if (!level.hasChunkAt(position)) {
            return Optional.empty();
        }

        final IFluidHandler handler =
                level.getCapability(Capabilities.FluidHandler.BLOCK, position, side);
        if (handler == null) {
            return Optional.empty();
        }

        final int tankCount = handler.getTanks();
        if (tankCount <= 0 || tankCount > MAX_TANK_COMPARTMENTS) {
            return Optional.empty();
        }

        final List<FluidSourceSnapshot.TankCompartment> compartments = new ArrayList<>(tankCount);
        for (int tankIndex = 0; tankIndex < tankCount; tankIndex++) {
            final FluidStack stack = handler.getFluidInTank(tankIndex);
            final int capacityMb = Math.max(0, handler.getTankCapacity(tankIndex));
            final int amountMb = Math.min(capacityMb, Math.max(0, stack.getAmount()));

            String fluidId = "";
            if (!stack.isEmpty()) {
                final ResourceLocation key = BuiltInRegistries.FLUID.getKey(stack.getFluid());
                if (key == null) {
                    return Optional.empty();
                }
                fluidId = key.toString();
            }

            compartments.add(new FluidSourceSnapshot.TankCompartment(
                    fluidId,
                    amountMb,
                    capacityMb
            ));
        }

        return Optional.of(new FluidSourceSnapshot(compartments));
    }
}
