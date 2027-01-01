package dev.tigykalash.createorbital.space;

/** Deterministic game-scale electrical storage for modular spacecraft. */
public final class PowerStorageSimulation {
    public static final double CAPACITY = 1_000.0D;

    public record State(double charge, boolean outputEnabled) {
        public State {
            charge = clamp(charge, 0.0D, CAPACITY);
        }

        public static State initial() {
            return new State(CAPACITY, true);
        }

        public State withOutput(boolean enabled) {
            return new State(charge, enabled);
        }

        public State consume(double amount) {
            if (!outputEnabled || !Double.isFinite(amount) || amount <= 0.0D || charge < amount) return this;
            return new State(charge - amount, outputEnabled);
        }

        public State recharge(double amount) {
            if (!Double.isFinite(amount) || amount <= 0.0D) return this;
            return new State(charge + amount, outputEnabled);
        }

        public boolean canSupply(double amount) {
            return outputEnabled && Double.isFinite(amount) && amount >= 0.0D && charge >= amount;
        }

        public double percentage() { return charge / CAPACITY * 100.0D; }
        public boolean isDepleted() { return charge <= 0.0D; }
    }

    private PowerStorageSimulation() { }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }
}
