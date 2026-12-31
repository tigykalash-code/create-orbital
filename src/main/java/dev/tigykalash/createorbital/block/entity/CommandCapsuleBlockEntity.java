package dev.tigykalash.createorbital.block.entity;

import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * Persistent controller for the 3x3x3 command capsule.
 * Live flight data and controls will be attached after the physical-vehicle adapter is verified.
 */
public final class CommandCapsuleBlockEntity extends BlockEntity {
    private UUID vehicleId;
    private boolean avionicsPowered;

    public CommandCapsuleBlockEntity(BlockPos pos, BlockState state) {
        super(OrbitalBlockEntities.COMMAND_CAPSULE.get(), pos, state);
    }

    public UUID getVehicleId() {
        return vehicleId;
    }

    public void setVehicleId(UUID vehicleId) {
        this.vehicleId = vehicleId;
        setChanged();
    }

    public boolean isAvionicsPowered() {
        return avionicsPowered;
    }

    public void setAvionicsPowered(boolean avionicsPowered) {
        this.avionicsPowered = avionicsPowered;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (vehicleId != null) {
            tag.putUUID("VehicleId", vehicleId);
        }
        tag.putBoolean("AvionicsPowered", avionicsPowered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        vehicleId = tag.hasUUID("VehicleId") ? tag.getUUID("VehicleId") : null;
        avionicsPowered = tag.getBoolean("AvionicsPowered");
    }
}
