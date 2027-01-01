package dev.tigykalash.createorbital.space;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;

/** Simple vanilla-block visual for a deployed satellite; no custom entity/model is required. */
public final class SatelliteStructureGenerator {
    private SatelliteStructureGenerator() {
    }

    public static int remove(ServerLevel level, OrbitalSatelliteSavedData.Satellite satellite) {
        BlockPos center = BlockPos.containing(satellite.x(), satellite.y(), satellite.z());
        if (!level.hasChunkAt(center)) level.getChunkAt(center);
        int removed = 0;

        removed += clearIf(level, center, Blocks.IRON_BLOCK.defaultBlockState());
        removed += clearIf(level, center.above(), Blocks.CUT_COPPER.defaultBlockState());
        removed += clearIf(level, center.above(2), Blocks.LIGHTNING_ROD.defaultBlockState());
        removed += clearIf(level, center.below(), Blocks.IRON_BLOCK.defaultBlockState());

        for (int offset = -3; offset <= 3; offset++) {
            if (offset == 0) continue;
            removed += clearIf(level, center.offset(offset, 0, 0), Blocks.BLUE_STAINED_GLASS.defaultBlockState());
            removed += clearIf(level, center.offset(0, 0, offset), Blocks.BLUE_STAINED_GLASS.defaultBlockState());
        }
        removed += clearIf(level, center.offset(4, 0, 0), Blocks.CUT_COPPER.defaultBlockState());
        removed += clearIf(level, center.offset(-4, 0, 0), Blocks.CUT_COPPER.defaultBlockState());
        removed += clearIf(level, center.offset(0, 0, -4), Blocks.CUT_COPPER.defaultBlockState());
        removed += clearIf(level, center.offset(0, 0, 4), Blocks.CUT_COPPER.defaultBlockState());
        removed += clearIf(level, center.offset(5, 0, 0), Blocks.SEA_LANTERN.defaultBlockState());
        removed += clearIf(level, center.offset(-5, 0, 0), Blocks.SEA_LANTERN.defaultBlockState());
        removed += clearIf(level, center.offset(0, 0, -5), Blocks.SEA_LANTERN.defaultBlockState());
        removed += clearIf(level, center.offset(0, 0, 5), Blocks.SEA_LANTERN.defaultBlockState());
        return removed;
    }

    private static int clearIf(ServerLevel level, BlockPos pos,
                                net.minecraft.world.level.block.state.BlockState expected) {
        if (!level.hasChunkAt(pos)) return 0;
        if (!level.getBlockState(pos).equals(expected)) return 0;
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        return 1;
    }

    public static void generate(ServerLevel level, OrbitalSatelliteSavedData.Satellite satellite) {
        BlockPos center = BlockPos.containing(satellite.x(), satellite.y(), satellite.z());
        if (!level.hasChunkAt(center)) {
            level.getChunkAt(center);
        }

        // Main bus and antenna mast.
        level.setBlock(center, Blocks.IRON_BLOCK.defaultBlockState(), 3);
        level.setBlock(center.above(), Blocks.CUT_COPPER.defaultBlockState(), 3);
        level.setBlock(center.above(2), Blocks.LIGHTNING_ROD.defaultBlockState(), 3);
        level.setBlock(center.below(), Blocks.IRON_BLOCK.defaultBlockState(), 3);

        // Four solar-array wings around the bus.
        for (int offset = -3; offset <= 3; offset++) {
            if (offset == 0) continue;
            level.setBlock(center.offset(offset, 0, 0), Blocks.BLUE_STAINED_GLASS.defaultBlockState(), 3);
            level.setBlock(center.offset(0, 0, offset), Blocks.BLUE_STAINED_GLASS.defaultBlockState(), 3);
        }
        level.setBlock(center.offset(4, 0, 0), Blocks.CUT_COPPER.defaultBlockState(), 3);
        level.setBlock(center.offset(-4, 0, 0), Blocks.CUT_COPPER.defaultBlockState(), 3);
        level.setBlock(center.offset(0, 0, -4), Blocks.CUT_COPPER.defaultBlockState(), 3);
        level.setBlock(center.offset(0, 0, 4), Blocks.CUT_COPPER.defaultBlockState(), 3);
        level.setBlock(center.offset(5, 0, 0), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        level.setBlock(center.offset(-5, 0, 0), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        level.setBlock(center.offset(0, 0, -5), Blocks.SEA_LANTERN.defaultBlockState(), 3);
        level.setBlock(center.offset(0, 0, 5), Blocks.SEA_LANTERN.defaultBlockState(), 3);
    }
}
