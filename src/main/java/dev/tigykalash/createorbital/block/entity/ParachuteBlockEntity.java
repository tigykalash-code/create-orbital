package dev.tigykalash.createorbital.block.entity;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import dev.tigykalash.createorbital.space.ThermalProtectionSimulation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/** Persistent parachute switch and physical drag actor for a Sable rocket. */
public final class ParachuteBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    private boolean deployed;
    private long lastParticleTick = Long.MIN_VALUE;

    public ParachuteBlockEntity(BlockPos pos, BlockState state) {
        super(OrbitalBlockEntities.PARACHUTE.get(), pos, state);
    }

    public boolean isDeployed() { return deployed; }

    public String toggleDeployment() {
        deployed = !deployed;
        setChanged();
        Level level = getLevel();
        if (level != null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        return deployed ? "Парашют раскрыт. Торможение включится в атмосфере." : "Парашют убран.";
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep) {
        if (!deployed || handle == null || !handle.isValid()
                || !Double.isFinite(timeStep) || timeStep <= 0.0D || timeStep > 0.25D) return;
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel) || level.isClientSide) return;

        double density = 0.0D;
        for (var actor : subLevel.getPlot().getBlockEntityActors()) {
            if (actor instanceof AvionicsModuleBlockEntity computer && computer.isComputerModule()) {
                density = computer.getAtmosphericDensityRatio();
                break;
            }
        }
        if (!Double.isFinite(density) || density <= 0.001D) return;

        Vector3d velocity = handle.getLinearVelocity(new Vector3d());
        if (!Double.isFinite(velocity.x) || !Double.isFinite(velocity.y)
                || !Double.isFinite(velocity.z)) return;
        double speed = velocity.length();
        if (ThermalProtectionSimulation.shouldTearParachute(density, speed)) {
            deployed = false;
            setChanged();
            Vector3d tearOrigin = new Vector3d(subLevel.logicalPose().position());
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    tearOrigin.x, tearOrigin.y, tearOrigin.z, 18, 1.3D, 0.9D, 1.3D, 0.035D);
            serverLevel.destroyBlock(worldPosition, true);
            return;
        }
        double deceleration = ThermalProtectionSimulation.parachuteDeceleration(density, speed, 0.28D);
        if (deceleration <= 1.0E-5D) return;

        double mass = subLevel.getMassTracker().getMass();
        if (!Double.isFinite(mass) || mass <= 0.0D) return;
        Vector3d worldImpulse = velocity.normalize().mul(-deceleration * mass * timeStep);
        Quaterniond orientation = new Quaterniond(subLevel.logicalPose().orientation());
        if (!Double.isFinite(orientation.x) || !Double.isFinite(orientation.y)
                || !Double.isFinite(orientation.z) || !Double.isFinite(orientation.w)
                || orientation.lengthSquared() < 1.0E-8D) return;
        orientation.normalize();
        Vector3d localImpulse = orientation.transformInverse(worldImpulse, new Vector3d());
        if (Double.isFinite(localImpulse.x) && Double.isFinite(localImpulse.y)
                && Double.isFinite(localImpulse.z)) handle.applyLinearImpulse(localImpulse);

        long now = level.getGameTime();
        if (lastParticleTick == Long.MIN_VALUE || now - lastParticleTick >= 8L) {
            lastParticleTick = now;
            Vector3d origin = new Vector3d(subLevel.logicalPose().position());
            Vector3d flow = new Vector3d(velocity).normalize();
            Vector3d reference = Math.abs(flow.y) < 0.9D
                    ? new Vector3d(0.0D, 1.0D, 0.0D) : new Vector3d(1.0D, 0.0D, 0.0D);
            Vector3d u = flow.cross(reference, new Vector3d()).normalize();
            Vector3d v = flow.cross(u, new Vector3d()).normalize();
            Vector3d canopy = new Vector3d(origin).fma(-3.2D, flow);
            for (int i = 0; i < 24; i++) {
                double angle = Math.PI * 2.0D * i / 24.0D;
                double x = canopy.x + 2.2D * (u.x * Math.cos(angle) + v.x * Math.sin(angle));
                double y = canopy.y + 2.2D * (u.y * Math.cos(angle) + v.y * Math.sin(angle));
                double z = canopy.z + 2.2D * (u.z * Math.cos(angle) + v.z * Math.sin(angle));
                serverLevel.sendParticles(ParticleTypes.CLOUD, x, y, z,
                        1, 0.06D, 0.06D, 0.06D, 0.01D);
            }
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    canopy.x, canopy.y, canopy.z, 5, 0.5D, 0.5D, 0.5D, 0.012D);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("ParachuteDeployed", deployed);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        deployed = tag.getBoolean("ParachuteDeployed");
        lastParticleTick = Long.MIN_VALUE;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}