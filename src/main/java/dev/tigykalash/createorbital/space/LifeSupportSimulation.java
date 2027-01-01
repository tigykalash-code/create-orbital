package dev.tigykalash.createorbital.space;

/**
 * Small deterministic life-support state machine used by the standalone
 * spacecraft module. Numbers are fictional gameplay units, not engineering
 * specifications.
 */
public final class LifeSupportSimulation {
    public static final double MAX_OXYGEN = 100.0D;
    public static final double MAX_PRESSURE = 100.0D;
    private static final double CREW_OXYGEN_PER_TICK = 0.0005D;
    private static final double PRESSURE_RECOVERY_PER_TICK = 0.12D;
    private static final double VENT_LOSS_PER_TICK = 0.20D;
    private static final double DEPLETED_PRESSURE_LOSS_PER_CREW_TICK = 0.015D;

    public record State(double oxygen, double pressure, int crew, boolean powered, boolean ventOpen) {
        public State {
            oxygen = clamp(oxygen, 0.0D, MAX_OXYGEN);
            pressure = clamp(pressure, 0.0D, MAX_PRESSURE);
            crew = Math.max(0, crew);
        }

        public static State initial() {
            return new State(MAX_OXYGEN, MAX_PRESSURE, 0, true, false);
        }

        public State withPower(boolean value) {
            return new State(oxygen, pressure, crew, value, ventOpen);
        }

        public State withVent(boolean value) {
            return new State(oxygen, pressure, crew, powered, value);
        }

        public State withOxygenAdded(double amount) {
            return new State(Math.min(MAX_OXYGEN, oxygen + Math.max(0.0D, amount)),
                    pressure, crew, powered, ventOpen);
        }

        public State tick(int currentCrew) {
            int occupants = Math.max(0, currentCrew);
            double nextOxygen = oxygen;
            double nextPressure = pressure;

            if (ventOpen) {
                nextPressure -= VENT_LOSS_PER_TICK;
            } else if (powered && nextOxygen > 0.0D) {
                double before = nextPressure;
                nextPressure = Math.min(MAX_PRESSURE, nextPressure + PRESSURE_RECOVERY_PER_TICK);
                nextOxygen -= (nextPressure - before) * 0.02D;
                if (occupants > 0 && nextPressure > 0.0D) {
                    nextOxygen -= CREW_OXYGEN_PER_TICK * occupants;
                }
            } else if (occupants > 0) {
                nextPressure -= DEPLETED_PRESSURE_LOSS_PER_CREW_TICK * occupants;
            }

            return new State(nextOxygen, nextPressure, occupants, powered, ventOpen);
        }

        /** 0 = normal, 1 = warning, 2 = critical. */
        public int alertLevel() {
            if (oxygen <= 5.0D || pressure <= 20.0D) return 2;
            if (oxygen <= 20.0D || pressure <= 70.0D) return 1;
            return 0;
        }

        public String statusLabel() {
            if (alertLevel() == 2) return "CRITICAL";
            if (alertLevel() == 1) return oxygen <= 20.0D ? "LOW O2" : "LOW PRESS";
            return "NORMAL";
        }

        public boolean oxygenFlowActive() {
            return powered && !ventOpen && oxygen > 0.0D && crew > 0;
        }
    }

    private LifeSupportSimulation() {
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }
}
