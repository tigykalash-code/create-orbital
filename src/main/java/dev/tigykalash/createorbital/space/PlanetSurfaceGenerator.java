package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.space.CelestialSystem.Body;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Generates compact block-built celestial bodies and playable landing pads.
 * Body radii are visual gameplay scale, not astronomical measurements.
 */
public final class PlanetSurfaceGenerator {
    public static final int PLANET_CENTER_Y = 96;
    public static final int SUN_VISUAL_RADIUS = 18;

    private PlanetSurfaceGenerator() {
    }

    public static int visualRadius(Body body) {
        return PlanetVisualScale.radiusFor(body.id(), body.physicalRadius());
    }


    /** Creates the non-landable star at the saved solar-system origin. */
    public static void generateSun(ServerLevel level, int centerX, int centerZ) {
        BlockPos center = new BlockPos(centerX, PLANET_CENTER_Y, centerZ);
        if (level.getBlockState(center).is(Blocks.LODESTONE)) return;

        int radius = SUN_VISUAL_RADIUS;
        int radiusSquared = radius * radius;
        for (int dy = -radius; dy <= radius; dy++) {
            int y = PLANET_CENTER_Y + dy;
            if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) continue;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int distanceSquared = dx * dx + dy * dy + dz * dz;
                    if (distanceSquared > radiusSquared) continue;
                    double distance = Math.sqrt(distanceSquared);
                    int pattern = Math.floorMod(dx * 17 + dy * 31 + dz * 13, 7);
                    BlockState state;
                    if (distance >= radius - 1.5D) {
                        state = switch (pattern) {
                            case 0, 1 -> Blocks.ORANGE_CONCRETE.defaultBlockState();
                            case 2 -> Blocks.YELLOW_CONCRETE.defaultBlockState();
                            case 3 -> Blocks.MAGMA_BLOCK.defaultBlockState();
                            case 4 -> Blocks.SHROOMLIGHT.defaultBlockState();
                            default -> Blocks.GLOWSTONE.defaultBlockState();
                        };
                    } else if (distance >= radius * 0.66D) {
                        state = switch (pattern) {
                            case 0 -> Blocks.ORANGE_CONCRETE.defaultBlockState();
                            case 1, 2 -> Blocks.YELLOW_CONCRETE.defaultBlockState();
                            case 3, 4 -> Blocks.GLOWSTONE.defaultBlockState();
                            default -> Blocks.SHROOMLIGHT.defaultBlockState();
                        };
                    } else {
                        state = pattern < 4
                                ? Blocks.GLOWSTONE.defaultBlockState()
                                : Blocks.SHROOMLIGHT.defaultBlockState();
                    }
                    level.setBlock(new BlockPos(centerX + dx, y, centerZ + dz), state, 2);
                }
            }
        }

        // Short irregular corona rays make the star recognizable from afar.
        for (int offset = radius + 1; offset <= radius + 3; offset++) {
            if (offset == radius + 2) {
                level.setBlock(center.offset(offset, 0, 0), Blocks.YELLOW_CONCRETE.defaultBlockState(), 2);
                level.setBlock(center.offset(-offset, 0, 0), Blocks.ORANGE_CONCRETE.defaultBlockState(), 2);
                level.setBlock(center.offset(0, 0, offset), Blocks.YELLOW_CONCRETE.defaultBlockState(), 2);
                level.setBlock(center.offset(0, 0, -offset), Blocks.ORANGE_CONCRETE.defaultBlockState(), 2);
            }
            if (offset == radius + 1) {
                level.setBlock(center.offset(offset, 1, offset), Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
                level.setBlock(center.offset(-offset, -1, -offset), Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
            }
        }

        // The marker is written last so a server interruption does not leave a
        // partially generated star that future visits consider complete.
        level.setBlock(center, Blocks.LODESTONE.defaultBlockState(), 3);
    }

    /** Builds the visible body before a spacecraft is moved into its orbit. */
    public static void generateOrbitBody(ServerLevel level, Body body, int centerX, int centerZ) {
        if (body.id().equals("terra")) return;
        generateBody(level, body, centerX, centerZ);
    }

    public static BlockPos generateLandingSite(ServerLevel level, Body body, int centerX, int centerZ) {
        if (body.id().equals("terra")) {
            int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, centerX, centerZ);
            buildLandingPad(level, centerX, groundY, centerZ, Blocks.IRON_BLOCK.defaultBlockState());
            return new BlockPos(centerX, groundY + 8, centerZ);
        }

        int radius = visualRadius(body);
        generateBody(level, body, centerX, centerZ);
        int platformY = PLANET_CENTER_Y + radius + 1;
        buildLandingPad(level, centerX, platformY, centerZ, padBlock(body.id()));
        return new BlockPos(centerX, platformY + 8, centerZ);
    }

    private static void generateBody(ServerLevel level, Body body, int centerX, int centerZ) {
        BlockPos center = new BlockPos(centerX, PLANET_CENTER_Y, centerZ);
        if (level.getBlockState(center).is(Blocks.LODESTONE)) {
            if (body.id().equals("saturn")) generateSaturnRings(level, centerX, centerZ, visualRadius(body));
            generateSurfaceLandmarks(level, body.id(), centerX, centerZ, visualRadius(body));
            return;
        }

        int radius = visualRadius(body);
        int radiusSquared = radius * radius;
        int innerSquared = (radius - 1) * (radius - 1);
        BlockState interior = interiorBlock(body.id());

        for (int dy = -radius; dy <= radius; dy++) {
            int y = PLANET_CENTER_Y + dy;
            if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) continue;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    int distanceSquared = dx * dx + dy * dy + dz * dz;
                    if (distanceSquared > radiusSquared) continue;

                    BlockState state;
                    if (distanceSquared >= innerSquared) {
                        state = surfaceBlock(body.id(), dx, dy, dz, radius);
                    } else {
                        state = interior;
                    }
                    level.setBlock(new BlockPos(centerX + dx, y, centerZ + dz), state, 2);
                }
            }
        }

        if (body.id().equals("saturn")) generateSaturnRings(level, centerX, centerZ, radius);
        generateSurfaceCraters(level, body.id(), centerX, centerZ, radius);
        generateSurfaceLandmarks(level, body.id(), centerX, centerZ, radius);

        // Write the completion marker only after the body, rings, craters and
        // landmarks are fully generated. If interrupted earlier, the next visit can rebuild.
        level.setBlock(center, Blocks.LODESTONE.defaultBlockState(), 3);
    }

    private static void generateSaturnRings(ServerLevel level, int centerX, int centerZ, int radius) {
        int inner = radius + 4;
        int outer = radius + 15;
        int y = PLANET_CENTER_Y + 2;
        for (int dx = -outer; dx <= outer; dx++) {
            for (int dz = -outer; dz <= outer; dz++) {
                double distance = Math.sqrt((double) dx * dx + (double) dz * dz);
                if (distance < inner || distance > outer) continue;
                BlockState ring = ((int) distance % 7 == 0)
                        ? Blocks.SMOOTH_STONE.defaultBlockState()
                        : Blocks.QUARTZ_BLOCK.defaultBlockState();
                level.setBlock(new BlockPos(centerX + dx, y, centerZ + dz), ring, 2);
            }
        }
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



    private static void generateSurfaceLandmarks(
            ServerLevel level, String bodyId, int centerX, int centerZ, int radius) {
        for (PlanetarySurfaceFeatureSimulation.LandmarkSite site
                : PlanetarySurfaceFeatureSimulation.landmarkSites(
                        bodyId, centerX, PLANET_CENTER_Y, centerZ, radius)) {
            BlockPos base = BlockPos.containing(site.x(), site.y(), site.z());
            switch (site.landmark().type()) {
                case SURVEY_BEACON -> buildSurveyBeacon(level, base);
                case PROBE -> buildProbeSite(level, base);
                case OUTPOST -> buildResearchOutpost(level, base);
                case ICE_GEYSER -> buildIceGeyser(level, base);
                case VOLCANIC_VENT -> buildVolcanicVent(level, base);
                case RELAY -> buildRelay(level, base);
            }
        }
    }

    private static void buildSurveyBeacon(ServerLevel level, BlockPos base) {
        level.setBlock(base, Blocks.CUT_COPPER.defaultBlockState(), 2);
        level.setBlock(base.above(), Blocks.IRON_BLOCK.defaultBlockState(), 2);
        level.setBlock(base.above(2), Blocks.SEA_LANTERN.defaultBlockState(), 2);
        level.setBlock(base.above(3), Blocks.LIGHTNING_ROD.defaultBlockState(), 3);
    }

    private static void buildProbeSite(ServerLevel level, BlockPos base) {
        level.setBlock(base, Blocks.IRON_BLOCK.defaultBlockState(), 2);
        level.setBlock(base.above(), Blocks.CUT_COPPER.defaultBlockState(), 2);
        level.setBlock(base.above(2), Blocks.LIGHTNING_ROD.defaultBlockState(), 3);
        level.setBlock(base.east(), Blocks.IRON_BLOCK.defaultBlockState(), 2);
        level.setBlock(base.west(), Blocks.IRON_BLOCK.defaultBlockState(), 2);
        level.setBlock(base.north(), Blocks.BLUE_STAINED_GLASS.defaultBlockState(), 2);
        level.setBlock(base.south(), Blocks.BLUE_STAINED_GLASS.defaultBlockState(), 2);
    }

    private static void buildResearchOutpost(ServerLevel level, BlockPos base) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(base.offset(dx, 0, dz), Blocks.SMOOTH_STONE.defaultBlockState(), 2);
            }
        }
        for (int dx : new int[]{-2, 2}) {
            for (int dz : new int[]{-2, 2}) {
                BlockPos corner = base.offset(dx, 1, dz);
                level.setBlock(corner, Blocks.IRON_BLOCK.defaultBlockState(), 2);
                level.setBlock(corner.above(), Blocks.GLASS.defaultBlockState(), 2);
                level.setBlock(corner.above(2), Blocks.SEA_LANTERN.defaultBlockState(), 3);
            }
        }
        level.setBlock(base.above(), Blocks.CUT_COPPER.defaultBlockState(), 2);
        level.setBlock(base.above(2), Blocks.LIGHTNING_ROD.defaultBlockState(), 3);
    }

    private static void buildIceGeyser(ServerLevel level, BlockPos base) {
        level.setBlock(base, Blocks.BLUE_ICE.defaultBlockState(), 2);
        level.setBlock(base.above(), Blocks.PACKED_ICE.defaultBlockState(), 2);
        level.setBlock(base.above(2), Blocks.BLUE_ICE.defaultBlockState(), 2);
        level.setBlock(base.above(3), Blocks.SNOW_BLOCK.defaultBlockState(), 2);
        level.setBlock(base.east(), Blocks.PACKED_ICE.defaultBlockState(), 2);
        level.setBlock(base.west(), Blocks.PACKED_ICE.defaultBlockState(), 2);
    }

    private static void buildVolcanicVent(ServerLevel level, BlockPos base) {
        level.setBlock(base, Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
        level.setBlock(base.above(), Blocks.BASALT.defaultBlockState(), 2);
        level.setBlock(base.above(2), Blocks.MAGMA_BLOCK.defaultBlockState(), 2);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (Math.abs(dx) + Math.abs(dz) <= 2) {
                    level.setBlock(base.offset(dx, 0, dz), Blocks.BLACKSTONE.defaultBlockState(), 2);
                }
            }
        }
    }

    private static void buildRelay(ServerLevel level, BlockPos base) {
        level.setBlock(base, Blocks.CUT_COPPER.defaultBlockState(), 2);
        level.setBlock(base.above(), Blocks.REDSTONE_LAMP.defaultBlockState(), 2);
        level.setBlock(base.above(2), Blocks.LIGHTNING_ROD.defaultBlockState(), 3);
        level.setBlock(base.east(), Blocks.COPPER_BLOCK.defaultBlockState(), 2);
        level.setBlock(base.west(), Blocks.COPPER_BLOCK.defaultBlockState(), 2);
    }

    private static void generateSurfaceCraters(
            ServerLevel level, String bodyId, int centerX, int centerZ, int radius) {
        for (PlanetarySurfaceFeatureSimulation.Crater crater
                : PlanetarySurfaceFeatureSimulation.cratersFor(bodyId, radius)) {
            double cosLimit = Math.cos(crater.angularRadius());
            int extent = Math.min(radius, crater.depth() + 3);
            // Craters only touch the outer shell; their deterministic spherical
            // directions make the generated body identical for every player.
            for (int dy = -radius; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        double distance = Math.sqrt((double) dx * dx + (double) dy * dy + (double) dz * dz);
                        if (distance < radius - extent || distance > radius + 0.5D || distance < 1.0E-6D) {
                            continue;
                        }
                        double dot = (dx * crater.normalX() + dy * crater.normalY()
                                + dz * crater.normalZ()) / distance;
                        if (dot < cosLimit) continue;
                        double angle = Math.acos(Math.max(-1.0D, Math.min(1.0D, dot)));
                        double craterRadius = PlanetarySurfaceFeatureSimulation.craterSurfaceRadius(
                                radius, crater, angle);
                        BlockPos position = new BlockPos(centerX + dx, PLANET_CENTER_Y + dy, centerZ + dz);
                        if (angle > crater.angularRadius() * 0.82D
                                && distance >= radius - 0.45D) {
                            level.setBlock(position, craterRimBlock(bodyId), 2);
                        } else if (distance > craterRadius && distance <= radius + 0.1D) {
                            level.setBlock(position, Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
        }
    }

    private static BlockState craterRimBlock(String bodyId) {
        return switch (bodyId) {
            case "mars", "phobos", "deimos", "ceres", "vesta" ->
                    Blocks.CUT_RED_SANDSTONE.defaultBlockState();
            case "luna", "europa", "ganymede", "callisto", "mimas", "enceladus",
                    "rhea", "iapetus", "miranda", "ariel", "umbriel", "titania",
                    "oberon", "triton", "pluto", "charon", "eris", "haumea", "makemake" ->
                    Blocks.SNOW_BLOCK.defaultBlockState();
            case "io" -> Blocks.MAGMA_BLOCK.defaultBlockState();
            default -> Blocks.TUFF.defaultBlockState();
        };
    }

    private static BlockState surfaceBlock(String id, int dx, int dy, int dz, int radius) {
        if (id.equals("jupiter")) {
            if (dy >= -3 && dy <= 3 && dx > radius / 3 && Math.abs(dz) < radius / 4) {
                return Blocks.RED_TERRACOTTA.defaultBlockState();
            }
            if (dy > radius / 3) return Blocks.WHITE_CONCRETE.defaultBlockState();
            if (dy > 0) return Blocks.ORANGE_TERRACOTTA.defaultBlockState();
            if (dy > -radius / 3) return Blocks.WHITE_CONCRETE.defaultBlockState();
            return Blocks.YELLOW_TERRACOTTA.defaultBlockState();
        }
        if (id.equals("saturn")) {
            if (dy > radius / 3) return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            if (dy > 0) return Blocks.YELLOW_TERRACOTTA.defaultBlockState();
            if (dy > -radius / 3) return Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            return Blocks.ORANGE_TERRACOTTA.defaultBlockState();
        }
        PlanetaryBiomeSimulation.Biome biome = PlanetaryBiomeSimulation.at(
                id, dx, dy, dz, radius);
        int geologyVariant = PlanetarySurfaceFeatureSimulation.surfaceVariant(id, dx, dy, dz);
        int variant = Math.floorMod(geologyVariant + biome.materialVariant(), 4);
        BlockState regional = regionalBiomeSurfaceBlock(biome, variant);
        if (regional != null) return regional;
        return switch (id) {
            case "mercury" -> switch (variant) {
                case 0 -> Blocks.TUFF.defaultBlockState();
                case 1 -> Blocks.ANDESITE.defaultBlockState();
                case 2 -> Blocks.STONE.defaultBlockState();
                default -> Blocks.DIORITE.defaultBlockState();
            };
            case "venus" -> switch (variant) {
                case 0, 1 -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
                case 2 -> Blocks.YELLOW_TERRACOTTA.defaultBlockState();
                default -> Blocks.MAGMA_BLOCK.defaultBlockState();
            };
            case "mars" -> switch (variant) {
                case 0, 1 -> Blocks.RED_SANDSTONE.defaultBlockState();
                case 2 -> Blocks.RED_SAND.defaultBlockState();
                default -> Blocks.TERRACOTTA.defaultBlockState();
            };
            case "phobos", "deimos", "ceres", "vesta" -> switch (variant) {
                case 0, 1 -> Blocks.RED_SANDSTONE.defaultBlockState();
                case 2 -> Blocks.TUFF.defaultBlockState();
                default -> Blocks.ANDESITE.defaultBlockState();
            };
            case "io" -> switch (variant) {
                case 0 -> Blocks.BASALT.defaultBlockState();
                case 1 -> Blocks.BLACKSTONE.defaultBlockState();
                case 2 -> Blocks.MAGMA_BLOCK.defaultBlockState();
                default -> Blocks.YELLOW_TERRACOTTA.defaultBlockState();
            };
            case "luna", "mimas", "rhea", "iapetus", "miranda", "ariel", "umbriel",
                    "titania", "oberon", "charon" -> switch (variant) {
                case 0, 1 -> Blocks.PACKED_ICE.defaultBlockState();
                case 2 -> Blocks.CALCITE.defaultBlockState();
                default -> Blocks.SNOW_BLOCK.defaultBlockState();
            };
            case "europa", "ganymede", "callisto", "enceladus", "triton" -> switch (variant) {
                case 0, 1 -> Blocks.PACKED_ICE.defaultBlockState();
                case 2 -> Blocks.BLUE_ICE.defaultBlockState();
                default -> Blocks.SNOW_BLOCK.defaultBlockState();
            };
            case "titan" -> switch (variant) {
                case 0, 1 -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
                case 2 -> Blocks.BLACKSTONE.defaultBlockState();
                default -> Blocks.YELLOW_TERRACOTTA.defaultBlockState();
            };
            case "uranus" -> switch (variant) {
                case 0, 1 -> Blocks.CYAN_TERRACOTTA.defaultBlockState();
                case 2 -> Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState();
                default -> Blocks.PACKED_ICE.defaultBlockState();
            };
            case "neptune" -> switch (variant) {
                case 0, 1 -> Blocks.BLUE_ICE.defaultBlockState();
                case 2 -> Blocks.PACKED_ICE.defaultBlockState();
                default -> Blocks.CYAN_TERRACOTTA.defaultBlockState();
            };
            case "pluto", "eris", "haumea", "makemake" -> switch (variant) {
                case 0, 1 -> Blocks.BLUE_ICE.defaultBlockState();
                case 2 -> Blocks.PACKED_ICE.defaultBlockState();
                default -> Blocks.SNOW_BLOCK.defaultBlockState();
            };
            default -> Blocks.STONE.defaultBlockState();
        };
    }

    /** Visible material palettes for the generated planetary biome regions. */
    private static BlockState regionalBiomeSurfaceBlock(
            PlanetaryBiomeSimulation.Biome biome, int variant) {
        return switch (biome.kind()) {
            case TERRA_GRASSLAND -> switch (variant) {
                case 0 -> Blocks.GRASS_BLOCK.defaultBlockState();
                case 1 -> Blocks.COARSE_DIRT.defaultBlockState();
                case 2 -> Blocks.MOSS_BLOCK.defaultBlockState();
                default -> Blocks.STONE.defaultBlockState();
            };
            case TERRA_HIGHLANDS -> switch (variant) {
                case 0 -> Blocks.STONE.defaultBlockState();
                case 1 -> Blocks.ANDESITE.defaultBlockState();
                case 2 -> Blocks.TUFF.defaultBlockState();
                default -> Blocks.GRAVEL.defaultBlockState();
            };
            case TERRA_WETLANDS -> switch (variant) {
                case 0 -> Blocks.MUD.defaultBlockState();
                case 1 -> Blocks.CLAY.defaultBlockState();
                case 2 -> Blocks.MOSS_BLOCK.defaultBlockState();
                default -> Blocks.COARSE_DIRT.defaultBlockState();
            };
            case TERRA_POLAR, MARS_POLAR, TITAN_POLAR -> switch (variant) {
                case 0 -> Blocks.SNOW_BLOCK.defaultBlockState();
                case 1 -> Blocks.PACKED_ICE.defaultBlockState();
                case 2 -> Blocks.BLUE_ICE.defaultBlockState();
                default -> Blocks.CALCITE.defaultBlockState();
            };
            case MARS_DUNES -> switch (variant) {
                case 0, 1 -> Blocks.RED_SAND.defaultBlockState();
                case 2 -> Blocks.RED_SANDSTONE.defaultBlockState();
                default -> Blocks.TERRACOTTA.defaultBlockState();
            };
            case MARS_IRON_RIDGES -> switch (variant) {
                case 0 -> Blocks.RED_TERRACOTTA.defaultBlockState();
                case 1 -> Blocks.TERRACOTTA.defaultBlockState();
                case 2 -> Blocks.TUFF.defaultBlockState();
                default -> Blocks.ANDESITE.defaultBlockState();
            };
            case MARS_BASALT_PLAINS -> switch (variant) {
                case 0 -> Blocks.BASALT.defaultBlockState();
                case 1 -> Blocks.BLACKSTONE.defaultBlockState();
                case 2 -> Blocks.TUFF.defaultBlockState();
                default -> Blocks.RED_SANDSTONE.defaultBlockState();
            };
            case LUNAR_MARIA -> switch (variant) {
                case 0 -> Blocks.DEEPSLATE.defaultBlockState();
                case 1 -> Blocks.POLISHED_BASALT.defaultBlockState();
                case 2 -> Blocks.BLACKSTONE.defaultBlockState();
                default -> Blocks.TUFF.defaultBlockState();
            };
            case LUNAR_HIGHLANDS -> switch (variant) {
                case 0 -> Blocks.CALCITE.defaultBlockState();
                case 1 -> Blocks.TUFF.defaultBlockState();
                case 2 -> Blocks.ANDESITE.defaultBlockState();
                default -> Blocks.DIORITE.defaultBlockState();
            };
            case VENUS_VOLCANIC_PLATEAU, IO_LAVA_FIELDS -> switch (variant) {
                case 0 -> Blocks.MAGMA_BLOCK.defaultBlockState();
                case 1 -> Blocks.BASALT.defaultBlockState();
                case 2 -> Blocks.BLACKSTONE.defaultBlockState();
                default -> Blocks.NETHERRACK.defaultBlockState();
            };
            case VENUS_SULFUR_BASIN, IO_SULFUR_FIELDS -> switch (variant) {
                case 0 -> Blocks.YELLOW_TERRACOTTA.defaultBlockState();
                case 1 -> Blocks.YELLOW_CONCRETE.defaultBlockState();
                case 2 -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
                default -> Blocks.MAGMA_BLOCK.defaultBlockState();
            };
            case TITAN_ORGANIC_DUNES -> switch (variant) {
                case 0 -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
                case 1 -> Blocks.BROWN_TERRACOTTA.defaultBlockState();
                case 2 -> Blocks.COARSE_DIRT.defaultBlockState();
                default -> Blocks.BLACKSTONE.defaultBlockState();
            };
            case TITAN_METHANE_PLAINS -> switch (variant) {
                case 0 -> Blocks.BLACKSTONE.defaultBlockState();
                case 1 -> Blocks.PACKED_ICE.defaultBlockState();
                case 2 -> Blocks.ORANGE_TERRACOTTA.defaultBlockState();
                default -> Blocks.YELLOW_TERRACOTTA.defaultBlockState();
            };
            case ICE_FRACTURES -> switch (variant) {
                case 0 -> Blocks.BLUE_ICE.defaultBlockState();
                case 1 -> Blocks.PACKED_ICE.defaultBlockState();
                case 2 -> Blocks.CALCITE.defaultBlockState();
                default -> Blocks.SNOW_BLOCK.defaultBlockState();
            };
            case ICE_PLAINS -> switch (variant) {
                case 0 -> Blocks.PACKED_ICE.defaultBlockState();
                case 1 -> Blocks.SNOW_BLOCK.defaultBlockState();
                case 2 -> Blocks.BLUE_ICE.defaultBlockState();
                default -> Blocks.CALCITE.defaultBlockState();
            };
            case MERCURY_SCORCHED_PLAINS -> switch (variant) {
                case 0 -> Blocks.STONE.defaultBlockState();
                case 1 -> Blocks.TUFF.defaultBlockState();
                case 2 -> Blocks.ANDESITE.defaultBlockState();
                default -> Blocks.DEEPSLATE.defaultBlockState();
            };
            case MERCURY_CRATER_FIELDS -> switch (variant) {
                case 0 -> Blocks.TUFF.defaultBlockState();
                case 1 -> Blocks.DIORITE.defaultBlockState();
                case 2 -> Blocks.DEEPSLATE.defaultBlockState();
                default -> Blocks.STONE.defaultBlockState();
            };
            default -> null;
        };
    }

    private static BlockState interiorBlock(String id) {
        return switch (id) {
            case "europa", "ganymede", "callisto", "mimas", "enceladus", "rhea", "iapetus",
                    "miranda", "ariel", "umbriel", "titania", "oberon", "triton", "charon",
                    "pluto", "eris", "haumea", "makemake" -> Blocks.PACKED_ICE.defaultBlockState();
            case "venus", "titan", "mars", "io", "jupiter", "saturn" -> Blocks.TERRACOTTA.defaultBlockState();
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
