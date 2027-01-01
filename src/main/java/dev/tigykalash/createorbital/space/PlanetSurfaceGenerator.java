package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.space.CelestialSystem.Body;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.server.level.ServerLevel;

/**
 * Generates small, playable game-scale landing sites for solid celestial bodies.
 * These are intentionally compact Minecraft surfaces, not astronomical models.
 */
public final class PlanetSurfaceGenerator {
    private PlanetSurfaceGenerator() {
    }

    public static BlockPos generateLandingSite(ServerLevel level, Body body, int centerX, int centerZ) {
        if (body.id().equals("terra")) {
            int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centerX, centerZ);
            buildLandingPad(level, centerX, groundY, centerZ, Blocks.IRON_BLOCK.defaultBlockState());
            return new BlockPos(centerX, groundY + 8, centerZ);
        }

        int radius = Math.max(8, Math.min(18, (int) Math.round(body.physicalRadius())));
        int centerY = 96;
        BlockPos center = new BlockPos(centerX, centerY, centerZ);
        if (!level.getBlockState(center).is(Blocks.LODESTONE)) {
            BlockState surface = surfaceBlock(body.id());
            BlockState interior = interiorBlock(body.id());
            int radiusSquared = radius * radius;
            int innerSquared = (radius - 1) * (radius - 1);

            for (int dy = -radius; dy <= radius; dy++) {
                int y = centerY + dy;
                if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) continue;
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        int distanceSquared = dx * dx + dy * dy + dz * dz;
                        if (distanceSquared > radiusSquared) continue;
                        BlockState state;
                        if (dx == 0 && dy == 0 && dz == 0) {
                            state = Blocks.LODESTONE.defaultBlockState();
                        } else {
                            state = distanceSquared >= innerSquared ? surface : interior;
                        }
                        level.setBlock(new BlockPos(centerX + dx, y, centerZ + dz), state, 3);
                    }
                }
            }
        }

        int platformY = centerY + radius + 1;
        buildLandingPad(level, centerX, platformY, centerZ, padBlock(body.id()));
        return new BlockPos(centerX, platformY + 8, centerZ);
    }

    private static void buildLandingPad(Level level, int centerX, int y, int centerZ, BlockState material) {
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                BlockState state = Math.abs(dx) == 5 || Math.abs(dz) == 5
                        ? Blocks.CUT_COPPER.defaultBlockState() : material;
                level.setBlock(new BlockPos(centerX + dx, y, centerZ + dz), state, 3);
            }
        }
    }

    private static BlockState surfaceBlock(String id) {
        return switch (id) {
            case "mercury" -> Blocks.TUFF.defaultBlockState();
            case "venus" -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
            case "mars", "phobos", "deimos", "ceres", "vesta" -> Blocks.RED_SANDSTONE.defaultBlockState();
            case "io" -> Blocks.BASALT.defaultBlockState();
            case "luna", "europa", "ganymede", "callisto", "mimas", "enceladus",
                    "rhea", "iapetus", "miranda", "ariel", "umbriel", "titania",
                    "oberon", "triton", "charon" -> Blocks.PACKED_ICE.defaultBlockState();
            case "titan" -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
            case "pluto", "eris", "haumea", "makemake" -> Blocks.BLUE_ICE.defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    private static BlockState interiorBlock(String id) {
        return switch (id) {
            case "europa", "ganymede", "callisto", "mimas", "enceladus", "rhea", "iapetus",
                    "miranda", "ariel", "umbriel", "titania", "oberon", "triton", "charon", "pluto" ->
                    Blocks.PACKED_ICE.defaultBlockState();
            case "venus", "titan", "mars", "io" -> Blocks.TERRACOTTA.defaultBlockState();
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    private static BlockState padBlock(String id) {
        return switch (id) {
            case "luna", "europa", "ganymede", "callisto", "mimas", "enceladus", "rhea",
                    "iapetus", "miranda", "ariel", "umbriel", "titania", "oberon",
                    "triton", "charon", "pluto", "eris", "haumea", "makemake" ->
                    Blocks.QUARTZ_BLOCK.defaultBlockState();
            case "mars", "phobos", "deimos", "ceres", "vesta" -> Blocks.CUT_COPPER.defaultBlockState();
            case "io" -> Blocks.MAGMA_BLOCK.defaultBlockState();
            case "titan", "venus" -> Blocks.ORANGE_CONCRETE.defaultBlockState();
            default -> Blocks.IRON_BLOCK.defaultBlockState();
        };
    }
}
