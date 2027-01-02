package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.space.CelestialSystem.Body;

/** Physical source fields for the block-built Solar System. */
public final class OrbitalPhysicsSimulation {
    private static final double TERRA_REFERENCE_RADIUS = 64.0D;

    private OrbitalPhysicsSimulation() {
    }

    public static double referenceRadius(String bodyId) {
        if ("terra".equals(bodyId)) return TERRA_REFERENCE_RADIUS;
        if ("sol".equals(bodyId)) return PlanetSurfaceGenerator.SUN_VISUAL_RADIUS;
        Body body = CelestialSystem.findBody(bodyId).orElse(null);
        return body == null ? 16.0D : PlanetSurfaceGenerator.visualRadius(body);
    }

    public static double gravitationalParameter(String bodyId) {
        if ("sol".equals(bodyId)) return OrbitalNavigationSimulation.solarGravitationalParameter();
        double radius = referenceRadius(bodyId);
        double surfaceGravity = CelestialEnvironmentSimulation.profile(bodyId).surfaceGravityG();
        return OrbitalMechanicsSimulation.gravitationalParameter(surfaceGravity, radius);
    }

    /** The Overworld uses its normal terrain around y=64; generated spherical bodies use y=96. */
    public static CelestialSystem.Position centre(
            String bodyId, SolarSystemSavedData system, long gameTime) {
        return centre(bodyId, system, gameTime, false);
    }

    /**
     * Surface dimensions use their saved voxel anchors. The deep-space dimension
     * uses current nested ephemeris positions, so gravity sources actually move.
     */
    public static CelestialSystem.Position centre(
            String bodyId, SolarSystemSavedData system, long gameTime, boolean inertialFrame) {
        double centreY = "terra".equals(bodyId) ? 0.0D : PlanetSurfaceGenerator.PLANET_CENTER_Y;
        if (inertialFrame) {
            CelestialSystem.Position dynamic = CelestialSystem.positionAt(bodyId, gameTime);
            return new CelestialSystem.Position(
                    system.originX() + dynamic.x(),
                    centreY + dynamic.y(),
                    system.originZ() + dynamic.z());
        }
        CelestialSystem.Position saved = system.worldPosition(bodyId, gameTime);
        return new CelestialSystem.Position(saved.x(), centreY, saved.z());
    }

    /** Heliocentric velocity of a body, including all parent-frame motion, in blocks/second. */
    public static OrbitalMechanicsSimulation.Vector3 orbitalVelocity(
            String bodyId, long gameTime, boolean inertialFrame) {
        if (!inertialFrame || CelestialSystem.findBody(bodyId).isEmpty()) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        long beforeTick = Math.max(0L, gameTime - 4L);
        long afterTick = gameTime + 4L;
        double elapsedSeconds = (afterTick - beforeTick) / 20.0D;
        if (elapsedSeconds <= 0.0D) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        CelestialSystem.Position before = CelestialSystem.positionAt(bodyId, beforeTick);
        CelestialSystem.Position after = CelestialSystem.positionAt(bodyId, afterTick);
        return new OrbitalMechanicsSimulation.Vector3(
                (after.x() - before.x()) / elapsedSeconds,
                (after.y() - before.y()) / elapsedSeconds,
                (after.z() - before.z()) / elapsedSeconds);
    }

    public static double sphereOfInfluenceRadius(
            String bodyId, SolarSystemSavedData system, long gameTime) {
        return sphereOfInfluenceRadius(bodyId, system, gameTime, false);
    }

    public static double sphereOfInfluenceRadius(
            String bodyId, SolarSystemSavedData system, long gameTime, boolean inertialFrame) {
        Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null || body.isStar() || body.parentId() == null
                || system == null || !system.isInitialized()) return 0.0D;
        Body parent = CelestialSystem.findBody(body.parentId()).orElse(null);
        if (parent == null) return 0.0D;
        CelestialSystem.Position bodyCentre = centre(body.id(), system, gameTime, inertialFrame);
        CelestialSystem.Position parentCentre = centre(parent.id(), system, gameTime, inertialFrame);
        double orbitalRadius = bodyCentre.distance(parentCentre);
        double minimum = referenceRadius(body.id()) * 12.0D;
        double maximum = Math.max(minimum, orbitalRadius * 0.45D);
        return OrbitalMechanicsSimulation.sphereOfInfluenceRadius(
                orbitalRadius, gravitationalParameter(body.id()),
                gravitationalParameter(parent.id()), minimum, maximum);
    }

    /** Sum the central gravity fields of every body in the saved system snapshot. */
    public static OrbitalMechanicsSimulation.Vector3 gravityAt(
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            SolarSystemSavedData system, long gameTime) {
        return gravityAt(craftPosition, system, gameTime, false);
    }

    public static OrbitalMechanicsSimulation.Vector3 gravityAt(
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            SolarSystemSavedData system, long gameTime, boolean inertialFrame) {
        if (craftPosition == null || !craftPosition.isFinite() || system == null || !system.isInitialized()) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        OrbitalMechanicsSimulation.Vector3 total = new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        for (Body body : CelestialSystem.BODIES) {
            CelestialSystem.Position centre = centre(body.id(), system, gameTime, inertialFrame);
            total = total.add(OrbitalMechanicsSimulation.gravityAcceleration(
                    craftPosition,
                    new OrbitalMechanicsSimulation.Vector3(centre.x(), centre.y(), centre.z()),
                    gravitationalParameter(body.id()),
                    referenceRadius(body.id())));
        }
        return total.isFinite() ? total : new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
    }

    public static double altitudeAboveSurface(
            String bodyId, OrbitalMechanicsSimulation.Vector3 craftPosition,
            SolarSystemSavedData system, long gameTime) {
        return altitudeAboveSurface(bodyId, craftPosition, system, gameTime, false);
    }

    public static double altitudeAboveSurface(
            String bodyId, OrbitalMechanicsSimulation.Vector3 craftPosition,
            SolarSystemSavedData system, long gameTime, boolean inertialFrame) {
        if (craftPosition == null || !craftPosition.isFinite() || system == null || !system.isInitialized()) {
            return 0.0D;
        }
        CelestialSystem.Position centre = centre(bodyId, system, gameTime, inertialFrame);
        double radius = craftPosition.subtract(new OrbitalMechanicsSimulation.Vector3(
                centre.x(), centre.y(), centre.z())).length();
        return Math.max(0.0D, radius - referenceRadius(bodyId));
    }

    public static OrbitalMechanicsSimulation.OrbitElements calculateOrbit(
            String bodyId,
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            OrbitalMechanicsSimulation.Vector3 craftVelocity,
            SolarSystemSavedData system, long gameTime) {
        return calculateOrbit(bodyId, craftPosition, craftVelocity, system, gameTime, false);
    }

    public static OrbitalMechanicsSimulation.OrbitElements calculateOrbit(
            String bodyId,
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            OrbitalMechanicsSimulation.Vector3 craftVelocity,
            SolarSystemSavedData system, long gameTime, boolean inertialFrame) {
        if (craftPosition == null || craftVelocity == null
                || !craftPosition.isFinite() || !craftVelocity.isFinite()
                || system == null || !system.isInitialized()) {
            return OrbitalMechanicsSimulation.calculateOrbit(null, null, 0.0D);
        }
        CelestialSystem.Position centre = centre(bodyId, system, gameTime, inertialFrame);
        OrbitalMechanicsSimulation.Vector3 relativePosition = craftPosition.subtract(
                new OrbitalMechanicsSimulation.Vector3(centre.x(), centre.y(), centre.z()));
        OrbitalMechanicsSimulation.Vector3 relativeVelocity =
                craftVelocity.subtract(orbitalVelocity(bodyId, gameTime, inertialFrame));
        return OrbitalMechanicsSimulation.calculateOrbit(
                relativePosition, relativeVelocity, gravitationalParameter(bodyId));
    }

    public static OrbitalMechanicsSimulation.Vector3 atmosphericDrag(
            String bodyId,
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            OrbitalMechanicsSimulation.Vector3 craftVelocity,
            SolarSystemSavedData system, long gameTime) {
        return atmosphericDrag(bodyId, craftPosition, craftVelocity, system, gameTime, false);
    }

    public static OrbitalMechanicsSimulation.Vector3 atmosphericDrag(
            String bodyId,
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            OrbitalMechanicsSimulation.Vector3 craftVelocity,
            SolarSystemSavedData system, long gameTime, boolean inertialFrame) {
        if (bodyId == null || "sol".equals(bodyId) || craftPosition == null || craftVelocity == null
                || system == null || !system.isInitialized()) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        CelestialEnvironmentSimulation.Profile profile = CelestialEnvironmentSimulation.profile(bodyId);
        if (profile.surfacePressureKpa() <= 0.0D) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        double altitude = altitudeAboveSurface(bodyId, craftPosition, system, gameTime, inertialFrame);
        OrbitalMechanicsSimulation.Vector3 relativeAirVelocity =
                craftVelocity.subtract(orbitalVelocity(bodyId, gameTime, inertialFrame));
        return OrbitalMechanicsSimulation.atmosphericDrag(
                relativeAirVelocity, altitude, profile.surfacePressureKpa(), profile.scaleHeight(),
                0.00008D, 40.0D);
    }
}
