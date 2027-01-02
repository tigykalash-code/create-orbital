package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.space.CelestialSystem.Body;

/**
 * Hohmann-style transfer-window planning over the mod's game-scaled Keplerian
 * ephemeris. Primary bodies are used for moon routes; local moon/parent routes
 * are treated as local rendezvous manoeuvres.
 */
public final class OrbitalNavigationSimulation {
    private static final double TWO_PI = Math.PI * 2.0D;
    private static final double WINDOW_TOLERANCE_RADIANS = Math.toRadians(2.0D);
    private static final double MAX_WAIT_TICKS = 20_000_000.0D;

    public record TransferPlan(
            boolean valid,
            boolean localRoute,
            boolean windowOpen,
            long waitTicks,
            long flightTicks,
            double currentPhaseDegrees,
            double requiredPhaseDegrees,
            double departureDeltaV,
            double arrivalDeltaV,
            double totalDeltaV,
            double synodicPeriodTicks,
            String message
    ) {
        public boolean isFinite() {
            return Double.isFinite(currentPhaseDegrees) && Double.isFinite(requiredPhaseDegrees)
                    && Double.isFinite(departureDeltaV) && Double.isFinite(arrivalDeltaV)
                    && Double.isFinite(totalDeltaV) && Double.isFinite(synodicPeriodTicks);
        }
    }

    private OrbitalNavigationSimulation() {
    }

    public static TransferPlan planTransfer(String originId, String targetId, long gameTime) {
        Body origin = CelestialSystem.findBody(originId).orElse(null);
        Body target = CelestialSystem.findBody(targetId).orElse(null);
        if (origin == null || target == null || origin.isStar() || target.isStar()
                || origin.id().equals(target.id())) {
            return invalid("Выбери другое небесное тело.");
        }

        String originPrimaryId = primaryBodyId(origin);
        String targetPrimaryId = primaryBodyId(target);
        if (originPrimaryId.equals(targetPrimaryId)) {
            CelestialSystem.Position originPosition = CelestialSystem.positionAt(origin.id(), gameTime);
            CelestialSystem.Position targetPosition = CelestialSystem.positionAt(target.id(), gameTime);
            double distance = originPosition.distance(targetPosition);
            double localDeltaV = Math.max(0.5D, Math.sqrt(Math.max(0.0D, distance)) * 0.08D);
            long flightTicks = Math.max(200L, Math.min(12_000L,
                    (long) Math.ceil(200.0D + distance * 3.0D)));
            return new TransferPlan(true, true, true, 0L, flightTicks,
                    0.0D, 0.0D, localDeltaV, localDeltaV * 0.5D,
                    localDeltaV * 1.5D, 0.0D, "Локальный манёвр между телами одной системы.");
        }

        Body originPrimary = CelestialSystem.findBody(originPrimaryId).orElse(null);
        Body targetPrimary = CelestialSystem.findBody(targetPrimaryId).orElse(null);
        if (originPrimary == null || targetPrimary == null
                || originPrimary.orbitalRadius() <= 0.0D || targetPrimary.orbitalRadius() <= 0.0D
                || originPrimary.orbitalPeriodTicks() <= 0L || targetPrimary.orbitalPeriodTicks() <= 0L) {
            return invalid("Для выбранной пары нет доступного орбитального решения.");
        }

        double mu = solarGravitationalParameter();
        double originRadius = CelestialSystem.positionAt(originPrimary.id(), gameTime)
                .distance(CelestialSystem.positionAt("sol", gameTime));
        double targetRadius = CelestialSystem.positionAt(targetPrimary.id(), gameTime)
                .distance(CelestialSystem.positionAt("sol", gameTime));
        OrbitalMechanicsSimulation.HohmannManeuver maneuver =
                OrbitalMechanicsSimulation.hohmannTransfer(mu, originRadius, targetRadius);
        if (maneuver.transferTimeSeconds() <= 0.0D || !maneuver.isFinite()) {
            return invalid("Не удалось рассчитать трансфер.");
        }

        double originAngle = orbitalAngle(originPrimary.id(), gameTime);
        double targetAngle = orbitalAngle(targetPrimary.id(), gameTime);
        double currentPhase = positiveAngle(targetAngle - originAngle);
        double originMeanMotion = TWO_PI / originPrimary.orbitalPeriodTicks();
        double targetMeanMotion = TWO_PI / targetPrimary.orbitalPeriodTicks();
        double relativeMotion = targetMeanMotion - originMeanMotion;
        if (Math.abs(relativeMotion) < 1.0E-12D) {
            return invalid("Орбитальные скорости тел слишком близки для окна Хомана.");
        }

        double flightTicks = maneuver.transferTimeSeconds() * OrbitalMechanicsSimulation.TICKS_PER_SECOND;
        double targetTravel = targetMeanMotion * flightTicks;
        // Both prograde Hohmann directions arrive at the opposite apsis after half an ellipse.
        // The target body therefore advances toward that point by subtracting its travel angle,
        // whether the destination orbit is inside or outside the origin orbit.
        double requiredPhase = positiveAngle(Math.PI - targetTravel);
        double signedError = signedAngle(requiredPhase - currentPhase);
        boolean windowOpen = Math.abs(signedError) <= WINDOW_TOLERANCE_RADIANS;

        double waitTicks;
        if (windowOpen) {
            waitTicks = 0.0D;
        } else if (relativeMotion > 0.0D) {
            waitTicks = positiveAngle(requiredPhase - currentPhase - WINDOW_TOLERANCE_RADIANS)
                    / relativeMotion;
        } else {
            waitTicks = positiveAngle(currentPhase - requiredPhase - WINDOW_TOLERANCE_RADIANS)
                    / -relativeMotion;
        }
        double synodic = TWO_PI / Math.abs(relativeMotion);
        if (!Double.isFinite(waitTicks) || waitTicks < 0.0D) waitTicks = MAX_WAIT_TICKS;
        waitTicks = Math.min(MAX_WAIT_TICKS, waitTicks);
        long flightTicksRounded = Math.max(1L, Math.min(Long.MAX_VALUE / 4L, Math.round(flightTicks)));
        long waitTicksRounded = Math.max(0L, Math.min((long) MAX_WAIT_TICKS, (long) Math.ceil(waitTicks)));
        return new TransferPlan(true, false, windowOpen, waitTicksRounded,
                flightTicksRounded, Math.toDegrees(currentPhase), Math.toDegrees(requiredPhase),
                maneuver.departureDeltaV(), maneuver.arrivalDeltaV(), maneuver.totalDeltaV(),
                synodic, windowOpen ? "Окно перелёта открыто." : "Ожидание следующего окна Хомана.");
    }

    /**
     * Unit world-space direction for the departure impulse. Outward transfers
     * use the origin body's prograde tangent; inward transfers use retrograde.
     * Local moon/parent routes point along the current relative position.
     */
    public static OrbitalMechanicsSimulation.Vector3 departureDirection(
            String originId, String targetId, long gameTime) {
        Body origin = CelestialSystem.findBody(originId).orElse(null);
        Body target = CelestialSystem.findBody(targetId).orElse(null);
        if (origin == null || target == null || origin.isStar() || target.isStar()
                || origin.id().equals(target.id())) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }

        String originPrimaryId = primaryBodyId(origin);
        String targetPrimaryId = primaryBodyId(target);
        if (originPrimaryId.equals(targetPrimaryId)) {
            CelestialSystem.Position from = CelestialSystem.positionAt(origin.id(), gameTime);
            CelestialSystem.Position to = CelestialSystem.positionAt(target.id(), gameTime);
            return new OrbitalMechanicsSimulation.Vector3(
                    to.x() - from.x(), 0.0D, to.z() - from.z()).normalized();
        }

        Body primary = CelestialSystem.findBody(originPrimaryId).orElse(null);
        Body destination = CelestialSystem.findBody(targetPrimaryId).orElse(null);
        if (primary == null || destination == null) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        CelestialSystem.Position before = CelestialSystem.positionAt(primary.id(), gameTime - 1L);
        CelestialSystem.Position after = CelestialSystem.positionAt(primary.id(), gameTime + 1L);
        OrbitalMechanicsSimulation.Vector3 tangent = new OrbitalMechanicsSimulation.Vector3(
                after.x() - before.x(), 0.0D, after.z() - before.z()).normalized();
        boolean outbound = destination.orbitalRadius() > primary.orbitalRadius();
        return outbound ? tangent : tangent.multiply(-1.0D);
    }

    /**
     * Minimum plane-change impulse estimate for the selected transfer.
     * Planet-to-planet routes compare heliocentric inclinations; moon routes
     * compare the moon orbital planes around their common parent. The current
     * catalogue does not store longitude of ascending node, so this is an
     * inclination-only lower-bound estimate, not a complete burn solution.
     */
    public static double planeChangeDeltaV(String originId, String targetId, long gameTime) {
        Body origin = CelestialSystem.findBody(originId).orElse(null);
        Body target = CelestialSystem.findBody(targetId).orElse(null);
        if (origin == null || target == null || origin.isStar() || target.isStar()
                || origin.id().equals(target.id())) return 0.0D;

        double inclinationDifference;
        double referenceSpeed;
        if (origin.parentId() != null && origin.parentId().equals(target.parentId())) {
            Body parent = CelestialSystem.findBody(origin.parentId()).orElse(null);
            if (parent == null) return 0.0D;
            inclinationDifference = Math.abs(Math.toDegrees(
                    origin.inclinationRadians() - target.inclinationRadians()));
            double radius = (origin.orbitalRadius() + target.orbitalRadius()) * 0.5D;
            referenceSpeed = localCircularSpeed(parent, radius);
        } else if (origin.parentId() != null && origin.parentId().equals(target.id())) {
            inclinationDifference = Math.toDegrees(Math.abs(origin.inclinationRadians()));
            referenceSpeed = localCircularSpeed(target, Math.max(1.0D, origin.orbitalRadius()));
        } else if (target.parentId() != null && target.parentId().equals(origin.id())) {
            inclinationDifference = Math.toDegrees(Math.abs(target.inclinationRadians()));
            referenceSpeed = localCircularSpeed(origin, Math.max(1.0D, target.orbitalRadius()));
        } else {
            Body originPrimary = CelestialSystem.findBody(primaryBodyId(origin)).orElse(null);
            Body targetPrimary = CelestialSystem.findBody(primaryBodyId(target)).orElse(null);
            if (originPrimary == null || targetPrimary == null
                    || originPrimary.orbitalRadius() <= 0.0D) return 0.0D;
            inclinationDifference = Math.abs(Math.toDegrees(
                    originPrimary.inclinationRadians() - targetPrimary.inclinationRadians()));
            double speedSquared = solarGravitationalParameter() / originPrimary.orbitalRadius();
            referenceSpeed = Math.sqrt(Math.max(0.0D, speedSquared));
        }
        return OrbitalMechanicsSimulation.planeChangeDeltaV(
                referenceSpeed, 0.0D, inclinationDifference);
    }

    private static double localCircularSpeed(Body parent, double orbitRadius) {
        if (parent == null || !Double.isFinite(orbitRadius) || orbitRadius <= 0.0D) return 0.0D;
        CelestialEnvironmentSimulation.Profile profile = CelestialEnvironmentSimulation.profile(parent.id());
        double gravityRadius = Math.max(8.0D, parent.physicalRadius() * 4.0D);
        double mu = OrbitalMechanicsSimulation.gravitationalParameter(
                profile.surfaceGravityG(), gravityRadius);
        return Math.sqrt(Math.max(0.0D, mu / orbitRadius));
    }

    public static double solarGravitationalParameter() {
        Body earth = CelestialSystem.findBody("terra").orElseThrow();
        double radius = earth.orbitalRadius();
        double periodSeconds = earth.orbitalPeriodTicks() / OrbitalMechanicsSimulation.TICKS_PER_SECOND;
        return 4.0D * Math.PI * Math.PI * radius * radius * radius
                / (periodSeconds * periodSeconds);
    }

    public static String primaryBodyId(Body body) {
        if (body.isMoon() && body.parentId() != null) {
            Body parent = CelestialSystem.findBody(body.parentId()).orElse(null);
            if (parent != null && !parent.isStar()) return parent.id();
        }
        return body.id();
    }

    private static double orbitalAngle(String bodyId, long gameTime) {
        CelestialSystem.Position position = CelestialSystem.positionAt(bodyId, gameTime);
        return Math.atan2(position.z(), position.x());
    }

    private static double positiveAngle(double angle) {
        double result = angle % TWO_PI;
        return result < 0.0D ? result + TWO_PI : result;
    }

    private static double signedAngle(double angle) {
        double result = positiveAngle(angle);
        return result > Math.PI ? result - TWO_PI : result;
    }

    private static TransferPlan invalid(String message) {
        return new TransferPlan(false, false, false, 0L, 0L,
                0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, message);
    }
}
