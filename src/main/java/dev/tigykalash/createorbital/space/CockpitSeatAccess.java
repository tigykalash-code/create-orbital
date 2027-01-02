package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Finds the cockpit computer belonging to the pilot seat currently occupied by a player. */
public final class CockpitSeatAccess {
    private CockpitSeatAccess() { }

    public static BlockPos findPilotSeat(Player player) {
        if (player == null || !(player.getVehicle() instanceof ArmorStand seat)) return null;
        if (!seat.getPersistentData().getBoolean("create_orbital_modular_pilot_seat")) return null;
        long savedPosition = seat.getPersistentData().getLong("create_orbital_modular_pilot_seat_pos");
        BlockPos position = BlockPos.of(savedPosition);
        Level level = player.level();
        return level.hasChunkAt(position)
                && level.getBlockState(position).is(OrbitalBlocks.PILOT_SEAT.get())
                ? position.immutable() : null;
    }

    public static boolean isSeatedInPilotSeat(Player player) {
        return findPilotSeat(player) != null;
    }

    public static AvionicsModuleBlockEntity findComputer(Player player) {
        BlockPos seat = findPilotSeat(player);
        return seat == null ? null : findComputer(player.level(), seat);
    }

    public static AvionicsModuleBlockEntity findComputer(Level level, BlockPos seat) {
        if (level == null || seat == null) return null;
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
}
