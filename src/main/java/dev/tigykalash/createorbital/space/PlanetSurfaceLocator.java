package dev.tigykalash.createorbital.space;

import java.util.Optional;

/** Pure geometry helper for locating a player on a generated block-built body. */
public final class PlanetSurfaceLocator {
    public static final double MIN_SURFACE_ALTITUDE = -1.5D;

    public record Anchor(String bodyId, double centerX, double centerZ) {
    }

    public record SurfaceLocation(
            String bodyId,
            double altitude,
            double radialDistance,
            double centerX,
            double centerZ
    ) {
    }

    private PlanetSurfaceLocator() {
    }

    public static Optional<SurfaceLocation> locate(
            Iterable<Anchor> anchors,
            double playerX,
            double playerY,
            double playerZ,
            double centerY,
            double maximumAltitude
    ) {
        if (!Double.isFinite(playerX) || !Double.isFinite(playerY) || !Double.isFinite(playerZ)
                || !Double.isFinite(centerY) || !Double.isFinite(maximumAltitude)
                || maximumAltitude < 0.0D) {
            return Optional.empty();
        }

        SurfaceLocation best = null;
        double bestSurfaceError = Double.MAX_VALUE;

        for (Anchor anchor : anchors) {
            if (anchor == null || anchor.bodyId() == null
                    || !Double.isFinite(anchor.centerX()) || !Double.isFinite(anchor.centerZ())) {
                continue;
            }

            CelestialSystem.Body body = CelestialSystem.findBody(anchor.bodyId()).orElse(null);
            if (body == null || !body.isLandable() || body.isStar() || body.id().equals("terra")) continue;

            double radius = PlanetVisualScale.radiusFor(body.id(), body.physicalRadius());
            double dx = playerX - anchor.centerX();
            double dy = playerY - centerY;
            double dz = playerZ - anchor.centerZ();
            double radialDistance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (!Double.isFinite(radialDistance)) continue;

            double altitude = radialDistance - radius;
            if (altitude < MIN_SURFACE_ALTITUDE || altitude > maximumAltitude) continue;

            double surfaceError = Math.abs(altitude);
            if (surfaceError < bestSurfaceError) {
                bestSurfaceError = surfaceError;
                best = new SurfaceLocation(
                        body.id(), Math.max(0.0D, altitude), radialDistance,
                        anchor.centerX(), anchor.centerZ());
            }
        }
        return Optional.ofNullable(best);
    }
}
