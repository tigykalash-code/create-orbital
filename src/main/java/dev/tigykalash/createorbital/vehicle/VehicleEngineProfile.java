package dev.tigykalash.createorbital.vehicle;

import java.util.Objects;

/**
 * Design-time performance data for native Orbital propulsion components.
 * Values are fictional gameplay units, not real engine specifications.
 */
public record VehicleEngineProfile(
        ComponentId componentId,
        Role role,
        Propellant propellant,
        int thrustUnits,
        int consumptionUnitsPerTick,
        double vacuumEfficiency,
        boolean gimballed
) {
    public VehicleEngineProfile {
        Objects.requireNonNull(componentId, "componentId");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(propellant, "propellant");
        if (thrustUnits <= 0) throw new IllegalArgumentException("Thrust must be positive.");
        if (consumptionUnitsPerTick < 0) throw new IllegalArgumentException("Consumption cannot be negative.");
        if (!Double.isFinite(vacuumEfficiency) || vacuumEfficiency <= 0.0d) {
            throw new IllegalArgumentException("Vacuum efficiency must be finite and positive.");
        }
        if (role == Role.ATTITUDE_CONTROL && gimballed) {
            throw new IllegalArgumentException("Attitude-control thrusters are not gimballed main engines.");
        }
    }

    public enum Role { MAIN_ENGINE, ATTITUDE_CONTROL }
    public enum Propellant { LIQUID, SOLID, ELECTRIC, MONOPROPELLANT }
}
