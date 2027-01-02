package dev.tigykalash.createorbital.compat;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Optional, reflection-only bridge to Dimensional Sable 1.1.x.
 *
 * Keeping this integration reflective means Create: Orbital still loads on a
 * profile without Dimensional Sable; only cross-dimension ship warping is
 * unavailable in that profile.
 */
public final class DimensionalSableBridge {
    private static final Logger LOGGER = LoggerFactory.getLogger("Create: Orbital / Dimensional Sable");
    private static final String MOD_ID = "dimensionalsable";
    private static final String WARPER_CLASS = "dev.egg.dimensionalsable.SubLevelWarper";
    private static volatile Method warpMethod;
    private static volatile boolean lookupAttempted;
    private static volatile boolean failureLogged;

    public record WarpResult(boolean available, int movedSubLevels, String message) {
        public boolean succeeded() {
            return available && movedSubLevels > 0;
        }
    }

    private DimensionalSableBridge() { }

    public static boolean isAvailable() {
        return ModList.get().isLoaded(MOD_ID) && resolveWarpMethod() != null;
    }

    public static WarpResult warpConnectedShip(
            ServerSubLevel source, ServerLevel destination, Vector3d destinationPosition) {
        if (source == null || destination == null || destinationPosition == null
                || !Double.isFinite(destinationPosition.x) || !Double.isFinite(destinationPosition.y)
                || !Double.isFinite(destinationPosition.z)) {
            return new WarpResult(false, 0, "INVALID TRANSITION DATA");
        }
        if (!ModList.get().isLoaded(MOD_ID)) {
            return new WarpResult(false, 0, "DIMENSIONAL SABLE NOT INSTALLED");
        }
        Method method = resolveWarpMethod();
        if (method == null) return new WarpResult(false, 0, "DIMENSIONAL SABLE API NOT FOUND");

        try {
            Object result = method.invoke(null, source, destination,
                    new Vector3d(destinationPosition), new Quaterniond());
            int moved = result instanceof Number number ? number.intValue() : 0;
            return new WarpResult(true, Math.max(0, moved),
                    moved > 0 ? "SHIP TRANSITION COMPLETE" : "NO CONNECTED SUBLEVELS MOVED");
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException exception) {
            Throwable cause = exception instanceof InvocationTargetException invocation
                    && invocation.getCause() != null ? invocation.getCause() : exception;
            if (!failureLogged) {
                failureLogged = true;
                LOGGER.error("Dimensional Sable could not transfer a spacecraft; transition cancelled.", cause);
            }
            return new WarpResult(true, 0, "TRANSITION FAILED - CHECK LOG");
        }
    }

    private static Method resolveWarpMethod() {
        Method cached = warpMethod;
        if (cached != null) return cached;
        if (lookupAttempted) return null;
        synchronized (DimensionalSableBridge.class) {
            if (warpMethod != null) return warpMethod;
            if (lookupAttempted) return null;
            lookupAttempted = true;
            try {
                Class<?> owner = Class.forName(WARPER_CLASS, false,
                        DimensionalSableBridge.class.getClassLoader());
                warpMethod = owner.getMethod("warpConnectedSubLevels",
                        ServerSubLevel.class, ServerLevel.class, Vector3d.class, Quaterniond.class);
            } catch (ClassNotFoundException | NoSuchMethodException | LinkageError exception) {
                LOGGER.warn("Dimensional Sable is present but its 1.1.x warp API could not be resolved.", exception);
            }
            return warpMethod;
        }
    }
}
