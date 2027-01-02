package dev.tigykalash.createorbital.space;

/** Bounded, deterministic drive controller for player-built Sable rovers. */
public final class RoverDriveSimulation {
    public static final double MAX_FORWARD_SPEED = 9.0D;
    public static final double MAX_REVERSE_SPEED = 4.0D;

    public record Impulse(double linear, double yaw) {
        public boolean isFinite() {
            return Double.isFinite(linear) && Double.isFinite(yaw);
        }
    }

    private RoverDriveSimulation() { }

    public static Impulse calculate(
            double throttle,
            double steering,
            double forwardSpeed,
            double yawRate,
            double mass,
            double timeStep
    ) {
        if (!Double.isFinite(throttle) || !Double.isFinite(steering)
                || !Double.isFinite(forwardSpeed) || !Double.isFinite(yawRate)
                || !Double.isFinite(mass) || !Double.isFinite(timeStep)
                || mass <= 0.0D || timeStep <= 0.0D || timeStep > 0.25D) {
            return new Impulse(0.0D, 0.0D);
        }

        double t = clamp(throttle, -1.0D, 1.0D);
        double s = clamp(steering, -1.0D, 1.0D);
        double speed = clamp(forwardSpeed, -100.0D, 100.0D);
        double yaw = clamp(yawRate, -10.0D, 10.0D);

        double acceleration = t * 4.8D;
        acceleration -= Math.abs(t) < 0.01D ? speed * 1.6D : speed * 0.45D;
        if (speed >= MAX_FORWARD_SPEED && acceleration > 0.0D) acceleration = 0.0D;
        if (speed <= -MAX_REVERSE_SPEED && acceleration < 0.0D) acceleration = 0.0D;
        acceleration = clamp(acceleration, -5.0D, 5.0D);

        double steeringAuthority = Math.min(1.0D, Math.abs(speed) / 1.25D);
        double targetYawRate = s * steeringAuthority * 0.75D;
        double angularAcceleration = clamp((targetYawRate - yaw) * 0.8D, -1.5D, 1.5D);

        return new Impulse(acceleration * mass * timeStep,
                angularAcceleration * mass * timeStep);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
