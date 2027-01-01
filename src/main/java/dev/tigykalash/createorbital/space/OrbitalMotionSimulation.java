package dev.tigykalash.createorbital.space;

/** Small game-simulation helpers for circular orbit hold and descent guidance. */
public final class OrbitalMotionSimulation {
    public record Vector(double x, double y, double z) {
        public boolean isFinite() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
        }
    }

    private OrbitalMotionSimulation() {
    }

    public static Vector targetOrbitVelocity(
            double offsetX, double offsetZ, double targetRadius,
            double currentY, double orbitY, double orbitalSpeed) {
        if (!Double.isFinite(offsetX) || !Double.isFinite(offsetZ)
                || !Double.isFinite(targetRadius) || !Double.isFinite(currentY)
                || !Double.isFinite(orbitY) || !Double.isFinite(orbitalSpeed)
                || targetRadius <= 0.0D || orbitalSpeed < 0.0D) {
            return new Vector(0.0D, 0.0D, 0.0D);
        }
        double radius = Math.hypot(offsetX, offsetZ);
        if (radius < 1.0E-6D) {
            return new Vector(0.0D, clamp((orbitY - currentY) * 0.18D, -3.0D, 3.0D), 0.0D);
        }
        double radialCorrection = clamp((targetRadius - radius) * 0.18D, -4.0D, 4.0D);
        double radialX = offsetX / radius;
        double radialZ = offsetZ / radius;
        double verticalCorrection = clamp((orbitY - currentY) * 0.18D, -3.0D, 3.0D);
        return new Vector(
                -radialZ * orbitalSpeed + radialX * radialCorrection,
                verticalCorrection,
                radialX * orbitalSpeed + radialZ * radialCorrection);
    }

    public static Vector descentPosition(Vector start, Vector destination, double progress) {
        if (start == null || destination == null || !start.isFinite() || !destination.isFinite()) {
            return new Vector(0.0D, 0.0D, 0.0D);
        }
        double t = clamp(progress, 0.0D, 1.0D);
        double eased = t * t * (3.0D - 2.0D * t);
        return new Vector(
                start.x() + (destination.x() - start.x()) * eased,
                start.y() + (destination.y() - start.y()) * eased,
                start.z() + (destination.z() - start.z()) * eased);
    }

    /** Cubic smoothstep transfer path with a bounded vertical arc. */
    public static Vector transferPosition(Vector start, Vector destination, double progress, double arcHeight) {
        if (start == null || destination == null || !start.isFinite() || !destination.isFinite()) {
            return new Vector(0.0D, 0.0D, 0.0D);
        }
        double t = clamp(progress, 0.0D, 1.0D);
        double eased = t * t * (3.0D - 2.0D * t);
        double arc = Math.sin(Math.PI * t) * clamp(arcHeight, 0.0D, 48.0D);
        return new Vector(
                start.x() + (destination.x() - start.x()) * eased,
                start.y() + (destination.y() - start.y()) * eased + arc,
                start.z() + (destination.z() - start.z()) * eased);
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return 0.0D;
        return Math.max(min, Math.min(max, value));
    }
}
