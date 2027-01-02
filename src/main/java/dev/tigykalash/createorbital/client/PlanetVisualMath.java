package dev.tigykalash.createorbital.client;

/** Pure geometry helpers for altitude-dependent apparent planetary size. */
public final class PlanetVisualMath {
    private PlanetVisualMath() {
    }

    /** Returns the apparent angular radius in radians, in [0, PI/2]. */
    public static double apparentAngularRadius(double physicalRadiusMeters, double altitudeMeters) {
        if (!Double.isFinite(physicalRadiusMeters) || physicalRadiusMeters <= 0.0D
                || !Double.isFinite(altitudeMeters) || altitudeMeters < 0.0D) {
            return 0.0D;
        }
        double ratio = physicalRadiusMeters / (physicalRadiusMeters + altitudeMeters);
        return Math.asin(Math.max(0.0D, Math.min(1.0D, ratio)));
    }

    /** Smoothly reveals the body after the cloud deck. */
    public static double cloudRevealAlpha(double altitudeAboveCloudsMeters, double revealDistanceMeters) {
        if (!Double.isFinite(altitudeAboveCloudsMeters) || altitudeAboveCloudsMeters <= 0.0D) {
            return 0.0D;
        }
        if (!Double.isFinite(revealDistanceMeters) || revealDistanceMeters <= 0.0D) {
            return 1.0D;
        }
        double t = Math.max(0.0D, Math.min(1.0D, altitudeAboveCloudsMeters / revealDistanceMeters));
        return t * t * (3.0D - 2.0D * t);
    }

    /** Converts angular size to a radius at a chosen camera-space render distance. */
    public static double renderedRadius(double renderDistance, double physicalRadiusMeters,
                                        double altitudeMeters) {
        if (!Double.isFinite(renderDistance) || renderDistance <= 0.0D) {
            return 0.0D;
        }
        return renderDistance * Math.sin(apparentAngularRadius(physicalRadiusMeters, altitudeMeters));
    }
}
