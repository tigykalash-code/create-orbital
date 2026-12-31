package dev.tigykalash.createorbital.block.entity;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import java.util.UUID;

/** Persistent capsule controller, hatch and Sable-backed flight telemetry. */
public final class CommandCapsuleBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    private UUID vehicleId;
    private boolean avionicsPowered;
    private boolean hatchOpen;
    private boolean telemetryLinked;
    private double altitude, worldX, worldZ, horizontalSpeed, verticalSpeed, totalSpeed;
    private double pitch, yaw, roll, angularSpeed;
    private int telemetryTicks;

    public CommandCapsuleBlockEntity(BlockPos pos, BlockState state) {
        super(OrbitalBlockEntities.COMMAND_CAPSULE.get(), pos, state);
    }

    public UUID getVehicleId() { return vehicleId; }
    public void setVehicleId(UUID value) { vehicleId = value; setChanged(); }
    public boolean isAvionicsPowered() { return avionicsPowered; }
    public void setAvionicsPowered(boolean value) { avionicsPowered = value; setChanged(); }
    public boolean isHatchOpen() { return hatchOpen; }
    public void toggleHatch() { hatchOpen = !hatchOpen; syncClient(); }

    public boolean isTelemetryLinked() { return telemetryLinked; }
    public double getAltitude() { return altitude; }
    public double getWorldX() { return worldX; }
    public double getWorldZ() { return worldZ; }
    public double getHorizontalSpeed() { return horizontalSpeed; }
    public double getVerticalSpeed() { return verticalSpeed; }
    public double getTotalSpeed() { return totalSpeed; }
    public double getPitch() { return pitch; }
    public double getYaw() { return yaw; }
    public double getRoll() { return roll; }
    public double getAngularSpeed() { return angularSpeed; }

    @Override
    public void sable$tick(ServerSubLevel subLevel) {
        if (++telemetryTicks % 2 != 0) return;
        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (handle == null || !handle.isValid()) {
            if (telemetryLinked) {
                telemetryLinked = false;
                altitude = worldX = worldZ = horizontalSpeed = verticalSpeed = totalSpeed = 0;
                pitch = yaw = roll = angularSpeed = 0;
                syncClient();
            }
            return;
        }
        Vector3d position = new Vector3d(subLevel.logicalPose().position());
        Vector3d linear = handle.getLinearVelocity(new Vector3d());
        Vector3d angular = handle.getAngularVelocity(new Vector3d());
        Quaterniond orientation = new Quaterniond(subLevel.logicalPose().orientation());
        Vector3d euler = orientation.getEulerAnglesXYZ(new Vector3d());
        altitude = position.y;
        worldX = position.x;
        worldZ = position.z;
        horizontalSpeed = Math.sqrt(linear.x * linear.x + linear.z * linear.z);
        verticalSpeed = linear.y;
        totalSpeed = linear.length();
        pitch = Math.toDegrees(euler.x);
        yaw = Math.toDegrees(euler.y);
        roll = Math.toDegrees(euler.z);
        angularSpeed = Math.toDegrees(angular.length());
        telemetryLinked = true;
        syncClient();
    }

    private void syncClient() {
        setChanged();
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (vehicleId != null) tag.putUUID("VehicleId", vehicleId);
        tag.putBoolean("AvionicsPowered", avionicsPowered);
        tag.putBoolean("HatchOpen", hatchOpen);
        tag.putBoolean("TelemetryLinked", telemetryLinked);
        tag.putDouble("TelemetryAltitude", altitude);
        tag.putDouble("TelemetryX", worldX);
        tag.putDouble("TelemetryZ", worldZ);
        tag.putDouble("TelemetryHorizontalSpeed", horizontalSpeed);
        tag.putDouble("TelemetryVerticalSpeed", verticalSpeed);
        tag.putDouble("TelemetryTotalSpeed", totalSpeed);
        tag.putDouble("TelemetryPitch", pitch);
        tag.putDouble("TelemetryYaw", yaw);
        tag.putDouble("TelemetryRoll", roll);
        tag.putDouble("TelemetryAngularSpeed", angularSpeed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        vehicleId = tag.hasUUID("VehicleId") ? tag.getUUID("VehicleId") : null;
        avionicsPowered = tag.getBoolean("AvionicsPowered");
        hatchOpen = tag.getBoolean("HatchOpen");
        telemetryLinked = tag.getBoolean("TelemetryLinked");
        altitude = tag.getDouble("TelemetryAltitude");
        worldX = tag.getDouble("TelemetryX");
        worldZ = tag.getDouble("TelemetryZ");
        horizontalSpeed = tag.getDouble("TelemetryHorizontalSpeed");
        verticalSpeed = tag.getDouble("TelemetryVerticalSpeed");
        totalSpeed = tag.getDouble("TelemetryTotalSpeed");
        pitch = tag.getDouble("TelemetryPitch");
        yaw = tag.getDouble("TelemetryYaw");
        roll = tag.getDouble("TelemetryRoll");
        angularSpeed = tag.getDouble("TelemetryAngularSpeed");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
