package dev.tigykalash.createorbital.block.entity;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.tigykalash.createorbital.block.CommandCapsuleBlock;
import dev.tigykalash.createorbital.block.CommandCapsuleLayout;
import dev.tigykalash.createorbital.block.CommandCapsulePartBlock;
import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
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
    private long hatchUnlockAtGameTime = -1L;
    private int lastInterlockDisplaySecond = -1;
    private static final int HATCH_INTERLOCK_DURATION_TICKS = 60;
    private double altitude, worldX, worldZ, horizontalSpeed, verticalSpeed, totalSpeed;
    private double pitch, yaw, roll, angularSpeed;
    private double groundTrack;
    private boolean groundTrackValid;
    private double localVelocityX, localVelocityY, localVelocityZ;
    private int telemetryTicks;

    // Fictional cabin life-support simulation. Values are gameplay units, not
    // real-world pressure or oxygen engineering specifications.
    private static final double MAX_OXYGEN_RESERVE = 100.0D;
    private static final double MAX_CABIN_PRESSURE = 100.0D;
    private static final double OXYGEN_PER_OCCUPANT_PER_TICK = 0.0005D;
    private static final double HATCH_VENT_RATE_PER_TICK = 0.20D;
    private static final double PRESSURE_RECOVERY_PER_TICK = 0.12D;
    private static final double PRESSURE_LOSS_WITHOUT_OXYGEN_PER_TICK = 0.015D;
    private double oxygenReserve = MAX_OXYGEN_RESERVE;
    private double cabinPressure = MAX_CABIN_PRESSURE;
    private int lifeSupportOccupants;
    private int lastLifeSupportAlertLevel = -1;
    private long lastLifeSupportTickGameTime = Long.MIN_VALUE;
    private int lastOxygenDisplayPercent = -1;
    private int lastPressureDisplayKpa = -1;

    public CommandCapsuleBlockEntity(BlockPos pos, BlockState state) {
        super(OrbitalBlockEntities.COMMAND_CAPSULE.get(), pos, state);
    }

    public UUID getVehicleId() { return vehicleId; }
    public void setVehicleId(UUID value) { vehicleId = value; setChanged(); }
    public boolean isAvionicsPowered() { return avionicsPowered; }
    public void setAvionicsPowered(boolean value) { avionicsPowered = value; setChanged(); }
    public boolean isHatchOpen() { return hatchOpen; }
    public double getOxygenReserve() { return oxygenReserve; }
    public double getCabinPressure() { return cabinPressure; }
    public int getLifeSupportOccupants() { return lifeSupportOccupants; }
    public boolean isOxygenFlowActive() {
        return !hatchOpen && oxygenReserve > 0.0D && lifeSupportOccupants > 0;
    }
    /** 0 = normal, 1 = warning, 2 = critical. */
    public int getLifeSupportStatus() {
        if (oxygenReserve <= 5.0D || cabinPressure <= 20.0D) return 2;
        if (oxygenReserve <= 20.0D || cabinPressure <= 70.0D) return 1;
        return 0;
    }
    public String getLifeSupportStatusLabel() {
        if (getLifeSupportStatus() == 2) return "CRITICAL";
        if (getLifeSupportStatus() == 1) {
            return oxygenReserve <= 20.0D ? "LOW O2" : "LOW PRESS";
        }
        return "NORMAL";
    }
    public boolean isHatchInterlockActive() {
        Level level = getLevel();
        return hatchUnlockAtGameTime > 0L && level != null
                && level.getGameTime() < hatchUnlockAtGameTime;
    }
    public int getHatchInterlockSeconds() {
        Level level = getLevel();
        if (level == null || hatchUnlockAtGameTime <= 0L) return 0;
        long remaining = Math.max(0L, hatchUnlockAtGameTime - level.getGameTime());
        return (int) ((remaining + 19L) / 20L);
    }

    /**
     * Starts a short safety interlock before opening the pressure hatch.
     * A second click during the countdown cancels the opening cycle.
     */
    public void requestHatchToggle(Player player) {
        if (hatchOpen) {
            applyHatchState(false);
            player.displayClientMessage(Component.literal(
                    "Люк закрыт. Контур кабины герметизирован."), true);
            return;
        }

        if (isHatchInterlockActive()) {
            hatchUnlockAtGameTime = -1L;
            lastInterlockDisplaySecond = -1;
            syncClient();
            player.displayClientMessage(Component.literal(
                    "Цикл открытия отменён. Люк остаётся закрытым."), true);
            return;
        }

        Level level = getLevel();
        hatchUnlockAtGameTime = (level == null ? 0L : level.getGameTime())
                + HATCH_INTERLOCK_DURATION_TICKS;
        lastInterlockDisplaySecond = -1;
        syncClient();
        player.displayClientMessage(Component.literal(
                "Предохранитель активирован: проверка давления и разблокировка. 3 секунды."), true);
    }

    /** Called by both the normal block ticker and Sable's sublevel actor. */
    public void tick() {
        tickLifeSupport();
        tickHatchInterlock();
    }

    /**
     * Updates the cabin's simplified oxygen/pressure simulation once per world
     * tick. The guard prevents the regular ticker and Sable actor from applying
     * the same life-support step twice to a moving capsule.
     */
    private void tickLifeSupport() {
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        long gameTime = level.getGameTime();
        if (gameTime == lastLifeSupportTickGameTime) return;
        lastLifeSupportTickGameTime = gameTime;

        int previousOccupants = lifeSupportOccupants;
        AABB cabinBounds = new AABB(
                worldPosition.getX() - 1.0D, worldPosition.getY(), worldPosition.getZ() - 1.0D,
                worldPosition.getX() + 2.0D, worldPosition.getY() + 3.0D, worldPosition.getZ() + 2.0D);
        lifeSupportOccupants = level.getEntitiesOfClass(Player.class, cabinBounds,
                player -> player.isAlive() && !player.isSpectator()).size();

        if (hatchOpen) {
            // Open hatch: cabin atmosphere vents into the game world's exterior.
            cabinPressure = Math.max(0.0D, cabinPressure - HATCH_VENT_RATE_PER_TICK);
        } else if (oxygenReserve > 0.0D) {
            // Closed hatch: the regulator restores pressure gradually, using a
            // small amount of the reserve. Occupants consume reserve over time.
            double pressureBefore = cabinPressure;
            cabinPressure = Math.min(MAX_CABIN_PRESSURE,
                    cabinPressure + PRESSURE_RECOVERY_PER_TICK);
            oxygenReserve -= (cabinPressure - pressureBefore) * 0.02D;
            if (lifeSupportOccupants > 0 && cabinPressure > 0.0D) {
                oxygenReserve -= OXYGEN_PER_OCCUPANT_PER_TICK * lifeSupportOccupants;
            }
        } else if (lifeSupportOccupants > 0) {
            // With an empty reserve, a sealed occupied cabin slowly loses pressure.
            cabinPressure = Math.max(0.0D,
                    cabinPressure - PRESSURE_LOSS_WITHOUT_OXYGEN_PER_TICK * lifeSupportOccupants);
        }

        oxygenReserve = clamp(oxygenReserve, 0.0D, MAX_OXYGEN_RESERVE);
        cabinPressure = clamp(cabinPressure, 0.0D, MAX_CABIN_PRESSURE);

        int alertLevel = getLifeSupportStatus();
        int previousAlertLevel = lastLifeSupportAlertLevel;
        if (alertLevel != previousAlertLevel) {
            if (alertLevel == 2) {
                broadcastLifeSupportMessage(level, cabinPressure <= 20.0D
                        ? "КРИТИЧЕСКОЕ ДАВЛЕНИЕ В КАБИНЕ!"
                        : "КРИТИЧЕСКИЙ ЗАПАС КИСЛОРОДА!");
            } else if (alertLevel == 1) {
                broadcastLifeSupportMessage(level, cabinPressure <= 70.0D
                        ? "НИЗКОЕ ДАВЛЕНИЕ В КАБИНЕ."
                        : "ЗАПАС КИСЛОРОДА НИЗКИЙ.");
            } else if (lastLifeSupportAlertLevel > 0) {
                broadcastLifeSupportMessage(level, "СИСТЕМА ЖИЗНЕОБЕСПЕЧЕНИЯ В НОРМЕ.");
            }
            lastLifeSupportAlertLevel = alertLevel;
        }

        // Update the MFD when a displayed value changes, not on every tick.
        int oxygenDisplay = (int) Math.floor(oxygenReserve);
        int pressureDisplay = (int) Math.round(cabinPressure);
        if (oxygenDisplay != lastOxygenDisplayPercent
                || pressureDisplay != lastPressureDisplayKpa
                || lifeSupportOccupants != previousOccupants
                || alertLevel != previousAlertLevel) {
            lastOxygenDisplayPercent = oxygenDisplay;
            lastPressureDisplayKpa = pressureDisplay;
            syncClient();
        }
    }

    private void broadcastLifeSupportMessage(Level level, String message) {
        if (lifeSupportOccupants <= 0) return;
        AABB bounds = new AABB(
                worldPosition.getX() - 1.0D, worldPosition.getY(), worldPosition.getZ() - 1.0D,
                worldPosition.getX() + 2.0D, worldPosition.getY() + 3.0D, worldPosition.getZ() + 2.0D
        ).inflate(1.0D);
        level.getEntitiesOfClass(Player.class, bounds,
                player -> player.isAlive() && !player.isSpectator())
                .forEach(player -> player.displayClientMessage(Component.literal(message), true));
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    private void tickHatchInterlock() {
        Level level = getLevel();
        if (level == null || level.isClientSide || hatchUnlockAtGameTime <= 0L) return;

        long remaining = hatchUnlockAtGameTime - level.getGameTime();
        if (remaining <= 0L) {
            hatchUnlockAtGameTime = -1L;
            lastInterlockDisplaySecond = -1;
            applyHatchState(true);
            level.getEntitiesOfClass(Player.class, new AABB(worldPosition).inflate(6.0D))
                    .forEach(player -> player.displayClientMessage(Component.literal(
                            "Проверка завершена. Давление выровнено, люк разблокирован."), true));
            return;
        }

        int seconds = (int) ((remaining + 19L) / 20L);
        if (seconds != lastInterlockDisplaySecond) {
            lastInterlockDisplaySecond = seconds;
            syncClient();
        }
    }

    private void applyHatchState(boolean open) {
        hatchOpen = open;
        hatchUnlockAtGameTime = -1L;
        lastInterlockDisplaySecond = -1;
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            BlockState coreState = level.getBlockState(worldPosition);
            if (coreState.is(OrbitalBlocks.COMMAND_CAPSULE.get())) {
                // Collision shapes are cached by BlockState. Mirror the hatch
                // flag into every capsule block state so all 27 cells switch
                // to the matching open/closed collision profile together.
                BlockState updatedCore = coreState.setValue(CommandCapsuleBlock.HATCH_OPEN, open);
                level.setBlock(worldPosition, updatedCore, Block.UPDATE_ALL);
                Direction facing = updatedCore.getValue(CommandCapsuleBlock.FACING);
                for (int part = 0; part < 27; part++) {
                    if (part == CommandCapsuleLayout.CORE_PART) continue;
                    BlockPos partPos = CommandCapsuleLayout.partPosition(worldPosition, part, facing);
                    BlockState partState = level.getBlockState(partPos);
                    if (partState.is(OrbitalBlocks.COMMAND_CAPSULE_PART.get())) {
                        BlockState updatedPart = partState.setValue(CommandCapsulePartBlock.HATCH_OPEN, open);
                        level.setBlock(partPos, updatedPart, Block.UPDATE_ALL);
                    }
                }
            }
        }
        syncClient();
    }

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
    public double getGroundTrack() { return groundTrack; }
    public boolean hasGroundTrack() { return groundTrackValid; }
    public double getLocalVelocityX() { return localVelocityX; }
    public double getLocalVelocityY() { return localVelocityY; }
    public double getLocalVelocityZ() { return localVelocityZ; }

    @Override
    public void sable$tick(ServerSubLevel subLevel) {
        // The ordinary BlockEntity ticker may not run while the capsule is
        // inside a Sable sublevel. Use the same absolute world-time deadline
        // here; duplicate ticker calls cannot shorten the interlock.
        tickLifeSupport();
        tickHatchInterlock();
        if (++telemetryTicks % 2 != 0) return;

        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (handle == null || !handle.isValid()) {
            clearTelemetry();
            return;
        }

        Vector3d position = new Vector3d(subLevel.logicalPose().position());
        Vector3d linear = handle.getLinearVelocity(new Vector3d());
        Vector3d angular = handle.getAngularVelocity(new Vector3d());
        Quaterniond orientation = new Quaterniond(subLevel.logicalPose().orientation());

        // Invalid physics values should never leak to the cockpit screens as
        // NaN/Infinity or make the attitude display jump unpredictably.
        if (!isFinite(position.x) || !isFinite(position.y) || !isFinite(position.z)
                || !isFinite(linear.x) || !isFinite(linear.y) || !isFinite(linear.z)
                || !isFinite(angular.x) || !isFinite(angular.y) || !isFinite(angular.z)
                || !isFinite(orientation.x) || !isFinite(orientation.y)
                || !isFinite(orientation.z) || !isFinite(orientation.w)
                || orientation.lengthSquared() < 1.0E-8D) {
            clearTelemetry();
            return;
        }

        orientation.normalize();
        // The capsule nose points along local -Z. Derive attitude from the
        // rotated basis vectors rather than relying on an ambiguous XYZ Euler
        // extraction order, which produced incorrect headings while banking.
        Vector3d forward = orientation.transform(new Vector3d(0.0D, 0.0D, -1.0D), new Vector3d()).normalize();
        Vector3d right = orientation.transform(new Vector3d(1.0D, 0.0D, 0.0D), new Vector3d()).normalize();
        Vector3d up = orientation.transform(new Vector3d(0.0D, 1.0D, 0.0D), new Vector3d()).normalize();

        double horizontalForward = Math.sqrt(forward.x * forward.x + forward.z * forward.z);
        pitch = Math.toDegrees(Math.atan2(forward.y, horizontalForward));
        yaw = normaliseDegrees(Math.toDegrees(Math.atan2(forward.x, -forward.z)));

        // Construct a level reference frame around the vehicle's forward axis.
        Vector3d referenceRight = new Vector3d(forward).cross(0.0D, 1.0D, 0.0D);
        if (referenceRight.lengthSquared() < 1.0E-8D) {
            referenceRight.set(1.0D, 0.0D, 0.0D);
        } else {
            referenceRight.normalize();
        }
        Vector3d referenceUp = new Vector3d(referenceRight).cross(forward).normalize();
        roll = Math.toDegrees(Math.atan2(-right.dot(referenceUp), up.dot(referenceUp)));

        Vector3d localLinear = orientation.conjugate().transform(linear, new Vector3d());
        altitude = position.y;
        worldX = position.x;
        worldZ = position.z;
        horizontalSpeed = Math.sqrt(linear.x * linear.x + linear.z * linear.z);
        verticalSpeed = linear.y;
        totalSpeed = linear.length();
        angularSpeed = Math.toDegrees(angular.length());
        groundTrackValid = horizontalSpeed > 0.15D;
        if (groundTrackValid) {
            groundTrack = normaliseDegrees(Math.toDegrees(Math.atan2(linear.x, -linear.z)));
        } else {
            groundTrack = yaw;
        }
        localVelocityX = localLinear.x;
        localVelocityY = localLinear.y;
        localVelocityZ = localLinear.z;
        telemetryLinked = true;
        syncClient();
    }

    private void clearTelemetry() {
        if (!telemetryLinked && !groundTrackValid) return;
        telemetryLinked = false;
        groundTrackValid = false;
        altitude = worldX = worldZ = horizontalSpeed = verticalSpeed = totalSpeed = 0.0D;
        pitch = yaw = roll = angularSpeed = groundTrack = 0.0D;
        localVelocityX = localVelocityY = localVelocityZ = 0.0D;
        syncClient();
    }

    private static boolean isFinite(double value) {
        return Double.isFinite(value);
    }

    private static double normaliseDegrees(double value) {
        double result = value % 360.0D;
        return result < 0.0D ? result + 360.0D : result;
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
        tag.putDouble("OxygenReserve", oxygenReserve);
        tag.putDouble("CabinPressure", cabinPressure);
        tag.putLong("HatchUnlockAtGameTime", hatchUnlockAtGameTime);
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
        tag.putDouble("TelemetryGroundTrack", groundTrack);
        tag.putBoolean("TelemetryGroundTrackValid", groundTrackValid);
        tag.putDouble("TelemetryLocalVelocityX", localVelocityX);
        tag.putDouble("TelemetryLocalVelocityY", localVelocityY);
        tag.putDouble("TelemetryLocalVelocityZ", localVelocityZ);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        vehicleId = tag.hasUUID("VehicleId") ? tag.getUUID("VehicleId") : null;
        avionicsPowered = tag.getBoolean("AvionicsPowered");
        hatchOpen = tag.getBoolean("HatchOpen");
        oxygenReserve = tag.contains("OxygenReserve")
                ? clamp(tag.getDouble("OxygenReserve"), 0.0D, MAX_OXYGEN_RESERVE)
                : MAX_OXYGEN_RESERVE;
        cabinPressure = tag.contains("CabinPressure")
                ? clamp(tag.getDouble("CabinPressure"), 0.0D, MAX_CABIN_PRESSURE)
                : MAX_CABIN_PRESSURE;
        lifeSupportOccupants = 0;
        lastLifeSupportAlertLevel = getLifeSupportStatus();
        lastLifeSupportTickGameTime = Long.MIN_VALUE;
        lastOxygenDisplayPercent = (int) Math.floor(oxygenReserve);
        lastPressureDisplayKpa = (int) Math.round(cabinPressure);
        hatchUnlockAtGameTime = tag.contains("HatchUnlockAtGameTime")
                ? tag.getLong("HatchUnlockAtGameTime") : -1L;
        lastInterlockDisplaySecond = -1;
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
        groundTrack = tag.getDouble("TelemetryGroundTrack");
        groundTrackValid = tag.getBoolean("TelemetryGroundTrackValid");
        localVelocityX = tag.getDouble("TelemetryLocalVelocityX");
        localVelocityY = tag.getDouble("TelemetryLocalVelocityY");
        localVelocityZ = tag.getDouble("TelemetryLocalVelocityZ");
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
