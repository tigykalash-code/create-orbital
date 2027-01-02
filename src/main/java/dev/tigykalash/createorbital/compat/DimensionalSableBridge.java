package dev.tigykalash.createorbital.compat;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.UUID;

/** Required reflection-only bridge to the Dimensional Sable 1.1.x ship warper. */
public final class DimensionalSableBridge {
    private static final Logger LOGGER = LoggerFactory.getLogger("Create: Orbital / Dimensional Sable");
    private static final String MOD_ID = "dimensional_sable";
    private static final String WARPER_CLASS = "dev.egg.dimensionalsable.SubLevelWarper";
    private static volatile Method warpMethod;
    private static volatile Method groupMethod;
    private static volatile boolean lookupAttempted;
    private static volatile boolean failureLogged;

    public record WarpResult(
            boolean available,
            int movedSubLevels,
            String message,
            List<UUID> subLevelIds,
            Map<UUID, Vector3d> originalVelocities
    ) {
        public WarpResult {
            subLevelIds = subLevelIds == null ? List.of() : List.copyOf(subLevelIds);
            Map<UUID, Vector3d> copy = new LinkedHashMap<>();
            if (originalVelocities != null) {
                originalVelocities.forEach((id, velocity) -> {
                    if (id != null && velocity != null) copy.put(id, new Vector3d(velocity));
                });
            }
            originalVelocities = Map.copyOf(copy);
        }

        @Override
        public Map<UUID, Vector3d> originalVelocities() {
            Map<UUID, Vector3d> copy = new LinkedHashMap<>();
            originalVelocities.forEach((id, velocity) -> copy.put(id, new Vector3d(velocity)));
            return Map.copyOf(copy);
        }

        public boolean succeeded() {
            return available && movedSubLevels > 0;
        }
    }

    private DimensionalSableBridge() { }

    public static boolean isAvailable() {
        if (!ModList.get().isLoaded(MOD_ID)) return false;
        resolveMethods();
        return warpMethod != null && groupMethod != null;
    }

    /**
     * Warps the full connected Sable group. UUIDs are captured before the
     * source sublevels are removed so the caller can adjust their inertial
     * velocities in the destination physics world.
     */
    public static WarpResult warpConnectedShip(
            ServerSubLevel source, ServerLevel destination, Vector3d destinationPosition) {
        if (source == null || destination == null || destinationPosition == null
                || !Double.isFinite(destinationPosition.x) || !Double.isFinite(destinationPosition.y)
                || !Double.isFinite(destinationPosition.z)) {
            return new WarpResult(false, 0, "INVALID TRANSITION DATA", List.of(), Map.of());
        }
        if (!ModList.get().isLoaded(MOD_ID)) {
            return new WarpResult(false, 0, "DIMENSIONAL SABLE NOT INSTALLED", List.of(), Map.of());
        }

        resolveMethods();
        if (warpMethod == null || groupMethod == null) {
            return new WarpResult(false, 0, "DIMENSIONAL SABLE API NOT FOUND", List.of(), Map.of());
        }

        try {
            Object rawGroup = groupMethod.invoke(null, source);
            if (!(rawGroup instanceof List<?> group) || group.isEmpty()) {
                return new WarpResult(true, 0, "NO CONNECTED SUBLEVELS FOUND", List.of(), Map.of());
            }
            List<UUID> ids = new ArrayList<>(group.size());
            Map<UUID, Vector3d> velocities = new LinkedHashMap<>();
            for (Object entry : group) {
                if (!(entry instanceof ServerSubLevel subLevel)) continue;
                UUID id = subLevel.getUniqueId();
                if (id == null) continue;
                ids.add(id);
                RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
                if (handle != null && handle.isValid()) {
                    Vector3d velocity = handle.getLinearVelocity(new Vector3d());
                    if (finite(velocity)) velocities.put(id, new Vector3d(velocity));
                }
            }
            Object rawMoved = warpMethod.invoke(null, source, group, destination,
                    new Vector3d(destinationPosition), new Quaterniond());
            int moved = rawMoved instanceof Number number ? number.intValue() : 0;
            return new WarpResult(true, Math.max(0, moved),
                    moved > 0 ? "SHIP TRANSITION COMPLETE" : "NO CONNECTED SUBLEVELS MOVED", ids, velocities);
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException exception) {
            Throwable cause = exception instanceof InvocationTargetException invocation
                    && invocation.getCause() != null ? invocation.getCause() : exception;
            logFailure(cause);
            return new WarpResult(true, 0, "TRANSITION FAILED - CHECK LOG", List.of(), Map.of());
        }
    }

    private static void resolveMethods() {
        if (lookupAttempted) return;
        synchronized (DimensionalSableBridge.class) {
            if (lookupAttempted) return;
            lookupAttempted = true;
            try {
                Class<?> owner = Class.forName(WARPER_CLASS, false,
                        DimensionalSableBridge.class.getClassLoader());
                groupMethod = owner.getMethod("getSubLevelGroup", ServerSubLevel.class);
                warpMethod = owner.getMethod("warpConnectedSubLevels",
                        ServerSubLevel.class, List.class, ServerLevel.class, Vector3d.class, Quaterniond.class);
            } catch (ClassNotFoundException | NoSuchMethodException | LinkageError exception) {
                logFailure(exception);
            }
        }
    }

    private static boolean finite(Vector3d vector) {
        return vector != null && Double.isFinite(vector.x)
                && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }

    private static void logFailure(Throwable cause) {
        if (failureLogged) return;
        failureLogged = true;
        LOGGER.error("Required Dimensional Sable 1.1.x warp API could not be used; cross-dimension transfer is blocked.", cause);
    }
}
