package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.space.CelestialSystem.Body;

import java.util.ArrayList;
import java.util.List;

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

    public record TransferPath(
            boolean valid, boolean localRoute, long departureTick, long arrivalTick,
            List<CelestialSystem.Position> points, String message
    ) {
        public TransferPath {
            points = points == null ? List.of() : List.copyOf(points);
            message = message == null ? "" : message;
        }
        public boolean isFinite() {
            return valid && points.size() >= 2
                    && points.stream().allMatch(CelestialSystem.Position::isFinite);
        }
    }

    /** Local orbital traces before and after the currently edited impulsive maneuver. */
    public record OrbitPreview(
            boolean valid,
            OrbitalMechanicsSimulation.OrbitElements currentElements,
            OrbitalMechanicsSimulation.OrbitElements predictedElements,
            List<CelestialSystem.Position> currentOrbit,
            List<CelestialSystem.Position> predictedOrbit,
            String message
    ) {
        public OrbitPreview {
            currentOrbit = currentOrbit == null ? List.of() : List.copyOf(currentOrbit);
            predictedOrbit = predictedOrbit == null ? List.of() : List.copyOf(predictedOrbit);
            message = message == null ? "" : message;
        }
        public boolean isFinite() {
            return valid && isRenderableOrbit(currentElements)
                    && isRenderableOrbit(predictedElements)
                    && currentOrbit.size() >= 16
                    && currentOrbit.stream().allMatch(CelestialSystem.Position::isFinite)
                    && predictedOrbit.size() >= 16
                    && predictedOrbit.stream().allMatch(CelestialSystem.Position::isFinite);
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
     * Builds a two-dimensional map-ready trace of the measured orbit and the
     * orbit predicted after the currently edited instantaneous Δv vector.
     *
     * The vectors are built in the same radial/prograde/normal basis used by
     * the server-side burn guidance, then passed through the shared orbital
     * element solver. Returned points are relative to the parent body's centre.
     */
    public static OrbitPreview previewOrbitAfterImpulse(
            OrbitalMechanicsSimulation.OrbitElements orbit,
            double gravitationalParameter,
            double progradeDeltaV,
            double normalDeltaV,
            double radialDeltaV,
            int requestedSegments) {
        if (!isRenderableOrbit(orbit) || !Double.isFinite(gravitationalParameter)
                || gravitationalParameter <= 0.0D || !Double.isFinite(progradeDeltaV)
                || !Double.isFinite(normalDeltaV) || !Double.isFinite(radialDeltaV)) {
            return invalidOrbitPreview("Нет корректной телеметрии орбиты.");
        }
        int segments = Math.max(32, Math.min(256, requestedSegments));
        List<CelestialSystem.Position> currentTrace = sampleOrbit(orbit, segments);
        if (currentTrace.size() < 16) return invalidOrbitPreview("Не удалось построить текущую орбиту.");

        double inclination = Math.toRadians(orbit.inclinationDegrees());
        double node = Math.toRadians(orbit.ascendingNodeLongitudeDegrees());
        double argument = Math.toRadians(orbit.argumentOfPeriapsisDegrees());
        double anomaly = Math.toRadians(orbit.trueAnomalyDegrees());
        double semiLatusRectum = orbit.semiMajorAxis()
                * (1.0D - orbit.eccentricity() * orbit.eccentricity());
        double denominator = 1.0D + orbit.eccentricity() * Math.cos(anomaly);
        if (!Double.isFinite(semiLatusRectum) || semiLatusRectum <= 1.0E-9D
                || !Double.isFinite(denominator) || denominator <= 1.0E-9D) {
            return invalidOrbitPreview("Орбитальные элементы не задают конечное положение.");
        }

        double cosNode = Math.cos(node), sinNode = Math.sin(node);
        double cosI = Math.cos(inclination), sinI = Math.sin(inclination);
        double cosArgument = Math.cos(argument), sinArgument = Math.sin(argument);
        double px = cosNode * cosArgument - sinNode * cosI * sinArgument;
        double py = sinI * sinArgument;
        double pz = sinNode * cosArgument + cosNode * cosI * sinArgument;
        double qx = -cosNode * sinArgument - sinNode * cosI * cosArgument;
        double qy = sinI * cosArgument;
        double qz = -sinNode * sinArgument + cosNode * cosI * cosArgument;

        double cosNu = Math.cos(anomaly), sinNu = Math.sin(anomaly);
        double radius = semiLatusRectum / denominator;
        OrbitalMechanicsSimulation.Vector3 radial = new OrbitalMechanicsSimulation.Vector3(
                px * cosNu + qx * sinNu,
                py * cosNu + qy * sinNu,
                pz * cosNu + qz * sinNu).normalized();
        OrbitalMechanicsSimulation.Vector3 tangent = new OrbitalMechanicsSimulation.Vector3(
                -px * sinNu + qx * cosNu,
                -py * sinNu + qy * cosNu,
                -pz * sinNu + qz * cosNu).normalized();
        OrbitalMechanicsSimulation.Vector3 normal = radial.cross(tangent).normalized();
        double speedScale = Math.sqrt(gravitationalParameter / semiLatusRectum);
        OrbitalMechanicsSimulation.Vector3 position = radial.multiply(radius);
        OrbitalMechanicsSimulation.Vector3 velocity = radial.multiply(speedScale
                        * orbit.eccentricity() * sinNu)
                .add(tangent.multiply(speedScale * (1.0D + orbit.eccentricity() * cosNu)));
        OrbitalMechanicsSimulation.Vector3 postVelocity = velocity
                .add(tangent.multiply(progradeDeltaV))
                .add(normal.multiply(normalDeltaV))
                .add(radial.multiply(radialDeltaV));
        OrbitalMechanicsSimulation.OrbitElements predicted =
                OrbitalMechanicsSimulation.calculateOrbit(position, postVelocity, gravitationalParameter);
        if (!isRenderableOrbit(predicted)) return invalidOrbitPreview("Импульс не дал конечной прогнозной орбиты.");
        List<CelestialSystem.Position> predictedTrace = sampleOrbit(predicted, segments);
        if (predictedTrace.size() < 16) {
            return invalidOrbitPreview("Прогнозная орбита не может быть отображена.");
        }
        return new OrbitPreview(true, orbit, predicted, currentTrace, predictedTrace,
                predicted.bound() ? "Пунктир — текущая орбита, янтарная линия — после импульса."
                        : "Прогнозная траектория открытая: корабль покинет замкнутую орбиту.");
    }

    /** Returns a point on an orbit relative to its central body. */
    public static CelestialSystem.Position orbitPositionAtTrueAnomaly(
            OrbitalMechanicsSimulation.OrbitElements orbit, double trueAnomalyDegrees) {
        if (!isRenderableOrbit(orbit) || !Double.isFinite(trueAnomalyDegrees)) {
            return new CelestialSystem.Position(Double.NaN, Double.NaN, Double.NaN);
        }
        double e = orbit.eccentricity();
        double p = orbit.semiMajorAxis() * (1.0D - e * e);
        double nu = Math.toRadians(trueAnomalyDegrees);
        double denominator = 1.0D + e * Math.cos(nu);
        if (p <= 1.0E-9D || denominator <= 1.0E-9D) {
            return new CelestialSystem.Position(Double.NaN, Double.NaN, Double.NaN);
        }
        double i = Math.toRadians(orbit.inclinationDegrees());
        double omega = Math.toRadians(orbit.ascendingNodeLongitudeDegrees());
        double argument = Math.toRadians(orbit.argumentOfPeriapsisDegrees());
        double co = Math.cos(omega), so = Math.sin(omega);
        double ci = Math.cos(i), si = Math.sin(i);
        double ca = Math.cos(argument), sa = Math.sin(argument);
        double px = co * ca - so * ci * sa;
        double py = si * sa;
        double pz = so * ca + co * ci * sa;
        double qx = -co * sa - so * ci * ca;
        double qy = si * ca;
        double qz = -so * sa + co * ci * ca;
        double radius = p / denominator;
        double c = Math.cos(nu), sn = Math.sin(nu);
        return new CelestialSystem.Position(
                radius * (px * c + qx * sn),
                radius * (py * c + qy * sn),
                radius * (pz * c + qz * sn));
    }

    private static List<CelestialSystem.Position> sampleOrbit(
            OrbitalMechanicsSimulation.OrbitElements orbit, int segments) {
        if (!isRenderableOrbit(orbit) || orbit.eccentricity() < 0.0D) return List.of();
        double e = orbit.eccentricity();
        double start, end;
        if (orbit.bound() && e < 1.0D) {
            start = 0.0D;
            end = Math.PI * 2.0D;
        } else if (e > 1.0D) {
            double limit = Math.acos(-1.0D / e) * 0.985D;
            start = -limit;
            end = limit;
        } else {
            return List.of();
        }
        List<CelestialSystem.Position> points = new ArrayList<>(segments + 1);
        for (int i = 0; i <= segments; i++) {
            double anomaly = start + (end - start) * i / segments;
            CelestialSystem.Position point = orbitPositionAtTrueAnomaly(
                    orbit, Math.toDegrees(anomaly));
            if (!point.isFinite()) return List.of();
            points.add(point);
        }
        return points;
    }

    /** True for finite elliptic or hyperbolic conics that can be plotted on the map. */
    public static boolean canRenderOrbit(OrbitalMechanicsSimulation.OrbitElements orbit) {
        return isRenderableOrbit(orbit);
    }

    private static boolean isRenderableOrbit(OrbitalMechanicsSimulation.OrbitElements orbit) {
        if (orbit == null) return false;
        boolean finiteCore = Double.isFinite(orbit.semiMajorAxis())
                && Double.isFinite(orbit.eccentricity())
                && Double.isFinite(orbit.specificEnergy())
                && Double.isFinite(orbit.radialVelocity())
                && Double.isFinite(orbit.inclinationDegrees())
                && Double.isFinite(orbit.ascendingNodeLongitudeDegrees())
                && Double.isFinite(orbit.argumentOfPeriapsisDegrees())
                && Double.isFinite(orbit.trueAnomalyDegrees());
        if (!finiteCore) return false;
        double p = orbit.semiMajorAxis() * (1.0D - orbit.eccentricity() * orbit.eccentricity());
        return Double.isFinite(p) && p > 1.0E-9D
                && (orbit.bound()
                    ? orbit.eccentricity() < 1.0D
                    : orbit.eccentricity() > 1.0D);
    }

    private static OrbitPreview invalidOrbitPreview(String message) {
        return new OrbitPreview(false, null, null, List.of(), List.of(), message);
    }

    /**
     * Samples the transfer planned by the game-scale Hohmann window solver.
     * Interplanetary routes use a half-ellipse; moon/parent routes use a local
     * rendezvous curve. This only draws a route and never teleports a vessel.
     */
    public static TransferPath transferPath(
            String originId, String targetId, long gameTime,
            CelestialSystem.Position craftPosition, int requestedSegments) {
        TransferPlan plan = planTransfer(originId, targetId, gameTime);
        if (!plan.valid()) return invalidPath(plan.message());
        Body origin = CelestialSystem.findBody(originId).orElse(null);
        Body target = CelestialSystem.findBody(targetId).orElse(null);
        if (origin == null || target == null || origin.isStar() || target.isStar()) {
            return invalidPath("Для этого маршрута нет геометрии перелёта.");
        }

        int segments = Math.max(8, Math.min(256, requestedSegments));
        long departureTick = safeAddTicks(gameTime, plan.waitTicks());
        long arrivalTick = safeAddTicks(departureTick, plan.flightTicks());
        List<CelestialSystem.Position> points = new ArrayList<>(segments + 1);

        if (plan.localRoute()) {
            CelestialSystem.Position start = craftPosition != null && craftPosition.isFinite()
                    ? craftPosition : CelestialSystem.positionAt(origin.id(), departureTick);
            CelestialSystem.Position end = CelestialSystem.positionAt(target.id(), arrivalTick);
            double dx = end.x() - start.x();
            double dz = end.z() - start.z();
            double distance = Math.max(1.0D, Math.hypot(dx, dz));
            double bend = distance * 0.16D;
            double controlX = (start.x() + end.x()) * 0.5D - dz / distance * bend;
            double controlZ = (start.z() + end.z()) * 0.5D + dx / distance * bend;
            for (int i = 0; i <= segments; i++) {
                double t = i / (double) segments;
                double u = 1.0D - t;
                double x = u*u*start.x() + 2.0D*u*t*controlX + t*t*end.x();
                double z = u*u*start.z() + 2.0D*u*t*controlZ + t*t*end.z();
                double y = start.y() + (end.y() - start.y()) * t
                        + Math.sin(Math.PI * t) * Math.min(48.0D, distance * 0.10D);
                points.add(new CelestialSystem.Position(x, y, z));
            }
            points.set(0, start);
            points.set(points.size() - 1, end);
            return new TransferPath(true, true, departureTick, arrivalTick, points, plan.message());
        }

        Body originPrimary = CelestialSystem.findBody(primaryBodyId(origin)).orElse(null);
        Body targetPrimary = CelestialSystem.findBody(primaryBodyId(target)).orElse(null);
        if (originPrimary == null || targetPrimary == null) {
            return invalidPath("Не найдены центральные тела маршрута.");
        }
        CelestialSystem.Position targetAtArrival =
                CelestialSystem.positionAt(targetPrimary.id(), arrivalTick);
        CelestialSystem.Position start = craftPosition != null && craftPosition.isFinite()
                ? craftPosition : CelestialSystem.positionAt(originPrimary.id(), departureTick);
        CelestialSystem.Position sunStart = CelestialSystem.positionAt("sol", departureTick);
        CelestialSystem.Position sunEnd = CelestialSystem.positionAt("sol", arrivalTick);
        double sx = start.x() - sunStart.x(), sz = start.z() - sunStart.z();
        double tx = targetAtArrival.x() - sunEnd.x(), tz = targetAtArrival.z() - sunEnd.z();
        double r1 = Math.hypot(sx, sz), r2 = Math.hypot(tx, tz);
        if (!Double.isFinite(r1) || !Double.isFinite(r2) || r1 < 1.0D || r2 < 1.0D) {
            return invalidPath("Не удалось определить радиусы орбит перелёта.");
        }

        double a = (r1 + r2) * 0.5D;
        double e = Math.abs(r2 - r1) / (r1 + r2);
        double p = a * (1.0D - e * e);
        double theta0 = Math.atan2(sz, sx);
        double startAnomaly = r2 >= r1 ? 0.0D : Math.PI;
        for (int i = 0; i <= segments; i++) {
            double t = i / (double) segments;
            double anomaly = startAnomaly + Math.PI * t;
            double radius = p / (1.0D + e * Math.cos(anomaly));
            double theta = theta0 + Math.PI * t;
            double x = sunStart.x() + (sunEnd.x() - sunStart.x()) * t + Math.cos(theta) * radius;
            double z = sunStart.z() + (sunEnd.z() - sunStart.z()) * t + Math.sin(theta) * radius;
            double y = start.y() + (targetAtArrival.y() - start.y()) * t;
            points.add(new CelestialSystem.Position(x, y, z));
        }
        points.set(0, start);
        points.set(points.size() - 1, targetAtArrival);
        return new TransferPath(true, false, departureTick, arrivalTick, points, plan.message());
    }

    private static long safeAddTicks(long first, long second) {
        if (second > 0L && first > Long.MAX_VALUE - second) return Long.MAX_VALUE;
        if (second < 0L && first < Long.MIN_VALUE - second) return Long.MIN_VALUE;
        return first + second;
    }

    private static TransferPath invalidPath(String message) {
        return new TransferPath(false, false, 0L, 0L, List.of(), message);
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
     * compare the moon orbital planes around their common parent. Orbital
     * normals include inclination and longitude of ascending node, but the
     * result remains a minimum impulsive estimate without node-timing logic.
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
            inclinationDifference = CelestialSystem.orbitalPlaneAngleDegrees(origin.id(), target.id());
            double radius = (origin.orbitalRadius() + target.orbitalRadius()) * 0.5D;
            referenceSpeed = localCircularSpeed(parent, radius);
        } else if (origin.parentId() != null && origin.parentId().equals(target.id())) {
            inclinationDifference = CelestialSystem.orbitalPlaneAngleDegrees(origin.id(), target.id());
            referenceSpeed = localCircularSpeed(target, Math.max(1.0D, origin.orbitalRadius()));
        } else if (target.parentId() != null && target.parentId().equals(origin.id())) {
            inclinationDifference = CelestialSystem.orbitalPlaneAngleDegrees(origin.id(), target.id());
            referenceSpeed = localCircularSpeed(origin, Math.max(1.0D, target.orbitalRadius()));
        } else {
            Body originPrimary = CelestialSystem.findBody(primaryBodyId(origin)).orElse(null);
            Body targetPrimary = CelestialSystem.findBody(primaryBodyId(target)).orElse(null);
            if (originPrimary == null || targetPrimary == null
                    || originPrimary.orbitalRadius() <= 0.0D) return 0.0D;
            inclinationDifference = CelestialSystem.orbitalPlaneAngleDegrees(
                    originPrimary.id(), targetPrimary.id());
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

    public record NodePass(boolean valid, String label, double timeToNodeSeconds,
                           long timeToNodeTicks, double trueAnomalyDegrees,
                           double longitudeDegrees, double planeChangeDeltaV) {
        public boolean isFinite() {
            return valid && Double.isFinite(timeToNodeSeconds) && timeToNodeSeconds >= 0.0D
                    && Double.isFinite(trueAnomalyDegrees) && Double.isFinite(longitudeDegrees)
                    && Double.isFinite(planeChangeDeltaV) && planeChangeDeltaV >= 0.0D;
        }
    }

    public record ManeuverNodes(boolean valid, NodePass ascending, NodePass descending, String message) {
        public boolean isFinite() {
            return valid && ascending != null && descending != null
                    && ascending.isFinite() && descending.isFinite();
        }
    }

    /**
     * Predicts the next ascending and descending crossings of the XZ reference plane.
     * Uses Kepler's equation, so the prediction remains correct on eccentric bound orbits.
     * The reported impulse is the ideal instantaneous inclination correction to that plane.
     */
    /** Uses the default ecliptic XZ plane. */
    public static ManeuverNodes predictManeuverNodes(
            OrbitalMechanicsSimulation.OrbitElements orbit, double gravitationalParameter) {
        return predictManeuverNodes(orbit, gravitationalParameter,
                new CelestialSystem.Position(0.0D, -1.0D, 0.0D));
    }

    /** Uses the selected celestial body's catalogued orbital plane as the AN/DN reference. */
    public static ManeuverNodes predictManeuverNodes(
            OrbitalMechanicsSimulation.OrbitElements orbit, double gravitationalParameter,
            String referenceBodyId) {
        if (CelestialSystem.findBody(referenceBodyId).isEmpty()) {
            return invalidNodes("Опорное небесное тело не найдено.");
        }
        return predictManeuverNodes(orbit, gravitationalParameter,
                CelestialSystem.orbitalPlaneNormal(referenceBodyId));
    }

    /**
     * Finds the two intersections between the vessel's osculating plane and an
     * arbitrary reference plane. The node direction and crossing sense are
     * calculated in the vessel's full 3D orbital frame.
     */
    public static ManeuverNodes predictManeuverNodes(
            OrbitalMechanicsSimulation.OrbitElements orbit, double gravitationalParameter,
            CelestialSystem.Position referenceNormal) {
        if (orbit == null || !orbit.bound() || !orbit.isFinite()
                || !Double.isFinite(gravitationalParameter) || gravitationalParameter <= 0.0D
                || orbit.semiMajorAxis() <= 0.0D || orbit.eccentricity() < 0.0D
                || orbit.eccentricity() >= 1.0D || orbit.periodSeconds() <= 0.0D
                || referenceNormal == null || !referenceNormal.isFinite()) {
            return invalidNodes("Для узлов нужна рассчитанная замкнутая орбита и опорная плоскость.");
        }
        double referenceLength = Math.sqrt(referenceNormal.x() * referenceNormal.x()
                + referenceNormal.y() * referenceNormal.y()
                + referenceNormal.z() * referenceNormal.z());
        if (!Double.isFinite(referenceLength) || referenceLength < 1.0E-9D) {
            return invalidNodes("Опорная плоскость имеет неверную нормаль.");
        }
        double nx = referenceNormal.x() / referenceLength;
        double ny = referenceNormal.y() / referenceLength;
        double nz = referenceNormal.z() / referenceLength;

        double inclination = Math.toRadians(Math.max(0.0D,
                Math.min(180.0D, orbit.inclinationDegrees())));
        double ascendingNode = Math.toRadians(orbit.ascendingNodeLongitudeDegrees());
        double cosI = Math.cos(inclination), sinI = Math.sin(inclination);
        double cosNode = Math.cos(ascendingNode), sinNode = Math.sin(ascendingNode);

        // Periapsis-axis and in-plane transverse-axis in the world frame.
        double pX = cosNode, pY = 0.0D, pZ = sinNode;
        double qX = -sinNode * cosI, qY = sinI, qZ = cosNode * cosI;
        // The current orbit normal follows the same orientation convention as CelestialSystem.
        double orbitNx = -sinI * sinNode;
        double orbitNy = -cosI;
        double orbitNz = sinI * cosNode;
        double normalDot = Math.max(-1.0D, Math.min(1.0D,
                orbitNx * nx + orbitNy * ny + orbitNz * nz));
        double planeAngleDegrees = Math.toDegrees(Math.acos(normalDot));

        // A*cos(u) + B*sin(u) = 0 gives both intersections of the two planes.
        double a = nx * pX + ny * pY + nz * pZ;
        double b = nx * qX + ny * qY + nz * qZ;
        if (!Double.isFinite(a) || !Double.isFinite(b) || Math.hypot(a, b) < 1.0E-8D) {
            return invalidNodes("ОРБИТЫ КОПЛАНАРНЫ: узлы пересечения не определены.");
        }
        double firstArgumentOfLatitude = positiveAngle(Math.atan2(-a, b));
        double firstDerivativeDot = nx * (-Math.sin(firstArgumentOfLatitude) * pX
                + Math.cos(firstArgumentOfLatitude) * qX)
                + ny * (-Math.sin(firstArgumentOfLatitude) * pY
                + Math.cos(firstArgumentOfLatitude) * qY)
                + nz * (-Math.sin(firstArgumentOfLatitude) * pZ
                + Math.cos(firstArgumentOfLatitude) * qZ);
        // Ascending is the crossing toward the positive local vertical, matching
        // the legacy XZ convention where the vessel's Y coordinate increases.
        double ascendingArgument = firstDerivativeDot < 0.0D
                ? firstArgumentOfLatitude : positiveAngle(firstArgumentOfLatitude + Math.PI);
        double descendingArgument = positiveAngle(ascendingArgument + Math.PI);

        double argumentPeriapsis = Math.toRadians(orbit.argumentOfPeriapsisDegrees());
        double currentTrueAnomaly = Math.toRadians(orbit.trueAnomalyDegrees());
        double ascendingTrueAnomaly = positiveAngle(ascendingArgument - argumentPeriapsis);
        double descendingTrueAnomaly = positiveAngle(descendingArgument - argumentPeriapsis);
        double ascendingX = Math.cos(ascendingArgument) * pX + Math.sin(ascendingArgument) * qX;
        double ascendingZ = Math.cos(ascendingArgument) * pZ + Math.sin(ascendingArgument) * qZ;
        double ascendingLongitude = Math.toDegrees(positiveAngle(Math.atan2(ascendingZ, ascendingX)));
        double descendingLongitude = Math.toDegrees(positiveAngle(Math.atan2(-ascendingZ, -ascendingX)));

        NodePass ascending = nodePass("AN", ascendingTrueAnomaly, currentTrueAnomaly,
                orbit, gravitationalParameter, planeAngleDegrees, ascendingLongitude);
        NodePass descending = nodePass("DN", descendingTrueAnomaly, currentTrueAnomaly,
                orbit, gravitationalParameter, planeAngleDegrees, descendingLongitude);
        if (ascending == null || descending == null || !ascending.isFinite() || !descending.isFinite()) {
            return invalidNodes("Не удалось рассчитать пересечение орбитальных плоскостей.");
        }
        return new ManeuverNodes(true, ascending, descending,
                "AN/DN рассчитаны относительно выбранной опорной плоскости.");
    }

    private static NodePass nodePass(String label, double targetTrueAnomaly, double currentTrueAnomaly,
                                     OrbitalMechanicsSimulation.OrbitElements orbit, double mu,
                                     double inclinationDegrees, double longitudeDegrees) {
        double eccentricity = orbit.eccentricity();
        double currentMean = meanAnomaly(currentTrueAnomaly, eccentricity);
        double targetMean = meanAnomaly(targetTrueAnomaly, eccentricity);
        double meanMotion = TWO_PI / orbit.periodSeconds();
        if (!Double.isFinite(currentMean) || !Double.isFinite(targetMean)
                || !Double.isFinite(meanMotion) || meanMotion <= 0.0D) return null;
        double meanTravel = positiveAngle(targetMean - currentMean);
        double seconds = meanTravel / meanMotion;
        double semiLatusRectum = orbit.semiMajorAxis() * (1.0D - eccentricity * eccentricity);
        double radius = semiLatusRectum / (1.0D + eccentricity * Math.cos(targetTrueAnomaly));
        double speedSquared = mu * (2.0D / radius - 1.0D / orbit.semiMajorAxis());
        if (!Double.isFinite(seconds) || !Double.isFinite(radius) || radius <= 0.0D
                || !Double.isFinite(speedSquared) || speedSquared < 0.0D) return null;
        double speed = Math.sqrt(speedSquared);
        double deltaV = 2.0D * speed * Math.sin(Math.toRadians(inclinationDegrees) * 0.5D);
        long ticks = Math.max(0L, Math.min(Long.MAX_VALUE / 4L, Math.round(seconds * 20.0D)));
        return new NodePass(true, label, seconds, ticks, Math.toDegrees(targetTrueAnomaly),
                positiveAngle(Math.toRadians(longitudeDegrees)) * 180.0D / Math.PI, deltaV);
    }

    private static double meanAnomaly(double trueAnomaly, double eccentricity) {
        double root = Math.sqrt((1.0D - eccentricity) / (1.0D + eccentricity));
        double eccentricAnomaly = 2.0D * Math.atan2(
                root * Math.sin(trueAnomaly * 0.5D), Math.cos(trueAnomaly * 0.5D));
        eccentricAnomaly = positiveAngle(eccentricAnomaly);
        return positiveAngle(eccentricAnomaly - eccentricity * Math.sin(eccentricAnomaly));
    }

    private static ManeuverNodes invalidNodes(String message) {
        NodePass invalid = new NodePass(false, "--", 0.0D, 0L, 0.0D, 0.0D, 0.0D);
        return new ManeuverNodes(false, invalid, invalid, message);
    }

    private static TransferPlan invalid(String message) {
        return new TransferPlan(false, false, false, 0L, 0L,
                0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D, message);
    }
}
