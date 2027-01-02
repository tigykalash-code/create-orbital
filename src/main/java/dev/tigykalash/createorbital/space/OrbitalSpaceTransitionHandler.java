package dev.tigykalash.createorbital.space;

import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.compat.DimensionalSableBridge;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.joml.Vector3d;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Cross-dimension Sable transitions are queued from the sublevel actor tick
 * and executed at ServerTickEvent.Post, after Sable has finished iterating
 * the source level's actors and physics containers.
 */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID)
public final class OrbitalSpaceTransitionHandler {
    private static final int MAX_TRANSITIONS_PER_TICK = 2;
    private static final double SURFACE_RETURN_ALTITUDE =
            OrbitalFlightSimulation.ORBIT_ALTITUDE + 64.0D;

    private record Request(UUID subLevelId, ResourceKey<Level> sourceDimension,
                           String bodyId, boolean toDeepSpace) { }

    private static final ConcurrentLinkedQueue<Request> REQUESTS = new ConcurrentLinkedQueue<>();
    private static final Set<UUID> QUEUED = ConcurrentHashMap.newKeySet();
    private static volatile String status = "IDLE";

    private OrbitalSpaceTransitionHandler() { }

    public static String status() {
        return status;
    }

    /** Called from a Sable block-entity actor; only queues and never mutates the container. */
    public static void checkIfNeeded(AvionicsModuleBlockEntity computer, ServerSubLevel subLevel) {
        if (computer == null || subLevel == null || subLevel.isRemoved()) return;
        ServerLevel source = subLevel.getLevel();
        if (source == null || source.isClientSide) return;

        boolean inertialFrame = source.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        OrbitalFlightSimulation.Phase phase = computer.getFlightPhase();
        String bodyId;

        if (!inertialFrame) {
            if (phase != OrbitalFlightSimulation.Phase.LOW_ORBIT
                    && phase != OrbitalFlightSimulation.Phase.TRANSFER
                    && phase != OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT) return;
            bodyId = computer.getFlightCurrentBodyId();
            if (phase == OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT) {
                bodyId = computer.getFlightTargetBodyId();
            }
        } else {
            if (phase != OrbitalFlightSimulation.Phase.DESCENT
                    || computer.getAltitude() > SURFACE_RETURN_ALTITUDE) return;
            bodyId = computer.getFlightTargetBodyId();
        }

        if (!OrbitalCoordinateFrame.supportsSurfaceFrame(bodyId)) {
            status = "NO SURFACE FRAME: " + bodyId;
            return;
        }
        if (!DimensionalSableBridge.isAvailable()) {
            status = "DIMENSIONAL SABLE REQUIRED";
            return;
        }

        UUID id = subLevel.getUniqueId();
        if (QUEUED.add(id)) {
            REQUESTS.add(new Request(id, source.dimension(), bodyId, !inertialFrame));
            status = inertialFrame ? "SURFACE RETURN QUEUED" : "DEEP SPACE TRANSITION QUEUED";
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (int count = 0; count < MAX_TRANSITIONS_PER_TICK; count++) {
            Request request = REQUESTS.poll();
            if (request == null) break;
            try {
                performTransition(server, request);
            } catch (RuntimeException exception) {
                status = "TRANSITION FAILED - CHECK LOG";
            } finally {
                QUEUED.remove(request.subLevelId());
            }
        }
    }

    private static void performTransition(MinecraftServer server, Request request) {
        ServerLevel source = server.getLevel(request.sourceDimension());
        ServerLevel destination = request.toDeepSpace()
                ? server.getLevel(OrbitalDimensions.DEEP_SPACE) : server.overworld();
        if (source == null || destination == null) {
            status = "TRANSITION DIMENSION UNAVAILABLE";
            return;
        }

        ServerSubLevelContainer sourceContainer = SubLevelContainer.getContainer(source);
        ServerSubLevelContainer destinationContainer = SubLevelContainer.getContainer(destination);
        if (sourceContainer == null || destinationContainer == null) {
            status = "SABLE CONTAINER UNAVAILABLE";
            return;
        }

        if (!(sourceContainer.getSubLevel(request.subLevelId()) instanceof ServerSubLevel sourceShip)
                || sourceShip.isRemoved()) {
            status = "SHIP SUBLEVEL NOT FOUND";
            return;
        }
        AvionicsModuleBlockEntity computer = findComputer(sourceShip);
        if (computer == null || !stillMatches(computer, request)) {
            status = "FLIGHT STATE CHANGED";
            return;
        }

        RigidBodyHandle sourceHandle = RigidBodyHandle.of(sourceShip);
        if (sourceHandle == null || !sourceHandle.isValid()) {
            status = "SHIP PHYSICS HANDLE UNAVAILABLE";
            return;
        }

        Vector3d position = new Vector3d(sourceShip.logicalPose().position());
        Vector3d velocity = sourceHandle.getLinearVelocity(new Vector3d());
        if (!finite(position) || !finite(velocity)) {
            status = "INVALID SHIP KINEMATICS";
            return;
        }

        SolarSystemSavedData system = SolarSystemSavedData.get(server.overworld());
        if (!system.isInitialized() && request.toDeepSpace()) {
            system.initializeIfAbsent(request.bodyId(), position.x, position.z, source.getGameTime());
        }
        if (!system.isInitialized()) {
            status = "SOLAR SYSTEM ANCHOR NOT INITIALIZED";
            return;
        }

        long gameTime = source.getGameTime();
        OrbitalCoordinateFrame.Kinematics converted = request.toDeepSpace()
                ? OrbitalCoordinateFrame.surfaceToDeepSpace(
                    request.bodyId(), position, velocity, system, gameTime)
                : OrbitalCoordinateFrame.deepSpaceToSurface(
                    request.bodyId(), position, velocity, system, gameTime);
        Vector3d velocityDelta = new Vector3d(converted.velocity()).sub(velocity);

        DimensionalSableBridge.WarpResult warp = DimensionalSableBridge.warpConnectedShip(
                sourceShip, destination, converted.position());
        if (!warp.succeeded()) {
            status = warp.message();
            return;
        }

        Vector3d zeroAngular = new Vector3d();
        int velocityAdjusted = 0;
        AvionicsModuleBlockEntity movedComputer = null;
        ServerSubLevel movedRoot = null;
        for (UUID movedId : warp.subLevelIds()) {
            if (!(destinationContainer.getSubLevel(movedId) instanceof ServerSubLevel moved)
                    || moved.isRemoved()) continue;
            RigidBodyHandle handle = RigidBodyHandle.of(moved);
            if (handle == null || !handle.isValid()) continue;
            handle.addLinearAndAngularVelocity(velocityDelta, zeroAngular);
            velocityAdjusted++;
            if (movedId.equals(request.subLevelId())) {
                movedRoot = moved;
                movedComputer = findComputer(moved);
            }
        }

        if (movedComputer != null && movedRoot != null) {
            movedComputer.onOrbitalSpaceFrameTransition(
                    movedRoot, request.bodyId(), request.toDeepSpace(), destination.getGameTime());
        }
        status = request.toDeepSpace()
                ? "INERTIAL FRAME ACTIVE"
                : "PLANETARY SURFACE FRAME ACTIVE";
        if (velocityAdjusted == 0) status = "SHIP MOVED; VELOCITY UPDATE PENDING";
    }

    private static AvionicsModuleBlockEntity findComputer(ServerSubLevel subLevel) {
        for (var actor : subLevel.getPlot().getBlockEntityActors()) {
            if (actor instanceof AvionicsModuleBlockEntity computer && computer.isComputerModule()) {
                return computer;
            }
        }
        return null;
    }

    private static boolean stillMatches(AvionicsModuleBlockEntity computer, Request request) {
        if (request.toDeepSpace()) {
            return computer.getFlightPhase() == OrbitalFlightSimulation.Phase.LOW_ORBIT
                    || computer.getFlightPhase() == OrbitalFlightSimulation.Phase.TRANSFER
                    || computer.getFlightPhase() == OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT;
        }
        return computer.getFlightPhase() == OrbitalFlightSimulation.Phase.DESCENT
                && request.bodyId().equals(computer.getFlightTargetBodyId());
    }

    private static boolean finite(Vector3d vector) {
        return vector != null && Double.isFinite(vector.x)
                && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }
}
