package dev.tigykalash.createorbital.space;

/**
 * Deterministic orbital mechanics helpers.
 *
 * Distances use the mod's compressed world units; velocities are world units
 * per second and gravitational parameters are expressed in world-unit^3/s^2.
 * This keeps the equations physically coherent within the game's scale.
 */
public final class OrbitalMechanicsSimulation {
    public static final double STANDARD_GRAVITY = 9.80665D;
    public static final double TICKS_PER_SECOND = 20.0D;
    private static final double EPSILON = 1.0E-9D;

    public record Vector3(double x, double y, double z) {
        public Vector3 add(Vector3 other) {
            return new Vector3(x + other.x, y + other.y, z + other.z);
        }

        public Vector3 subtract(Vector3 other) {
            return new Vector3(x - other.x, y - other.y, z - other.z);
        }

        public Vector3 multiply(double scalar) {
            return new Vector3(x * scalar, y * scalar, z * scalar);
        }

        public double dot(Vector3 other) {
            return x * other.x + y * other.y + z * other.z;
        }

        public Vector3 cross(Vector3 other) {
            return new Vector3(
                    y * other.z - z * other.y,
                    z * other.x - x * other.z,
                    x * other.y - y * other.x);
        }

        public double lengthSquared() {
            return dot(this);
        }

        public double length() {
            return Math.sqrt(lengthSquared());
        }

        public Vector3 normalized() {
            double length = length();
            return !Double.isFinite(length) || length < EPSILON
                    ? new Vector3(0.0D, 0.0D, 0.0D) : multiply(1.0D / length);
        }

        public boolean isFinite() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
        }
    }

    public record OrbitElements(
            boolean bound,
            double semiMajorAxis,
            double eccentricity,
            double periapsis,
            double apoapsis,
            double periodSeconds,
            double specificEnergy,
            double radialVelocity,
            double inclinationDegrees,
            double ascendingNodeLongitudeDegrees,
            double argumentOfPeriapsisDegrees,
            double trueAnomalyDegrees
    ) {
        public boolean isFinite() {
            return Double.isFinite(semiMajorAxis) && Double.isFinite(eccentricity)
                    && Double.isFinite(periapsis) && Double.isFinite(apoapsis)
                    && Double.isFinite(periodSeconds) && Double.isFinite(specificEnergy)
                    && Double.isFinite(radialVelocity) && Double.isFinite(inclinationDegrees)
                    && Double.isFinite(ascendingNodeLongitudeDegrees)
                    && Double.isFinite(argumentOfPeriapsisDegrees)
                    && Double.isFinite(trueAnomalyDegrees);
        }
    }

    public record HohmannManeuver(
            double transferTimeSeconds,
            double departureDeltaV,
            double arrivalDeltaV,
            double totalDeltaV,
            double departureCircularSpeed,
            double arrivalCircularSpeed
    ) {
        public boolean isFinite() {
            return Double.isFinite(transferTimeSeconds) && Double.isFinite(departureDeltaV)
                    && Double.isFinite(arrivalDeltaV) && Double.isFinite(totalDeltaV)
                    && Double.isFinite(departureCircularSpeed) && Double.isFinite(arrivalCircularSpeed);
        }
    }

    public record ClosestApproach(boolean valid, double timeSeconds, double distance) {
        public boolean isFinite() {
            return valid && Double.isFinite(timeSeconds) && Double.isFinite(distance)
                    && timeSeconds >= 0.0D && distance >= 0.0D;
        }
    }

    /** Predicts closest approach under constant relative velocity, capped to a useful horizon. */
    public static ClosestApproach closestApproach(
            Vector3 relativePosition, Vector3 relativeVelocity, double maximumTimeSeconds) {
        if (relativePosition == null || relativeVelocity == null
                || !relativePosition.isFinite() || !relativeVelocity.isFinite()
                || !Double.isFinite(maximumTimeSeconds) || maximumTimeSeconds < 0.0D) {
            return new ClosestApproach(false, 0.0D, Double.POSITIVE_INFINITY);
        }
        double initialDistance = relativePosition.length();
        double speedSquared = relativeVelocity.lengthSquared();
        if (!Double.isFinite(initialDistance) || !Double.isFinite(speedSquared)) {
            return new ClosestApproach(false, 0.0D, Double.POSITIVE_INFINITY);
        }
        if (speedSquared < EPSILON || maximumTimeSeconds == 0.0D) {
            return new ClosestApproach(true, 0.0D, initialDistance);
        }
        double unconstrainedTime = -relativePosition.dot(relativeVelocity) / speedSquared;
        double time = clamp(unconstrainedTime, 0.0D, maximumTimeSeconds);
        double distance = relativePosition.add(relativeVelocity.multiply(time)).length();
        if (!Double.isFinite(time) || !Double.isFinite(distance)) {
            return new ClosestApproach(false, 0.0D, Double.POSITIVE_INFINITY);
        }
        return new ClosestApproach(true, time, distance);
    }

    public enum RendezvousStatus {
        OUT_OF_RANGE,
        CLOSING,
        RECEDING,
        TANGENTIAL,
        CAPTURE_READY,
        DOCKED
    }

    private OrbitalMechanicsSimulation() {
    }

    public static double gravitationalParameter(double surfaceGravityG, double gravityRadius) {
        if (!Double.isFinite(surfaceGravityG) || !Double.isFinite(gravityRadius)
                || surfaceGravityG <= 0.0D || gravityRadius <= 0.0D) return 0.0D;
        double gravity = surfaceGravityG * STANDARD_GRAVITY;
        return gravity * gravityRadius * gravityRadius;
    }

    /** Newtonian point-mass gravity outside the reference radius and a linear
     * interior field to avoid a singularity inside a block-built planet. */
    public static Vector3 gravityAcceleration(Vector3 position, Vector3 centre,
                                               double mu, double referenceRadius) {
        if (position == null || centre == null || !position.isFinite() || !centre.isFinite()
                || !Double.isFinite(mu) || !Double.isFinite(referenceRadius)
                || mu <= 0.0D || referenceRadius <= 0.0D) {
            return new Vector3(0.0D, 0.0D, 0.0D);
        }
        Vector3 offset = position.subtract(centre);
        double distance = offset.length();
        if (!Double.isFinite(distance) || distance < EPSILON) {
            return new Vector3(0.0D, 0.0D, 0.0D);
        }
        double acceleration;
        if (distance < referenceRadius) {
            acceleration = mu * distance / (referenceRadius * referenceRadius * referenceRadius);
        } else {
            acceleration = mu / (distance * distance);
        }
        return offset.normalized().multiply(-acceleration);
    }

    /** Quadratic atmospheric drag. Density is inferred from the configured
     * surface pressure and exponential scale height. */
    public static Vector3 atmosphericDrag(Vector3 velocity, double altitude,
                                           double surfacePressureKpa, double scaleHeight,
                                           double dragCoefficient, double maximumAcceleration) {
        if (velocity == null || !velocity.isFinite() || !Double.isFinite(altitude)
                || !Double.isFinite(surfacePressureKpa) || !Double.isFinite(scaleHeight)
                || !Double.isFinite(dragCoefficient) || velocity.lengthSquared() < EPSILON
                || surfacePressureKpa <= 0.0D || scaleHeight <= 0.0D || dragCoefficient <= 0.0D) {
            return new Vector3(0.0D, 0.0D, 0.0D);
        }
        double densityRatio = surfacePressureKpa / 101.3D
                * Math.exp(-Math.max(0.0D, altitude) / scaleHeight);
        densityRatio = clamp(densityRatio, 0.0D, 100.0D);
        double speed = velocity.length();
        double drag = Math.min(Math.max(0.0D, maximumAcceleration),
                dragCoefficient * densityRatio * speed * speed);
        return velocity.normalized().multiply(-drag);
    }

    public static OrbitElements calculateOrbit(Vector3 position, Vector3 velocity, double mu) {
        if (position == null || velocity == null || !position.isFinite() || !velocity.isFinite()
                || !Double.isFinite(mu) || mu <= 0.0D) return invalidOrbit();
        double radius = position.length();
        double speedSquared = velocity.lengthSquared();
        if (radius < EPSILON || !Double.isFinite(speedSquared)) return invalidOrbit();

        Vector3 angularMomentum = position.cross(velocity);
        double energy = 0.5D * speedSquared - mu / radius;
        if (!Double.isFinite(energy) || Math.abs(energy) < EPSILON) return invalidOrbit();
        double semiMajorAxis = -mu / (2.0D * energy);
        Vector3 eccentricityVector = velocity.cross(angularMomentum)
                .multiply(1.0D / mu).subtract(position.multiply(1.0D / radius));
        double eccentricity = eccentricityVector.length();
        if (!Double.isFinite(semiMajorAxis) || !Double.isFinite(eccentricity)) return invalidOrbit();

        boolean bound = energy < 0.0D && semiMajorAxis > 0.0D && eccentricity < 1.0D;
        double periapsis = bound ? semiMajorAxis * (1.0D - eccentricity) : Double.NaN;
        double apoapsis = bound ? semiMajorAxis * (1.0D + eccentricity) : Double.POSITIVE_INFINITY;
        double period = bound ? 2.0D * Math.PI * Math.sqrt(
                semiMajorAxis * semiMajorAxis * semiMajorAxis / mu) : Double.POSITIVE_INFINITY;
        double radialVelocity = position.dot(velocity) / radius;
        double angularMomentumMagnitude = angularMomentum.length();
        Vector3 referenceNormal = new Vector3(0.0D, -1.0D, 0.0D);
        Vector3 angularMomentumDirection = angularMomentumMagnitude < EPSILON
                ? new Vector3(0.0D, -1.0D, 0.0D)
                : angularMomentum.multiply(1.0D / angularMomentumMagnitude);
        double inclinationDegrees = angularMomentumMagnitude < EPSILON
                ? 0.0D
                : Math.toDegrees(Math.acos(clamp(
                        angularMomentumDirection.dot(referenceNormal), -1.0D, 1.0D)));

        // The reference plane is XZ with its normal along -Y, matching the
        // solar-system inclination convention used by the celestial catalogue.
        Vector3 nodeVector = angularMomentum.cross(referenceNormal);
        boolean nodeDefined = nodeVector.lengthSquared() > EPSILON;
        Vector3 nodeDirection = nodeDefined ? nodeVector.normalized() : new Vector3(1.0D, 0.0D, 0.0D);
        double ascendingNodeLongitude = nodeDefined
                ? normaliseDegrees(Math.toDegrees(Math.atan2(nodeDirection.z(), nodeDirection.x())))
                : 0.0D;
        Vector3 radialDirection = position.multiply(1.0D / radius);
        Vector3 eccentricityDirection = eccentricity > EPSILON
                ? eccentricityVector.normalized() : nodeDirection;
        double argumentOfPeriapsis = eccentricity > EPSILON
                ? orientedAngleDegrees(nodeDirection, eccentricityDirection, angularMomentumDirection)
                : 0.0D;
        double trueAnomaly = orientedAngleDegrees(eccentricityDirection, radialDirection,
                angularMomentumDirection);
        return new OrbitElements(bound, semiMajorAxis, eccentricity,
                periapsis, apoapsis, period, energy, radialVelocity, inclinationDegrees,
                ascendingNodeLongitude, argumentOfPeriapsis, trueAnomaly);
    }

    public static boolean isSafeOrbit(OrbitElements orbit, double minimumPeriapsis,
                                      double maximumApoapsis, double maximumEccentricity) {
        return orbit != null && orbit.bound() && orbit.isFinite()
                && Double.isFinite(minimumPeriapsis) && Double.isFinite(maximumApoapsis)
                && orbit.periapsis() > minimumPeriapsis
                && orbit.apoapsis() < maximumApoapsis
                && orbit.eccentricity() <= clamp(maximumEccentricity, 0.0D, 0.99D);
    }

    /** Integrates only the measured thrust component aligned with the planned impulse. */
    public static double projectedDeltaV(double thrustNewtons, double massKg,
                                         double timeStepSeconds, double alignment) {
        if (!Double.isFinite(thrustNewtons) || !Double.isFinite(massKg)
                || !Double.isFinite(timeStepSeconds) || !Double.isFinite(alignment)
                || thrustNewtons <= 0.0D || massKg <= 0.0D || timeStepSeconds <= 0.0D
                || alignment < 0.75D) {
            return 0.0D;
        }
        double safeAlignment = Math.max(0.0D, Math.min(1.0D, alignment));
        double deltaV = thrustNewtons / massKg * timeStepSeconds * safeAlignment;
        return Double.isFinite(deltaV) && deltaV > 0.0D ? deltaV : 0.0D;
    }

    public record CircularizationBurn(Vector3 direction, double deltaV) {
        public boolean isValid() {
            return direction != null && direction.isFinite()
                    && Double.isFinite(deltaV) && deltaV >= 0.0D;
        }
    }

    public static CircularizationBurn circularizationBurn(
            Vector3 relativePosition, Vector3 relativeVelocity, double mu) {
        if (relativePosition == null || relativeVelocity == null
                || !relativePosition.isFinite() || !relativeVelocity.isFinite()
                || !Double.isFinite(mu) || mu <= 0.0D) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        double radius = relativePosition.length();
        if (!Double.isFinite(radius) || radius < EPSILON) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        Vector3 radial = relativePosition.multiply(1.0D / radius);
        Vector3 angularMomentum = relativePosition.cross(relativeVelocity);
        Vector3 tangent;
        if (angularMomentum.lengthSquared() > EPSILON) {
            tangent = angularMomentum.normalized().cross(radial).normalized();
        } else {
            Vector3 reference = Math.abs(radial.y()) < 0.9D
                    ? new Vector3(0.0D, 1.0D, 0.0D)
                    : new Vector3(1.0D, 0.0D, 0.0D);
            tangent = reference.cross(radial).normalized();
            if (tangent.dot(relativeVelocity) < 0.0D) tangent = tangent.multiply(-1.0D);
        }
        double circularSpeed = circularOrbitSpeed(mu, radius);
        if (!Double.isFinite(circularSpeed) || circularSpeed <= 0.0D || tangent.lengthSquared() < EPSILON) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        Vector3 desiredVelocity = tangent.multiply(circularSpeed);
        Vector3 deltaVelocity = desiredVelocity.subtract(relativeVelocity);
        double deltaV = deltaVelocity.length();
        if (!Double.isFinite(deltaV)) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        return new CircularizationBurn(
                deltaV > EPSILON ? deltaVelocity.multiply(1.0D / deltaV)
                        : new Vector3(0.0D, 0.0D, 0.0D),
                deltaV);
    }

    /** Calculates the impulsive velocity correction that lowers periapsis to targetRadius. */
    public static CircularizationBurn deorbitBurn(
            Vector3 relativePosition, Vector3 relativeVelocity, double mu, double targetRadius) {
        if (relativePosition == null || relativeVelocity == null
                || !relativePosition.isFinite() || !relativeVelocity.isFinite()
                || !Double.isFinite(mu) || !Double.isFinite(targetRadius)
                || mu <= 0.0D || targetRadius <= 0.0D) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        double radius = relativePosition.length();
        if (!Double.isFinite(radius) || radius <= targetRadius + EPSILON) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        Vector3 angularMomentum = relativePosition.cross(relativeVelocity);
        if (angularMomentum.lengthSquared() < EPSILON) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        Vector3 radial = relativePosition.multiply(1.0D / radius);
        Vector3 tangent = angularMomentum.normalized().cross(radial).normalized();
        double semiMajorAxis = (radius + targetRadius) * 0.5D;
        double targetSpeedSquared = mu * (2.0D / radius - 1.0D / semiMajorAxis);
        if (!Double.isFinite(targetSpeedSquared) || targetSpeedSquared <= 0.0D) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        Vector3 targetVelocity = tangent.multiply(Math.sqrt(targetSpeedSquared));
        Vector3 deltaVelocity = targetVelocity.subtract(relativeVelocity);
        double deltaV = deltaVelocity.length();
        if (!Double.isFinite(deltaV)) {
            return new CircularizationBurn(new Vector3(0.0D, 0.0D, 0.0D), 0.0D);
        }
        return new CircularizationBurn(
                deltaV > EPSILON ? deltaVelocity.multiply(1.0D / deltaV)
                        : new Vector3(0.0D, 0.0D, 0.0D),
                deltaV);
    }

    public static boolean isSoftTouchdown(double altitude, double speed,
                                          double radialSpeed, double maximumSpeed) {
        return Double.isFinite(altitude) && Double.isFinite(speed)
                && Double.isFinite(radialSpeed) && Double.isFinite(maximumSpeed)
                && altitude <= 2.0D && altitude >= -4.0D
                && speed >= 0.0D && speed <= maximumSpeed
                && radialSpeed <= 0.75D;
    }

    /** Patched-conic sphere-of-influence estimate with game-scale safety bounds. */
    public static double sphereOfInfluenceRadius(
            double orbitalRadius, double bodyMu, double parentMu,
            double minimumRadius, double maximumRadius) {
        if (!Double.isFinite(orbitalRadius) || !Double.isFinite(bodyMu)
                || !Double.isFinite(parentMu) || !Double.isFinite(minimumRadius)
                || !Double.isFinite(maximumRadius) || orbitalRadius <= 0.0D
                || bodyMu <= 0.0D || parentMu <= 0.0D
                || minimumRadius <= 0.0D || maximumRadius < minimumRadius) return 0.0D;
        double candidate = orbitalRadius * Math.pow(bodyMu / parentMu, 0.4D);
        return Double.isFinite(candidate)
                ? Math.max(minimumRadius, Math.min(maximumRadius, candidate)) : minimumRadius;
    }

    public static double circularOrbitSpeed(double mu, double radius) {
        if (!Double.isFinite(mu) || !Double.isFinite(radius) || mu <= 0.0D || radius <= 0.0D) return 0.0D;
        return Math.sqrt(mu / radius);
    }

    public static HohmannManeuver hohmannTransfer(double mu, double originRadius, double targetRadius) {
        if (!Double.isFinite(mu) || !Double.isFinite(originRadius) || !Double.isFinite(targetRadius)
                || mu <= 0.0D || originRadius <= 0.0D || targetRadius <= 0.0D
                || Math.abs(originRadius - targetRadius) < EPSILON) {
            return new HohmannManeuver(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        double semiMajorAxis = (originRadius + targetRadius) * 0.5D;
        double transferTime = Math.PI * Math.sqrt(semiMajorAxis * semiMajorAxis * semiMajorAxis / mu);
        double originCircular = circularOrbitSpeed(mu, originRadius);
        double targetCircular = circularOrbitSpeed(mu, targetRadius);
        double transferDeparture = Math.sqrt(mu * (2.0D / originRadius - 1.0D / semiMajorAxis));
        double transferArrival = Math.sqrt(mu * (2.0D / targetRadius - 1.0D / semiMajorAxis));
        double departureDeltaV = Math.abs(transferDeparture - originCircular);
        double arrivalDeltaV = Math.abs(targetCircular - transferArrival);
        HohmannManeuver result = new HohmannManeuver(transferTime, departureDeltaV,
                arrivalDeltaV, departureDeltaV + arrivalDeltaV, originCircular, targetCircular);
        return result.isFinite() ? result
                : new HohmannManeuver(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);
    }

    public static RendezvousStatus rendezvousStatus(double distance, double relativeSpeed,
                                                     double rangeRate, double captureDistance, double dockingSpeed) {
        if (!Double.isFinite(distance) || !Double.isFinite(relativeSpeed) || !Double.isFinite(rangeRate)
                || !Double.isFinite(captureDistance) || !Double.isFinite(dockingSpeed)
                || distance < 0.0D || relativeSpeed < 0.0D
                || captureDistance <= 0.0D || dockingSpeed < 0.0D) {
            return RendezvousStatus.OUT_OF_RANGE;
        }
        if (distance <= 1.5D && relativeSpeed <= dockingSpeed * 0.25D) {
            return RendezvousStatus.DOCKED;
        }
        if (distance <= captureDistance && relativeSpeed <= dockingSpeed) {
            return RendezvousStatus.CAPTURE_READY;
        }
        if (distance > captureDistance * 4.0D) return RendezvousStatus.OUT_OF_RANGE;
        if (rangeRate < -0.01D) return RendezvousStatus.CLOSING;
        if (rangeRate > 0.01D) return RendezvousStatus.RECEDING;
        return RendezvousStatus.TANGENTIAL;
    }

    /** Compatibility overload for callers without a measured range rate. */
    public static RendezvousStatus rendezvousStatus(double distance, double relativeSpeed,
                                                     double captureDistance, double dockingSpeed) {
        return rendezvousStatus(distance, relativeSpeed, -0.02D, captureDistance, dockingSpeed);
    }

    private static OrbitElements invalidOrbit() {
        return new OrbitElements(false, Double.NaN, Double.NaN, Double.NaN,
                Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NaN, Double.NaN,
                Double.NaN, Double.NaN, Double.NaN, Double.NaN);
    }

    /** Minimum impulsive plane-change cost for a given orbital speed. */
    public static double planeChangeDeltaV(
            double orbitalSpeed, double initialInclinationDegrees, double targetInclinationDegrees) {
        if (!Double.isFinite(orbitalSpeed) || !Double.isFinite(initialInclinationDegrees)
                || !Double.isFinite(targetInclinationDegrees) || orbitalSpeed < 0.0D) return 0.0D;
        double angle = Math.toRadians(Math.abs(targetInclinationDegrees - initialInclinationDegrees));
        angle = Math.min(Math.PI, angle);
        double deltaV = 2.0D * orbitalSpeed * Math.sin(angle * 0.5D);
        return Double.isFinite(deltaV) ? Math.max(0.0D, deltaV) : 0.0D;
    }

    private static double orientedAngleDegrees(Vector3 from, Vector3 to, Vector3 normal) {
        if (from == null || to == null || normal == null
                || !from.isFinite() || !to.isFinite() || !normal.isFinite()) return 0.0D;
        Vector3 a = from.normalized();
        Vector3 b = to.normalized();
        Vector3 n = normal.normalized();
        if (a.lengthSquared() < EPSILON || b.lengthSquared() < EPSILON
                || n.lengthSquared() < EPSILON) return 0.0D;
        double sine = n.dot(a.cross(b));
        double cosine = clamp(a.dot(b), -1.0D, 1.0D);
        return normaliseDegrees(Math.toDegrees(Math.atan2(sine, cosine)));
    }

    private static double normaliseDegrees(double degrees) {
        if (!Double.isFinite(degrees)) return 0.0D;
        double result = degrees % 360.0D;
        return result < 0.0D ? result + 360.0D : result;
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }
}
