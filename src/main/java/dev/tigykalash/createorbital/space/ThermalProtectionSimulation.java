package dev.tigykalash.createorbital.space;

/** Game-scale thermal protection, exposed-hull wear and parachute aerodynamics. */
public final class ThermalProtectionSimulation {
    public static final double MIN_ENTRY_SPEED = 35.0D;
    public static final double MIN_DAMAGE_DENSITY = 0.025D;
    public static final double HULL_FAILURE_EXPOSURE = 3.5D;
    public static final double MAX_HULL_EXPOSURE_RATE = 8.0D;
    public static final double SHIELD_FAILURE_EXPOSURE = 8.0D;
    public static final double SHIELD_WEAR_RATE_SCALE = 0.12D;
    public static final double MAX_PARACHUTE_DECELERATION = 9.0D;
    public static final double MAX_PARACHUTE_DYNAMIC_PRESSURE = 14_000.0D;

    private ThermalProtectionSimulation() { }

    public static double hullExposureRate(double densityRatio, double speed) {
        return hullExposureRate(densityRatio, speed, 1.0D);
    }

    /** Incidence is the cosine-like alignment of an exposed face with airflow. */
    public static double hullExposureRate(double densityRatio, double speed, double incidence) {
        if (!Double.isFinite(densityRatio) || !Double.isFinite(speed) || !Double.isFinite(incidence)
                || densityRatio < MIN_DAMAGE_DENSITY || speed < MIN_ENTRY_SPEED || incidence <= 0.0D) {
            return 0.0D;
        }
        double excessSpeed = Math.max(0.0D, speed - 20.0D);
        double alignment = Math.max(0.0D, Math.min(1.0D, incidence));
        double rate = Math.max(0.0D, densityRatio) * excessSpeed * excessSpeed
                * alignment / 8_000.0D;
        return finiteClamp(rate, 0.0D, MAX_HULL_EXPOSURE_RATE, 0.0D);
    }

    public static double nextExposure(double previousSeconds, double densityRatio,
                                      double speed, double deltaSeconds) {
        return nextExposure(previousSeconds, densityRatio, speed, 1.0D, deltaSeconds);
    }

    public static double nextExposure(double previousSeconds, double densityRatio,
                                      double speed, double incidence, double deltaSeconds) {
        double previous = finiteClamp(previousSeconds, 0.0D, HULL_FAILURE_EXPOSURE, 0.0D);
        if (!Double.isFinite(deltaSeconds) || deltaSeconds <= 0.0D) return previous;
        return Math.min(HULL_FAILURE_EXPOSURE,
                previous + hullExposureRate(densityRatio, speed, incidence) * Math.min(deltaSeconds, 2.0D));
    }

    /** Heat-resistant tiles ablate more slowly than unprotected structure blocks. */
    public static double shieldWearRate(double densityRatio, double speed, double incidence) {
        return hullExposureRate(densityRatio, speed, incidence) * SHIELD_WEAR_RATE_SCALE;
    }

    public static double nextShieldWear(double previousSeconds, double densityRatio,
                                        double speed, double incidence, double deltaSeconds) {
        double previous = finiteClamp(previousSeconds, 0.0D, SHIELD_FAILURE_EXPOSURE, 0.0D);
        if (!Double.isFinite(deltaSeconds) || deltaSeconds <= 0.0D) return previous;
        return Math.min(SHIELD_FAILURE_EXPOSURE,
                previous + shieldWearRate(densityRatio, speed, incidence) * Math.min(deltaSeconds, 2.0D));
    }

    public static boolean shouldFailShield(double wearSeconds) {
        return Double.isFinite(wearSeconds) && wearSeconds >= SHIELD_FAILURE_EXPOSURE;
    }

    public static boolean shouldBreakHull(double exposureSeconds) {
        return Double.isFinite(exposureSeconds) && exposureSeconds >= HULL_FAILURE_EXPOSURE;
    }

    /** Per-canopy deceleration; multiple modules add their canopy areas together. */
    public static double parachuteDeceleration(double densityRatio, double speed, double canopyArea) {
        if (!Double.isFinite(densityRatio) || !Double.isFinite(speed)
                || !Double.isFinite(canopyArea) || densityRatio <= 0.0D
                || speed <= 0.0D || canopyArea <= 0.0D) return 0.0D;
        double deceleration = densityRatio * speed * speed * 0.00075D * Math.min(canopyArea, 4.0D);
        return finiteClamp(deceleration, 0.0D, MAX_PARACHUTE_DECELERATION, 0.0D);
    }

    /** A deployed canopy tears when atmospheric dynamic pressure exceeds its game-scale limit. */
    public static boolean shouldTearParachute(double densityRatio, double speed) {
        if (!Double.isFinite(densityRatio) || !Double.isFinite(speed)
                || densityRatio <= 0.005D || speed <= 0.0D) return false;
        double dynamicPressure = densityRatio * speed * speed;
        return !Double.isFinite(dynamicPressure)
                || dynamicPressure > MAX_PARACHUTE_DYNAMIC_PRESSURE || speed > 240.0D;
    }

    public static boolean shouldRenderEntryEffects(double densityRatio, double speed) {
        return Double.isFinite(densityRatio) && Double.isFinite(speed)
                && densityRatio >= 0.005D && speed >= 30.0D;
    }

    public static boolean shouldCreateSonicShockwave(double densityRatio, double speed) {
        return Double.isFinite(densityRatio) && Double.isFinite(speed)
                && densityRatio >= 0.08D && speed >= 90.0D;
    }

    private static double finiteClamp(double value, double min, double max, double fallback) {
        if (!Double.isFinite(value)) return fallback;
        return Math.max(min, Math.min(max, value));
    }
}