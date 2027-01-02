package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3d;

/** Finds the cockpit computer belonging to the pilot seat currently occupied by a player. */
public final class CockpitSeatAccess {
    private CockpitSeatAccess() { }

    public static BlockPos findPilotSeat(Player player) {
        if (player == null || !(player.getVehicle() instanceof ArmorStand seat)) return null;
        Level level = player.level();
        // The server can validate the exact persisted seat position. The client resolves
        // the same seat from the synchronized passenger anchor because persistent entity
        // data is not guaranteed to be mirrored to it.
        if (!level.isClientSide
                && seat.getPersistentData().getBoolean("create_orbital_modular_pilot_seat")) {
            BlockPos saved = BlockPos.of(
                    seat.getPersistentData().getLong("create_orbital_modular_pilot_seat_pos"));
            return level.hasChunkAt(saved)
                    && level.getBlockState(saved).is(OrbitalBlocks.PILOT_SEAT.get())
                    ? saved.immutable() : null;
        }
        BlockPos origin = BlockPos.containing(seat.position());
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -3; dz <= 3; dz++) {
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (!level.hasChunkAt(candidate)
                            || !level.getBlockState(candidate).is(OrbitalBlocks.PILOT_SEAT.get())) continue;
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance < bestDistance) {
                        best = candidate.immutable();
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    public static boolean isSeatedInPilotSeat(Player player) {
        return findPilotSeat(player) != null;
    }

    public static AvionicsModuleBlockEntity findRoverController(Player player) {
        BlockPos seat = findPilotSeat(player);
        return seat == null ? null : findRoverController(player.level(), seat);
    }

    public static AvionicsModuleBlockEntity findRoverController(Level level, BlockPos seat) {
        if (level == null || seat == null) return null;
        AvionicsModuleBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -5; dy <= 5; dy++) {
                for (int dz = -8; dz <= 8; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 12) continue;
                    BlockPos candidate = seat.offset(dx, dy, dz);
                    if (!level.hasChunkAt(candidate)) continue;
                    if (!(level.getBlockEntity(candidate) instanceof AvionicsModuleBlockEntity module)
                            || !module.isRoverControllerModule()) continue;
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance < bestDistance) {
                        best = module;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    /**
     * Map anchor supports any passenger seat (including Create seats) and a player
     * standing beside the physical vessel. Actual map access still requires a nearby
     * avionics computer, so this does not expose unrelated ships across the world.
     */
    public static BlockPos findMapAnchor(Player player) {
        if (player == null) return null;
        Entity vehicle = player.getVehicle();
        return BlockPos.containing(vehicle == null ? player.position() : vehicle.position()).immutable();
    }

    public static boolean hasMapAccess(Player player) {
        return player != null && findComputer(player) != null;
    }

    public static AvionicsModuleBlockEntity findComputer(Player player) {
        BlockPos anchor = findMapAnchor(player);
        return anchor == null ? null : findComputer(player.level(), anchor);
    }

    public static AvionicsModuleBlockEntity findComputer(Level level, BlockPos seat) {
        if (level == null || seat == null) return null;

        // Sable stores moving craft blocks in a plot at a virtual local position.
        // Resolve the player's world position back into that plot so the map works
        // while walking on the rocket or sitting in a Create passenger seat.
        AvionicsModuleBlockEntity subLevelComputer = findComputerInSubLevels(
                level, new Vector3d(seat.getX() + 0.5D, seat.getY() + 0.5D, seat.getZ() + 0.5D));
        if (subLevelComputer != null) return subLevelComputer;

        AvionicsModuleBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        // A cockpit is deliberately searched locally: this cannot attach the map to a
        // different rocket parked elsewhere in the dimension.
        for (int dx = -16; dx <= 16; dx++) {
            for (int dy = -8; dy <= 8; dy++) {
                for (int dz = -16; dz <= 16; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 24) continue;
                    BlockPos candidate = seat.offset(dx, dy, dz);
                    if (!level.hasChunkAt(candidate)) continue;
                    if (!(level.getBlockEntity(candidate) instanceof AvionicsModuleBlockEntity module)
                            || !module.isComputerModule()) continue;
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance < bestDistance) {
                        best = module;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    private static AvionicsModuleBlockEntity findComputerInSubLevels(Level level, Vector3d worldPosition) {
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || worldPosition == null) return null;

        AvionicsModuleBlockEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (SubLevel subLevel : container.getAllSubLevels()) {
            if (subLevel == null || subLevel.isRemoved()) continue;
            var worldBounds = subLevel.boundingBox();
            if (worldBounds == null
                    || worldPosition.x < worldBounds.minX() - 8.0D
                    || worldPosition.x > worldBounds.maxX() + 8.0D
                    || worldPosition.y < worldBounds.minY() - 8.0D
                    || worldPosition.y > worldBounds.maxY() + 8.0D
                    || worldPosition.z < worldBounds.minZ() - 8.0D
                    || worldPosition.z > worldBounds.maxZ() + 8.0D) {
                continue;
            }

            Vector3d localPosition = subLevel.logicalPose()
                    .transformPositionInverse(new Vector3d(worldPosition));
            var localBounds = subLevel.getPlot().getBoundingBox();
            if (localBounds == null
                    || localPosition.x < localBounds.minX() - 8.0D
                    || localPosition.x > localBounds.maxX() + 8.0D
                    || localPosition.y < localBounds.minY() - 8.0D
                    || localPosition.y > localBounds.maxY() + 8.0D
                    || localPosition.z < localBounds.minZ() - 8.0D
                    || localPosition.z > localBounds.maxZ() + 8.0D) {
                continue;
            }

            for (var actor : subLevel.getPlot().getBlockEntityActors()) {
                if (!(actor instanceof AvionicsModuleBlockEntity module) || !module.isComputerModule()) {
                    continue;
                }
                BlockPos pos = module.getBlockPos();
                double dx = pos.getX() + 0.5D - localPosition.x;
                double dy = pos.getY() + 0.5D - localPosition.y;
                double dz = pos.getZ() + 0.5D - localPosition.z;
                double distance = dx * dx + dy * dy + dz * dz;
                if (distance < bestDistance) {
                    best = module;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }
}
