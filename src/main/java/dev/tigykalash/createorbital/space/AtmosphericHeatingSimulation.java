package dev.tigykalash.createorbital.space;

/**
 * Game-scale aerodynamic heating model for a rigid spacecraft during atmospheric flight.
 *
 * It is a gameplay thermal envelope, not a real-world heat-shield design calculation.
 * Density is relative to Terra sea-level density, speed is in world units per second,
 * and elapsed time is supplied by Sable's physics step.
 */
public final class AtmosphericHeatingSimulation {
    public static final double WARNING_TEMPERATURE_C = 450.0D;
    public static final double CRITICAL_TEMPERATURE_C = 850.0D;
    public static final double MAX_TEMPERATURE_C = 1_500.0D;

    private static final double REFERENCE_TEMPERATURE_C = 20.0D;
    private static final double HEATING_COEFFICIENT = 0.00005D;
    private static final double RADIATIVE_COOLING_RATE = 0.003D;
    private static final double CONVECTIVE_COOLING_RATE = 0.012D;

    public record State(
            double hullTemperatureC,
            double peakTemperatureC,
            double netHeatingRateCPerSecond
    ) {
        public State {
            hullTemperatureC = finiteClamp(hullTemperatureC, -270.0D, MAX_TEMPERATURE_C,
                    REFERENCE_TEMPERATURE_C);
            peakTemperatureC = finiteClamp(peakTemperatureC, hullTemperatureC, MAX_TEMPERATURE_C,
                    hullTemperatureC);
            netHeatingRateCPerSecond = finiteClamp(netHeatingRateCPerSecond, -1_000.0D, 1_000.0D, 0.0D);
        }

        public static State initial() {
            return new State(REFERENCE_TEMPERATURE_C, REFERENCE_TEMPERATURE_C, 0.0D);
        }

        public double heatLoadPercent() {
            return clamp((hullTemperatureC - REFERENCE_TEMPERATURE_C)
                    / (CRITICAL_TEMPERATURE_C - REFERENCE_TEMPERATURE_C) * 100.0D, 0.0D, 100.0D);
        }

        public int alertLevel() {
            if (hullTemperatureC >= CRITICAL_TEMPERATURE_C) return 2;
            if (hullTemperatureC >= WARNING_TEMPERATURE_C) return 1;
            return 0;
        }

        public String statusLabel() {
            if (alertLevel() == 2) return "CRITICAL";
            if (alertLevel() == 1) return "WARNING";
            if (netHeatingRateCPerSecond >= 2.0D && hullTemperatureC >= 100.0D) return "HEATING";
            return "NOMINAL";
        }

        public boolean isFinite() {
            return Double.isFinite(hullTemperatureC) && Double.isFinite(peakTemperatureC)
                    && Double.isFinite(netHeatingRateCPerSecond);
        }
    }

    private AtmosphericHeatingSimulation() {
    }

    /**
     * Advances hull temperature using a simplified stagnation-heating term and
     * atmospheric/radiative cooling. A zero-density atmosphere cannot create
     * aerodynamic heating, but the hull can still radiatively cool toward space.
     */
    public static State tick(
            State previous,
            double densityRatio,
            double ambientTemperatureC,
            double speed,
            double deltaSeconds
    ) {
        return tick(previous, densityRatio, ambientTemperatureC, speed, deltaSeconds, 0.0D);
    }

    /** Shield coverage reduces the hull heat load without hiding block-level exposure. */
    public static State tick(
            State previous,
            double densityRatio,
            double ambientTemperatureC,
            double speed,
            double deltaSeconds,
            double shieldCoverage
    ) {
        State state = previous == null ? State.initial() : previous;
        if (!Double.isFinite(deltaSeconds) || deltaSeconds <= 0.0D) return state;

        double dt = clamp(deltaSeconds, 0.0D, 0.25D);
        if (dt <= 0.0D) return state;
        double density = finiteClamp(densityRatio, 0.0D, 1_000.0D, 0.0D);
        double ambient = finiteClamp(ambientTemperatureC, -270.0D, 1_000.0D, -270.0D);
        double safeSpeed = finiteClamp(speed, 0.0D, 1_000.0D, 0.0D);

        double densityRoot = Math.sqrt(density);
        double coverage = finiteClamp(shieldCoverage, 0.0D, 0.95D, 0.0D);
        double aerodynamicHeating = HEATING_COEFFICIENT
                * densityRoot * safeSpeed * safeSpeed * safeSpeed * (1.0D - coverage * 0.90D);
        double coolingCoefficient = RADIATIVE_COOLING_RATE
                + CONVECTIVE_COOLING_RATE * densityRoot;
        double cooling = (state.hullTemperatureC() - ambient) * coolingCoefficient;
        double netRate = aerodynamicHeating - cooling;
        double nextTemperature = finiteClamp(
                state.hullTemperatureC() + netRate * dt,
                -270.0D, MAX_TEMPERATURE_C, state.hullTemperatureC());

        double actualRate = (nextTemperature - state.hullTemperatureC()) / dt;
        return new State(nextTemperature,
                Math.max(state.peakTemperatureC(), nextTemperature), actualRate);
    }

    private static double finiteClamp(double value, double min, double max, double fallback) {
        if (!Double.isFinite(value)) return fallback;
        return clamp(value, min, max);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
