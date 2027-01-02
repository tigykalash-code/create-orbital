package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.space.CelestialSystem.Body;
import dev.tigykalash.createorbital.space.OrbitalMechanicsSimulation.Vector3;

/** Physical source fields for the block-built Solar System. */
public final class OrbitalPhysicsSimulation {
    private static final double TERRA_REFERENCE_RADIUS = 6_371_000.0D;
    private static final double TERRA_VISUAL_RADIUS = 64.0D;

    private OrbitalPhysicsSimulation() {
    }

    /** Physical mean radius in metres; voxel models remain deliberately small. */
    public static double referenceRadius(String bodyId) {
        return switch (bodyId == null ? "" : bodyId) {
            case "sol" -> 18.0D;
            case "mercury" -> 2_439_700.0D;
            case "venus" -> 6_051_800.0D;
            case "terra" -> TERRA_REFERENCE_RADIUS;
            case "luna" -> 1_737_400.0D;
            case "mars" -> 3_389_500.0D;
            case "phobos" -> 11_267.0D;
            case "deimos" -> 6_200.0D;
            case "ceres" -> 469_700.0D;
            case "vesta" -> 262_700.0D;
            case "jupiter" -> 69_911_000.0D;
            case "io" -> 1_821_600.0D;
            case "europa" -> 1_560_800.0D;
            case "ganymede" -> 2_634_100.0D;
            case "callisto" -> 2_410_300.0D;
            case "saturn" -> 58_232_000.0D;
            case "mimas" -> 198_200.0D;
            case "enceladus" -> 252_100.0D;
            case "rhea" -> 763_800.0D;
            case "titan" -> 2_574_700.0D;
            case "iapetus" -> 734_500.0D;
            case "uranus" -> 25_362_000.0D;
            case "miranda" -> 235_800.0D;
            case "ariel" -> 578_900.0D;
            case "umbriel" -> 584_700.0D;
            case "titania" -> 788_900.0D;
            case "oberon" -> 761_400.0D;
            case "neptune" -> 24_622_000.0D;
            case "triton" -> 1_353_400.0D;
            case "pluto" -> 1_188_300.0D;
            case "charon" -> 606_000.0D;
            case "eris" -> 1_163_000.0D;
            case "haumea" -> 816_000.0D;
            case "makemake" -> 715_000.0D;
            default -> 16.0D;
        };
    }

    /** Radius of the miniature block-built terrain in world coordinates. */
    public static double visualSurfaceRadius(String bodyId) {
        if ("terra".equals(bodyId)) return TERRA_VISUAL_RADIUS;
        if ("sol".equals(bodyId)) return 18.0D;
        Body body = CelestialSystem.findBody(bodyId).orElse(null);
        return body == null ? 16.0D : PlanetVisualScale.radiusFor(body.id(), body.physicalRadius());
    }

    /** Body-specific low-orbit altitude above the visible surface, in metres. */
    public static double minimumOrbitAltitude(String bodyId) {
        return switch (bodyId == null ? "" : bodyId) {
            case "terra" -> 160_000.0D;
            case "luna" -> 30_000.0D;
            case "mercury" -> 35_000.0D;
            case "venus" -> 250_000.0D;
            case "mars" -> 120_000.0D;
            case "phobos", "deimos" -> 5_000.0D;
            case "ceres" -> 12_000.0D;
            case "vesta" -> 8_000.0D;
            case "jupiter", "saturn" -> 1_000_000.0D;
            case "io", "europa", "ganymede", "callisto" -> 50_000.0D;
            case "titan" -> 250_000.0D;
            case "mimas", "enceladus", "rhea", "iapetus" -> 12_000.0D;
            case "uranus", "neptune" -> 800_000.0D;
            case "triton" -> 35_000.0D;
            case "pluto", "charon", "eris", "haumea", "makemake" -> 30_000.0D;
            default -> 20_000.0D;
        };
    }

    /**
     * Expand the local voxel-surface offset into a physical radial distance.
     * The terrain remains Minecraft-sized; orbital mechanics use real metre radii.
     */
    public static Vector3 physicalOrbitalPosition(String bodyId, Vector3 localOffset) {
        if (localOffset == null || !localOffset.isFinite()) return new Vector3(0.0D, 0.0D, 0.0D);
        if ("sol".equals(bodyId)) return localOffset;
        double localDistance = localOffset.length();
        if (!Double.isFinite(localDistance) || localDistance < 1.0E-9D) {
            return new Vector3(0.0D, 0.0D, 0.0D);
        }
        double altitude = Math.max(0.0D, localDistance - visualSurfaceRadius(bodyId));
        double physicalDistance = referenceRadius(bodyId) + altitude;
        return localOffset.multiply(physicalDistance / localDistance);
    }

    public static double gravitationalParameter(String bodyId) {
        if ("sol".equals(bodyId)) return OrbitalNavigationSimulation.solarGravitationalParameter();
        double radius = referenceRadius(bodyId);
        double surfaceGravity = CelestialEnvironmentSimulation.profile(bodyId).surfaceGravityG();
        return OrbitalMechanicsSimulation.gravitationalParameter(surfaceGravity, radius);
    }

    /** Game-scaled mass parameter used only with the compressed interplanetary ephemeris. */
    private static double patchedConicGravitationalParameter(String bodyId) {
        if ("sol".equals(bodyId)) return OrbitalNavigationSimulation.solarGravitationalParameter();
        double radius = visualSurfaceRadius(bodyId);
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
        double minimum = visualSurfaceRadius(body.id()) * 12.0D;
        double maximum = Math.max(minimum, orbitalRadius * 0.45D);
        return OrbitalMechanicsSimulation.sphereOfInfluenceRadius(
                orbitalRadius, patchedConicGravitationalParameter(body.id()),
                patchedConicGravitationalParameter(parent.id()), minimum, maximum);
    }

    /** Compatibility overload: select only the nearest body's gravity source. */
    public static OrbitalMechanicsSimulation.Vector3 gravityAt(
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            SolarSystemSavedData system, long gameTime) {
        return gravityAt(craftPosition, system, gameTime, false);
    }

    public static OrbitalMechanicsSimulation.Vector3 gravityAt(
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            SolarSystemSavedData system, long gameTime, boolean inertialFrame) {
        if (craftPosition == null || !craftPosition.isFinite()
                || system == null || !system.isInitialized()) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        Body nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (Body body : CelestialSystem.BODIES) {
            CelestialSystem.Position p = centre(body.id(), system, gameTime, inertialFrame);
            double distance = craftPosition.subtract(
                    new OrbitalMechanicsSimulation.Vector3(p.x(), p.y(), p.z())).length();
            if (Double.isFinite(distance) && distance < nearestDistance) {
                nearestDistance = distance;
                nearest = body;
            }
        }
        return nearest == null
                ? new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D)
                : gravityAt(nearest.id(), craftPosition, system, gameTime, inertialFrame);
    }

    /** Patched-conic gravity: one dominant body per flight phase, in metres and m/s². */
    public static OrbitalMechanicsSimulation.Vector3 gravityAt(
            String primaryBodyId,
            OrbitalMechanicsSimulation.Vector3 craftPosition,
            SolarSystemSavedData system, long gameTime, boolean inertialFrame) {
        if (primaryBodyId == null || craftPosition == null || !craftPosition.isFinite()
                || system == null || !system.isInitialized()) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        CelestialSystem.Position bodyCentre = centre(primaryBodyId, system, gameTime, inertialFrame);
        OrbitalMechanicsSimulation.Vector3 localOffset = craftPosition.subtract(
                new OrbitalMechanicsSimulation.Vector3(
                        bodyCentre.x(), bodyCentre.y(), bodyCentre.z()));
        OrbitalMechanicsSimulation.Vector3 physicalOffset =
                physicalOrbitalPosition(primaryBodyId, localOffset);
        return OrbitalMechanicsSimulation.gravityAcceleration(
                physicalOffset, new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D),
                gravitationalParameter(primaryBodyId), referenceRadius(primaryBodyId));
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
        return Math.max(0.0D, radius - visualSurfaceRadius(bodyId));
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
        OrbitalMechanicsSimulation.Vector3 localOffset = craftPosition.subtract(
                new OrbitalMechanicsSimulation.Vector3(centre.x(), centre.y(), centre.z()));
        OrbitalMechanicsSimulation.Vector3 relativePosition =
                physicalOrbitalPosition(bodyId, localOffset);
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
