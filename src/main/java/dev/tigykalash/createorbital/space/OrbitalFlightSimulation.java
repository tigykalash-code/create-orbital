package dev.tigykalash.createorbital.space;

import dev.tigykalash.createorbital.space.CelestialSystem.Body;

import java.util.Locale;

/**
 * Server-authoritative flight state machine for the modular rocket.
 * Local altitude, speed, and orbital elements use metres and metres per second.
 * Interplanetary ephemerides remain game-scaled for Minecraft world coordinates.
 */
public final class OrbitalFlightSimulation {
    public static final double ORBIT_ALTITUDE = 160_000.0D;
    public static final double ORBITAL_SPEED = 7_800.0D;
    public static final int LANDING_DURATION_TICKS = 240;

    public static LaunchRequirements launchRequirements(String bodyId) {
        Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null || body.isStar()) {
            return new LaunchRequirements(ORBIT_ALTITUDE, ORBITAL_SPEED);
        }
        CelestialEnvironmentSimulation.Profile atmosphere =
                CelestialEnvironmentSimulation.profile(bodyId);
        double atmosphereClearance = atmosphere.surfacePressureKpa() > 0.01D
                ? CelestialEnvironmentSimulation.fullSpaceTransitionAltitude(bodyId) + 20_000.0D
                : 0.0D;
        double altitudeGain = Math.max(
                OrbitalPhysicsSimulation.minimumOrbitAltitude(bodyId), atmosphereClearance);
        double orbitalRadius = OrbitalPhysicsSimulation.referenceRadius(bodyId) + altitudeGain;
        double horizontalSpeed = OrbitalMechanicsSimulation.circularOrbitSpeed(
                OrbitalPhysicsSimulation.gravitationalParameter(bodyId), orbitalRadius);
        return new LaunchRequirements(altitudeGain,
                Double.isFinite(horizontalSpeed) ? horizontalSpeed : ORBITAL_SPEED);
    }

    public static String launchRequirementsLabel(String bodyId) {
        LaunchRequirements requirements = launchRequirements(bodyId);
        return String.format(Locale.ROOT, "REQ H%3.0f V%2.0f",
                requirements.altitudeGain(), requirements.horizontalSpeed());
    }

    public record LaunchRequirements(double altitudeGain, double horizontalSpeed) {
    }

    public enum Phase {
        SURFACE,
        ASCENT,
        LOW_ORBIT,
        TRANSFER,
        ARRIVAL_ORBIT,
        DESCENT
    }

    public record State(
            Phase phase,
            String currentBodyId,
            String targetBodyId,
            double ascentStartAltitude,
            int transferTicksTotal,
            int transferTicksRemaining,
            int descentTicksTotal,
            int descentTicksRemaining,
            String message
    ) {
        public State {
            if (phase == null) phase = Phase.SURFACE;
            if (CelestialSystem.findBody(currentBodyId).isEmpty()) currentBodyId = "terra";
            if (CelestialSystem.findBody(targetBodyId).isEmpty()) targetBodyId = currentBodyId;
            if (!Double.isFinite(ascentStartAltitude)) ascentStartAltitude = 0.0D;
            transferTicksTotal = Math.max(0, transferTicksTotal);
            transferTicksRemaining = Math.max(0, Math.min(transferTicksTotal, transferTicksRemaining));
            descentTicksTotal = Math.max(0, descentTicksTotal);
            descentTicksRemaining = Math.max(0, Math.min(descentTicksTotal, descentTicksRemaining));
            message = message == null ? "" : message;
        }

        public static State initial() {
            return new State(Phase.SURFACE, "terra", "terra", 0.0D,
                    0, 0, 0, 0, "Готовность: поверхность Терры");
        }

        public double progress() {
            if (phase == Phase.TRANSFER && transferTicksTotal > 0) {
                return 1.0D - transferTicksRemaining / (double) transferTicksTotal;
            }
            if (phase == Phase.DESCENT && descentTicksTotal > 0) {
                return 1.0D - descentTicksRemaining / (double) descentTicksTotal;
            }
            return switch (phase) {
                case LOW_ORBIT, ARRIVAL_ORBIT -> 1.0D;
                default -> 0.0D;
            };
        }

        public int remainingTicks() {
            return switch (phase) {
                case TRANSFER -> transferTicksRemaining;
                case DESCENT -> descentTicksRemaining;
                default -> 0;
            };
        }

        public State withTarget(String newTargetId, String newMessage) {
            return new State(phase, currentBodyId, newTargetId, ascentStartAltitude,
                    transferTicksTotal, transferTicksRemaining, descentTicksTotal,
                    descentTicksRemaining, newMessage);
        }
    }

    public record Action(State state, boolean accepted) {
    }

    private OrbitalFlightSimulation() {
    }

    public static Action beginLaunch(State state, boolean telemetryLinked, boolean engineControlLinked,
                                     boolean enginesArmed, float throttle, int engineCount, double altitude) {
        return beginLaunch(state, telemetryLinked, engineControlLinked, enginesArmed,
                throttle, engineCount, 0, 0, altitude);
    }

    public static Action beginLaunch(State state, boolean telemetryLinked, boolean engineControlLinked,
                                     boolean enginesArmed, float throttle, int engineCount,
                                     int fuelAmountMb, int fuelCapacityMb, double altitude) {
        if (state.phase() != Phase.SURFACE) {
            return reject(state, "Старт разрешён только с поверхности.");
        }
        Body launchBody = CelestialSystem.findBody(state.currentBodyId()).orElse(null);
        if (launchBody == null || !launchBody.isLandable()) {
            return reject(state, "На этом небесном теле нельзя выполнять взлёт с поверхности.");
        }
        if (!telemetryLinked) {
            return reject(state, "Нет связи с физикой корабля. Установи бортовой компьютер на собранный аппарат.");
        }
        if (!engineControlLinked || engineCount < 1) {
            return reject(state, "Двигатели или панель управления не обнаружены.");
        }
        if (fuelCapacityMb > 0 && fuelAmountMb <= 0) {
            return reject(state, "Жидкостные баки пусты. Заправь двигатель перед стартом.");
        }
        if (!enginesArmed || !Float.isFinite(throttle) || throttle < 0.25F) {
            return reject(state, "Для старта нужен режим ARM и газ не ниже 25%.");
        }
        State next = new State(Phase.ASCENT, state.currentBodyId(), state.targetBodyId(),
                altitude, 0, 0, 0, 0, "Старт подтверждён. Набирай высоту и горизонтальную скорость.");
        return new Action(next, true);
    }

    public static Action beginTransfer(State state, long gameTime) {
        if (state.phase() != Phase.LOW_ORBIT && state.phase() != Phase.ARRIVAL_ORBIT) {
            return reject(state, "Межпланетный манёвр доступен только с низкой орбиты.");
        }
        Body from = CelestialSystem.findBody(state.currentBodyId()).orElse(null);
        Body target = CelestialSystem.findBody(state.targetBodyId()).orElse(null);
        if (from == null || target == null || target.isStar()) {
            return reject(state, "Выбрана недоступная цель.");
        }
        if (from.id().equals(target.id())) {
            return reject(state, "Выбери другое небесное тело на панели навигации.");
        }
        CelestialSystem.Position fromPosition = CelestialSystem.positionAt(from.id(), gameTime);
        CelestialSystem.Position toPosition = CelestialSystem.positionAt(target.id(), gameTime);
        return beginTransferWithDistance(state, from, target, fromPosition.distance(toPosition));
    }

    /** Uses the saved physical planet coordinates so ETA matches the actual in-world route. */
    public static Action beginTransfer(State state, long gameTime, double physicalRouteDistance) {
        if (state.phase() != Phase.LOW_ORBIT && state.phase() != Phase.ARRIVAL_ORBIT) {
            return reject(state, "Межпланетный манёвр доступен только с низкой орбиты.");
        }
        Body from = CelestialSystem.findBody(state.currentBodyId()).orElse(null);
        Body target = CelestialSystem.findBody(state.targetBodyId()).orElse(null);
        if (from == null || target == null || target.isStar()) {
            return reject(state, "Выбрана недоступная цель.");
        }
        if (from.id().equals(target.id())) {
            return reject(state, "Выбери другое небесное тело на панели навигации.");
        }
        if (!Double.isFinite(physicalRouteDistance) || physicalRouteDistance < 0.0D) {
            return reject(state, "Не удалось рассчитать расстояние до цели.");
        }
        return beginTransferWithDistance(state, from, target, physicalRouteDistance);
    }


    /** Strict transfer gate used by the live cockpit: require a connected, armed, fuelled engine system. */
    public static Action beginTransfer(
            State state,
            long gameTime,
            double physicalRouteDistance,
            boolean telemetryLinked,
            boolean engineControlLinked,
            boolean enginesArmed,
            float throttle,
            int engineCount,
            int fuelAmountMb,
            int fuelCapacityMb
    ) {
        if (state.phase() != Phase.LOW_ORBIT && state.phase() != Phase.ARRIVAL_ORBIT) {
            return reject(state, "Межпланетный манёвр доступен только с низкой орбиты.");
        }
        if (!telemetryLinked) {
            return reject(state, "Нет телеметрии физического корабля.");
        }
        if (!engineControlLinked || engineCount < 1) {
            return reject(state, "Не обнаружены двигатели или панель управления.");
        }
        if (!Double.isFinite(physicalRouteDistance) || physicalRouteDistance < 0.0D) {
            return reject(state, "Не удалось рассчитать расстояние до цели.");
        }
        int requiredFuel = transferFuelCostMb(physicalRouteDistance);
        if (fuelCapacityMb > 0 && fuelAmountMb < requiredFuel) {
            return reject(state, "Недостаточно топлива для межпланетного импульса. Нужно "
                    + requiredFuel + " mB.");
        }
        if (!enginesArmed || !Float.isFinite(throttle) || throttle < 0.25F) {
            return reject(state, "Для межпланетного импульса включи ARM и газ не ниже 25%.");
        }
        return beginTransfer(state, gameTime, physicalRouteDistance);
    }

    public static int transferFuelCostMb(double distance) {
        if (!Double.isFinite(distance) || distance < 0.0D) return 0;
        return (int) Math.max(5.0D, Math.min(200.0D, Math.ceil(5.0D + Math.sqrt(distance) * 0.18D)));
    }

    public static int transferDurationTicks(double distance) {
        if (!Double.isFinite(distance) || distance < 0.0D) return 600;
        return (int) Math.max(600.0D, Math.min(18_000.0D, Math.ceil(600.0D + distance * 0.55D)));
    }

    private static Action beginTransferWithDistance(State state, Body from, Body target, double distance) {
        int duration = transferDurationTicks(distance);
        State next = new State(Phase.TRANSFER, from.id(), target.id(),
                state.ascentStartAltitude(), duration, duration, 0, 0,
                "Межпланетный перелёт начат: " + from.nameRu() + " → " + target.nameRu());
        return new Action(next, true);
    }

    public static Action beginLanding(State state) {
        if (state.phase() != Phase.LOW_ORBIT && state.phase() != Phase.ARRIVAL_ORBIT) {
            return reject(state, "Посадка доступна только с орбиты.");
        }
        String landingBodyId = state.phase() == Phase.LOW_ORBIT
                ? state.currentBodyId() : state.targetBodyId();
        Body target = CelestialSystem.findBody(landingBodyId).orElse(null);
        if (target == null || !target.isLandable()) {
            return reject(state, "У этого тела нет доступной твёрдой поверхности. Выбери его спутник.");
        }
        State next = new State(Phase.DESCENT, state.currentBodyId(), landingBodyId,
                state.ascentStartAltitude(), 0, 0,
                LANDING_DURATION_TICKS, LANDING_DURATION_TICKS,
                "Начато снижение к поверхности " + target.nameRu());
        return new Action(next, true);
    }

    public static Action abort(State state) {
        return switch (state.phase()) {
            case ASCENT -> new Action(new State(Phase.SURFACE, state.currentBodyId(), state.targetBodyId(),
                    0.0D, 0, 0, 0, 0, "Набор высоты отменён."), true);
            case TRANSFER -> new Action(new State(Phase.LOW_ORBIT, state.currentBodyId(), state.currentBodyId(),
                    state.ascentStartAltitude(), 0, 0, 0, 0, "Перелёт отменён. Корабль остался на исходной орбите."), true);
            case DESCENT -> new Action(new State(Phase.DESCENT, state.currentBodyId(), state.targetBodyId(),
                    state.ascentStartAltitude(), 0, 0, state.descentTicksTotal(),
                    state.descentTicksRemaining(), "Снижение приостановлено. Траектория остаётся физической; для ухода нужен новый импульс."), true);
            default -> reject(state, "Сейчас нечего отменять.");
        };
    }

    public static State tick(State state, double altitude, double horizontalSpeed) {
        if (state.phase() == Phase.ASCENT) {
            LaunchRequirements requirements = launchRequirements(state.currentBodyId());
            if (Double.isFinite(altitude) && Double.isFinite(horizontalSpeed)
                    && altitude - state.ascentStartAltitude() >= requirements.altitudeGain()
                    && horizontalSpeed >= requirements.horizontalSpeed()) {
                return new State(Phase.LOW_ORBIT, state.currentBodyId(), state.targetBodyId(),
                        state.ascentStartAltitude(), 0, 0, 0, 0,
                        "Низкая орбита достигнута. Можно рассчитывать межпланетный перелёт.");
            }
            return state;
        }
        if (state.phase() == Phase.TRANSFER) {
            int remaining = Math.max(0, state.transferTicksRemaining() - 1);
            String message = remaining == 0 && state.transferTicksRemaining() > 0
                    ? "Расчётное время перелёта истекло. Продолжай сближение и выполни захват орбиты."
                    : state.message();
            // ETA is a navigation estimate, not an arrival trigger. Capture is confirmed
            // only from the live rigid-body state around the selected destination.
            return new State(Phase.TRANSFER, state.currentBodyId(), state.targetBodyId(),
                    state.ascentStartAltitude(), state.transferTicksTotal(), remaining,
                    0, 0, message);
        }
        if (state.phase() == Phase.DESCENT) {
            int remaining = Math.max(0, state.descentTicksRemaining() - 1);
            String message = remaining == 0 && state.descentTicksRemaining() > 0
                    ? "Расчётное время снижения истекло. Посадка ещё не подтверждена: продолжай контролируемое снижение."
                    : state.message();
            // The timer is an estimate only. Physical contact completes landing.
            return new State(Phase.DESCENT, state.currentBodyId(), state.targetBodyId(),
                    state.ascentStartAltitude(), 0, 0, state.descentTicksTotal(), remaining,
                    message);
        }
        return state;
    }

    /** Complete ascent only after the measured osculating orbit clears the body. */
    public static State tick(State state, double altitude, double horizontalSpeed,
                             OrbitalMechanicsSimulation.OrbitElements orbit,
                             double surfaceRadius) {
        if (state.phase() != Phase.ASCENT) {
            return tick(state, altitude, horizontalSpeed);
        }
        if (orbit == null || !Double.isFinite(surfaceRadius) || surfaceRadius <= 0.0D) return state;
        double atmosphereEdge = CelestialEnvironmentSimulation.fullSpaceTransitionAltitude(state.currentBodyId());
        double minimumOrbitAltitude = Math.max(
                OrbitalPhysicsSimulation.minimumOrbitAltitude(state.currentBodyId()),
                atmosphereEdge + 20_000.0D);
        double maximumOrbitAltitude = minimumOrbitAltitude
                + Math.max(50_000.0D, minimumOrbitAltitude * 0.5D);
        boolean stable = OrbitalMechanicsSimulation.isSafeOrbit(
                orbit, surfaceRadius + minimumOrbitAltitude,
                surfaceRadius + maximumOrbitAltitude, 0.45D);
        if (!stable) return state;
        return new State(Phase.LOW_ORBIT, state.currentBodyId(), state.targetBodyId(),
                state.ascentStartAltitude(), 0, 0, 0, 0,
                String.format(Locale.ROOT, "Устойчивая орбита достигнута: перицентр %.0f, апоцентр %.0f.",
                        orbit.periapsis(), orbit.apoapsis()));
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        return Math.max(min, Math.min(max, value));
    }

    public static double altitudeAboveBody(State state, double currentWorldAltitude) {
        return switch (state.phase()) {
            case SURFACE -> 0.0D;
            case ASCENT -> Double.isFinite(currentWorldAltitude)
                    ? Math.max(0.0D, currentWorldAltitude - state.ascentStartAltitude()) : 0.0D;
            case LOW_ORBIT -> launchRequirements(state.currentBodyId()).altitudeGain();
            case ARRIVAL_ORBIT -> launchRequirements(state.targetBodyId()).altitudeGain();
            case TRANSFER -> 100_000.0D;
            case DESCENT -> launchRequirements(state.targetBodyId()).altitudeGain() * (1.0D - state.progress());
        };
    }

    public static CelestialSystem.Position mapPosition(State state, long gameTime, double ascentAltitude) {
        Body current = CelestialSystem.findBody(state.currentBodyId()).orElseThrow();
        CelestialSystem.Position currentPosition = CelestialSystem.positionAt(current.id(), gameTime);
        double currentOffset = OrbitalPhysicsSimulation.visualSurfaceRadius(current.id()) + 4.0D;

        if (state.phase() == Phase.TRANSFER) {
            Body target = CelestialSystem.findBody(state.targetBodyId()).orElseThrow();
            CelestialSystem.Position targetPosition = CelestialSystem.positionAt(target.id(), gameTime);
            double t = state.progress();
            double arc = Math.sin(t * Math.PI) * 420.0D;
            return new CelestialSystem.Position(
                    currentPosition.x() + (targetPosition.x() - currentPosition.x()) * t,
                    currentPosition.y() + (targetPosition.y() - currentPosition.y()) * t + arc,
                    currentPosition.z() + (targetPosition.z() - currentPosition.z()) * t);
        }

        if (state.phase() == Phase.ARRIVAL_ORBIT || state.phase() == Phase.DESCENT) {
            Body target = CelestialSystem.findBody(state.targetBodyId()).orElseThrow();
            CelestialSystem.Position targetPosition = CelestialSystem.positionAt(target.id(), gameTime);
            double targetRadius = OrbitalPhysicsSimulation.visualSurfaceRadius(target.id());
            double height = targetRadius + launchRequirements(target.id()).altitudeGain();
            if (state.phase() == Phase.DESCENT) {
                height = targetRadius + launchRequirements(target.id()).altitudeGain() * (1.0D - state.progress());
            }
            return targetPosition.add(new CelestialSystem.Position(0.0D, height, 0.0D));
        }

        double height = currentOffset;
        if (state.phase() == Phase.ASCENT) {
            height += Math.max(0.0D, Math.min(launchRequirements(current.id()).altitudeGain(), ascentAltitude - state.ascentStartAltitude()));
        } else if (state.phase() == Phase.LOW_ORBIT) {
            height += launchRequirements(current.id()).altitudeGain();
        }
        return currentPosition.add(new CelestialSystem.Position(0.0D, height, 0.0D));
    }

    public static String phaseLabel(Phase phase) {
        return switch (phase) {
            case SURFACE -> "SURFACE";
            case ASCENT -> "ASCENT";
            case LOW_ORBIT -> "LOW ORBIT";
            case TRANSFER -> "TRANSFER";
            case ARRIVAL_ORBIT -> "ARRIVAL ORBIT";
            case DESCENT -> "DESCENT";
        };
    }

    public static String progressLabel(State state) {
        if (state.phase() == Phase.TRANSFER || state.phase() == Phase.DESCENT) {
            return String.format(Locale.ROOT, "%3.0f%%", state.progress() * 100.0D);
        }
        return state.phase() == Phase.LOW_ORBIT || state.phase() == Phase.ARRIVAL_ORBIT
                ? "100%" : "---";
    }

    private static Action reject(State state, String message) {
        return new Action(new State(state.phase(), state.currentBodyId(), state.targetBodyId(),
                state.ascentStartAltitude(), state.transferTicksTotal(), state.transferTicksRemaining(),
                state.descentTicksTotal(), state.descentTicksRemaining(), message), false);
    }
}
