package dev.tigykalash.createorbital.client;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Client plasma and sparks attached to the real leading faces of a Sable craft. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, value = Dist.CLIENT)
public final class ReentryVisualEffectsHandler {
    private static final TagKey<net.minecraft.world.level.block.Block> THERMAL_SHIELD_BLOCKS =
            TagKey.create(Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "thermal_shield_blocks"));
    private static final TagKey<net.minecraft.world.level.block.Block> THERMAL_SHIELD_MATERIALS =
            TagKey.create(Registries.BLOCK,
                    ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "thermal_shield_materials"));
    private static final Map<UUID, Vector3d> PREVIOUS_POSITIONS = new HashMap<>();
    private static final Map<UUID, Long> LAST_EFFECT_TICK = new HashMap<>();

    private ReentryVisualEffectsHandler() { }

    @SubscribeEvent
    public static void onClientLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ClientLevel level)) return;
        SubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) {
            PREVIOUS_POSITIONS.clear();
            LAST_EFFECT_TICK.clear();
            return;
        }

        Set<UUID> active = new HashSet<>();
        for (SubLevel value : container.getAllSubLevels()) {
            if (!(value instanceof ClientSubLevel ship)) continue;
            UUID id = ship.getUniqueId();
            active.add(id);
            Vector3d center = new Vector3d(ship.logicalPose().position());
            Vector3d previous = PREVIOUS_POSITIONS.put(id, new Vector3d(center));
            if (previous == null) continue;

            Vector3d velocity = new Vector3d(center).sub(previous).mul(20.0D);
            double speed = velocity.length();
            if (!Double.isFinite(speed) || speed < 30.0D) continue;
            long now = level.getGameTime();
            long lastEffect = LAST_EFFECT_TICK.getOrDefault(id, Long.MIN_VALUE);
            if (lastEffect != Long.MIN_VALUE && now - lastEffect < 2L) continue;

            double density = 0.0D;
            for (BlockEntitySubLevelActor actor : ship.getPlot().getBlockEntityActors()) {
                if (actor instanceof AvionicsModuleBlockEntity computer && computer.isComputerModule()) {
                    density = computer.getAtmosphericDensityRatio();
                    break;
                }
            }
            if (!Double.isFinite(density) || density < 0.005D) continue;
            LAST_EFFECT_TICK.put(id, now);

            var bounds = ship.getPlot().getBoundingBox();
            if (bounds == null || bounds.volume() <= 0L || bounds.volume() > 32_768L) continue;
            Quaterniond orientation = new Quaterniond(ship.renderPose().orientation());
            if (!Double.isFinite(orientation.x) || !Double.isFinite(orientation.y)
                    || !Double.isFinite(orientation.z) || !Double.isFinite(orientation.w)
                    || orientation.lengthSquared() < 1.0E-8D) continue;
            orientation.normalize();
            Vector3d localFlow = orientation.transformInverse(new Vector3d(velocity), new Vector3d());
            if (localFlow.lengthSquared() < 1.0E-8D) continue;
            localFlow.normalize();

            double intensity = Math.max(0.15D, Math.min(1.0D,
                    Math.sqrt(density) * speed / 230.0D));
            int emitted = 0;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            outer:
            for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
                for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                    for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                        pos.set(x, y, z);
                        BlockState state = level.getBlockState(pos);
                        if (state.isAir()) continue;
                        Direction leadingFace = null;
                        double incidence = 0.15D;
                        for (Direction face : Direction.values()) {
                            double dot = localFlow.x * face.getStepX()
                                    + localFlow.y * face.getStepY()
                                    + localFlow.z * face.getStepZ();
                            if (dot > incidence && level.isEmptyBlock(pos.relative(face))) {
                                incidence = dot;
                                leadingFace = face;
                            }
                        }
                        if (leadingFace == null) continue;

                        BlockEntity blockEntity = level.getBlockEntity(pos);
                        boolean shielded = isThermalShielded(state, blockEntity);
                        float chance = (float) ((shielded ? 0.14D : 0.42D) * intensity);
                        if (level.getRandom().nextFloat() > chance) continue;

                        double px = x + 0.5D + leadingFace.getStepX() * 0.08D;
                        double py = y + 0.5D + leadingFace.getStepY() * 0.08D;
                        double pz = z + 0.5D + leadingFace.getStepZ() * 0.08D;
                        Vector3d world = ship.renderPose().transformPosition(
                                new Vector3d(px, py, pz), new Vector3d());
                        double driftX = -velocity.x * 0.002D;
                        double driftY = -velocity.y * 0.002D;
                        double driftZ = -velocity.z * 0.002D;
                        level.addParticle(shielded ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                                world.x, world.y, world.z, driftX, driftY, driftZ);
                        if (!shielded && level.getRandom().nextInt(4) == 0) {
                            level.addParticle(ParticleTypes.SMOKE, world.x, world.y, world.z,
                                    driftX * 0.5D, driftY * 0.5D + 0.015D, driftZ * 0.5D);
                        }
                        emitted++;
                        if (emitted >= 24) break outer;
                    }
                }
            }
        }
        PREVIOUS_POSITIONS.keySet().retainAll(active);
        LAST_EFFECT_TICK.keySet().retainAll(active);
    }

    private static boolean isThermalShielded(BlockState state, BlockEntity blockEntity) {
        if (state.is(THERMAL_SHIELD_BLOCKS)) return true;
        if (blockEntity == null) return false;
        try {
            Method method = blockEntity.getClass().getMethod("getMaterial");
            Object material = method.invoke(blockEntity);
            return material instanceof BlockState materialState && materialState.is(THERMAL_SHIELD_MATERIALS);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }
}
