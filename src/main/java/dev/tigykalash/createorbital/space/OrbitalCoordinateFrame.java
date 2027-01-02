package dev.tigykalash.createorbital.space;

import org.joml.Vector3d;

/**
 * Converts a physical vessel between a static planetary surface anchor and
 * the moving heliocentric frame used by the deep-space dimension.
 *
 * Voxel terrain remains fixed in its generated surface dimension. In deep
 * space, each body follows the current nested ephemeris. The velocity change
 * includes the body's translational orbital velocity, so a vessel leaves the
 * planet with the correct inertial velocity and returns with a planet-relative
 * velocity.
 */
public final class OrbitalCoordinateFrame {
    private static final long VELOCITY_SAMPLE_TICKS = 4L;

    public record Kinematics(Vector3d position, Vector3d velocity) {
        public Kinematics {
            position = position == null ? new Vector3d() : new Vector3d(position);
            velocity = velocity == null ? new Vector3d() : new Vector3d(velocity);
        }

        @Override
        public Vector3d position() {
            return new Vector3d(position);
        }

        @Override
        public Vector3d velocity() {
            return new Vector3d(velocity);
        }
    }

    private OrbitalCoordinateFrame() { }

    public static boolean supportsSurfaceFrame(String bodyId) {
        return bodyId != null
                && CelestialSystem.findBody(bodyId).filter(Body -> Body.isLandable()).isPresent()
                && !"sol".equals(bodyId);
    }

    /** Static centre matching the generated block-built sphere or Terra terrain. */
    public static Vector3d surfaceAnchor(String bodyId, SolarSystemSavedData system, long gameTime) {
        requireFrame(bodyId, system);
        CelestialSystem.Position saved = system.worldPosition(bodyId, gameTime);
        double centerY = "terra".equals(bodyId) ? 0.0D : PlanetSurfaceGenerator.PLANET_CENTER_Y;
        return new Vector3d(saved.x(), centerY, saved.z());
    }

    /** Current moving centre in the heliocentric deep-space reference frame. */
    public static Vector3d deepSpaceCentre(String bodyId, SolarSystemSavedData system, long gameTime) {
        requireFrame(bodyId, system);
        CelestialSystem.Position current = CelestialSystem.positionAt(bodyId, gameTime);
        double centerY = "terra".equals(bodyId) ? 0.0D : PlanetSurfaceGenerator.PLANET_CENTER_Y;
        return new Vector3d(
                system.originX() + current.x(),
                centerY + current.y(),
                system.originZ() + current.z());
    }

    /** Translation velocity of the body in the inertial solar reference frame, in blocks/second. */
    public static Vector3d orbitalVelocity(String bodyId, long gameTime) {
        if (!supportsSurfaceFrame(bodyId)) return new Vector3d();
        long before = Math.max(0L, gameTime - VELOCITY_SAMPLE_TICKS);
        long after = gameTime + VELOCITY_SAMPLE_TICKS;
        double seconds = (after - before) / 20.0D;
        if (seconds <= 0.0D) return new Vector3d();
        CelestialSystem.Position p0 = CelestialSystem.positionAt(bodyId, before);
        CelestialSystem.Position p1 = CelestialSystem.positionAt(bodyId, after);
        return new Vector3d(
                (p1.x() - p0.x()) / seconds,
                (p1.y() - p0.y()) / seconds,
                (p1.z() - p0.z()) / seconds);
    }

    /** Convert a surface-relative physical state to the moving deep-space frame. */
    public static Kinematics surfaceToDeepSpace(
            String bodyId, Vector3d surfacePosition, Vector3d surfaceVelocity,
            SolarSystemSavedData system, long gameTime) {
        requireFrame(bodyId, system);
        if (!finite(surfacePosition) || !finite(surfaceVelocity)) {
            throw new IllegalArgumentException("Vessel kinematics must be finite");
        }
        OrbitalFrameSimulation.Kinematics converted = OrbitalFrameSimulation.surfaceToInertial(
                toVector(surfacePosition),
                toVector(surfaceAnchor(bodyId, system, gameTime)),
                toVector(deepSpaceCentre(bodyId, system, gameTime)),
                toVector(surfaceVelocity),
                toVector(orbitalVelocity(bodyId, gameTime)));
        return new Kinematics(toJoml(converted.position()), toJoml(converted.velocity()));
    }

    /** Convert a deep-space inertial state to the static local planetary surface frame. */
    public static Kinematics deepSpaceToSurface(
            String bodyId, Vector3d deepSpacePosition, Vector3d deepSpaceVelocity,
            SolarSystemSavedData system, long gameTime) {
        requireFrame(bodyId, system);
        if (!finite(deepSpacePosition) || !finite(deepSpaceVelocity)) {
            throw new IllegalArgumentException("Vessel kinematics must be finite");
        }
        OrbitalFrameSimulation.Kinematics converted = OrbitalFrameSimulation.inertialToSurface(
                toVector(deepSpacePosition),
                toVector(surfaceAnchor(bodyId, system, gameTime)),
                toVector(deepSpaceCentre(bodyId, system, gameTime)),
                toVector(deepSpaceVelocity),
                toVector(orbitalVelocity(bodyId, gameTime)));
        return new Kinematics(toJoml(converted.position()), toJoml(converted.velocity()));
    }

    private static void requireFrame(String bodyId, SolarSystemSavedData system) {
        if (!supportsSurfaceFrame(bodyId)) {
            throw new IllegalArgumentException("Unsupported planetary surface frame: " + bodyId);
        }
        if (system == null || !system.isInitialized()) {
            throw new IllegalStateException("Solar system physical anchor is not initialized");
        }
    }

    private static OrbitalMechanicsSimulation.Vector3 toVector(Vector3d vector) {
        return new OrbitalMechanicsSimulation.Vector3(vector.x, vector.y, vector.z);
    }

    private static Vector3d toJoml(OrbitalMechanicsSimulation.Vector3 vector) {
        return new Vector3d(vector.x(), vector.y(), vector.z());
    }

    private static boolean finite(Vector3d vector) {
        return vector != null && Double.isFinite(vector.x)
                && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }
}
