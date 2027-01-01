package dev.tigykalash.createorbital.space;

/** Safe command state for an attached Propulsion: Simulated engine controller. */
public final class EngineControlSimulation {
    public record State(boolean armed, float throttle) {
        public State {
            if (!Float.isFinite(throttle)) throttle = 0.0F;
            throttle = Math.max(0.0F, Math.min(1.0F, throttle));
        }

        public static State safe() { return new State(false, 0.0F); }

        public State nextThrottle() {
            float next = throttle + 0.25F;
            return new State(armed, next > 1.0001F ? 0.0F : next);
        }

        public State toggleArm() { return new State(!armed, throttle); }

        public float output(boolean computerPowered, boolean panelLinked) {
            return armed && computerPowered && panelLinked ? throttle : 0.0F;
        }
    }

    private EngineControlSimulation() { }
}
