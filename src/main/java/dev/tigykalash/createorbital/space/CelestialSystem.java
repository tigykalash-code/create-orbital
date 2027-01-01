package dev.tigykalash.createorbital.space;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Compact, deterministic game-scale celestial catalogue.
 *
 * The distances and periods here are Orbital gameplay units, deliberately
 * compressed to make navigation and future transfers playable in Minecraft.
 * They are not real astronomical measurements.
 */
public final class CelestialSystem {
    public record Position(double x, double y, double z) {
        public Position add(Position other) {
            return new Position(x + other.x, y + other.y, z + other.z);
        }

        public double distance(Position other) {
            double dx = x - other.x;
            double dy = y - other.y;
            double dz = z - other.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        public boolean isFinite() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z);
        }
    }

    public record Body(
            String id,
            String nameRu,
            String type,
            String parentId,
            double orbitalRadius,
            long orbitalPeriodTicks,
            double eccentricity,
            double physicalRadius,
            double inclinationRadians,
            double phaseRadians
    ) {
        public boolean isStar() {
            return parentId == null;
        }

        public boolean isMoon() {
            return "MOON".equals(type);
        }

        public boolean isLandable() {
            return switch (type) {
                case "STAR", "GAS_GIANT", "RINGED_GIANT", "ICE_GIANT" -> false;
                default -> true;
            };
        }
    }

    public static final List<Body> BODIES = List.of(
            new Body("sol", "Солнце", "STAR", null, 0.0D, 0L, 0.0D, 420.0D, 0.0D, 0.0D),
            new Body("mercury", "Меркурий", "ROCKY", "sol", 1600.0D, 48_000L, 0.2056D, 8.0D, 0.122D, 0.2D),
            new Body("venus", "Венера", "ROCKY", "sol", 2500.0D, 78_000L, 0.0068D, 15.0D, 0.059D, 1.1D),
            new Body("terra", "Терра", "HABITABLE", "sol", 3600.0D, 120_000L, 0.0167D, 16.0D, 0.041D, 2.0D),
            new Body("luna", "Луна", "MOON", "terra", 520.0D, 24_000L, 0.0549D, 4.0D, 0.090D, 0.7D),
            new Body("mars", "Марс", "DESERT", "sol", 5100.0D, 200_000L, 0.0934D, 12.0D, 0.032D, 2.7D),
            new Body("phobos", "Фобос", "MOON", "mars", 190.0D, 8_500L, 0.0151D, 2.0D, 0.010D, 0.4D),
            new Body("deimos", "Деймос", "MOON", "mars", 360.0D, 21_000L, 0.0003D, 1.5D, 0.018D, 2.1D),
            new Body("jupiter", "Юпитер", "GAS_GIANT", "sol", 7800.0D, 420_000L, 0.0489D, 82.0D, 0.023D, 0.9D),
            new Body("europa", "Европа", "MOON", "jupiter", 620.0D, 55_000L, 0.009D, 6.0D, 0.031D, 1.8D),
            new Body("saturn", "Сатурн", "RINGED_GIANT", "sol", 10_800.0D, 700_000L, 0.0565D, 72.0D, 0.043D, 1.6D),
            new Body("titan", "Титан", "MOON", "saturn", 900.0D, 90_000L, 0.0288D, 9.0D, 0.026D, 0.6D),
            new Body("uranus", "Уран", "ICE_GIANT", "sol", 14_300.0D, 1_100_000L, 0.046D, 49.0D, 0.013D, 2.3D),
            new Body("neptune", "Нептун", "ICE_GIANT", "sol", 18_000.0D, 1_600_000L, 0.009D, 46.0D, 0.030D, 0.3D),
            new Body("pluto", "Плутон", "DWARF", "sol", 21_000.0D, 2_300_000L, 0.2488D, 5.0D, 0.170D, 2.8D)
    );

    private static final Map<String, Body> BY_ID = BODIES.stream()
            .collect(Collectors.toUnmodifiableMap(Body::id, Function.identity()));
    private static final List<Body> NAVIGABLE = BODIES.stream()
            .filter(body -> !body.isStar())
            .toList();

    private CelestialSystem() {
    }

    public static Optional<Body> findBody(String id) {
        return Optional.ofNullable(BY_ID.get(id));
    }

    public static String nextTargetId(String currentId) {
        if (NAVIGABLE.isEmpty()) return "terra";
        for (int i = 0; i < NAVIGABLE.size(); i++) {
            if (NAVIGABLE.get(i).id().equals(currentId)) {
                return NAVIGABLE.get((i + 1) % NAVIGABLE.size()).id();
            }
        }
        return NAVIGABLE.get(0).id();
    }

    /**
     * Returns a body's game-scale position relative to Sol at a given world
     * game tick. Elliptical orbits are solved with a short Newton iteration.
     */
    public static Position positionAt(String bodyId, long gameTime) {
        return positionAt(bodyId, gameTime, 0);
    }

    private static Position positionAt(String bodyId, long gameTime, int depth) {
        if (depth > 8) return new Position(0.0D, 0.0D, 0.0D);
        Body body = BY_ID.get(bodyId);
        if (body == null || body.isStar() || body.orbitalRadius() <= 0.0D
                || body.orbitalPeriodTicks() <= 0L) {
            return new Position(0.0D, 0.0D, 0.0D);
        }

        double meanAnomaly = Math.IEEEremainder(
                Math.PI * 2.0D * (gameTime / (double) body.orbitalPeriodTicks()) + body.phaseRadians(),
                Math.PI * 2.0D);
        double eccentricAnomaly = meanAnomaly;
        double eccentricity = Math.max(0.0D, Math.min(0.95D, body.eccentricity()));
        for (int i = 0; i < 10; i++) {
            double error = (eccentricAnomaly - eccentricity * Math.sin(eccentricAnomaly) - meanAnomaly)
                    / (1.0D - eccentricity * Math.cos(eccentricAnomaly));
            eccentricAnomaly -= error;
            if (Math.abs(error) < 1.0E-10D) break;
        }

        double x = body.orbitalRadius() * (Math.cos(eccentricAnomaly) - eccentricity);
        double z = body.orbitalRadius() * Math.sqrt(1.0D - eccentricity * eccentricity)
                * Math.sin(eccentricAnomaly);
        double inclination = body.inclinationRadians();
        Position local = new Position(x, z * Math.sin(inclination), z * Math.cos(inclination));

        if (body.parentId() == null) return local;
        return positionAt(body.parentId(), gameTime, depth + 1).add(local);
    }

    /**
     * Compact 19x5 top-down map for the MFD. The selected body is uppercase;
     * moons and planets are plotted at their current positions relative to Sol.
     */
    public static String[] orbitalMapRows(String selectedBodyId, long gameTime) {
        return orbitalMapRows(selectedBodyId, gameTime, null);
    }

    public static String[] orbitalMapRows(String selectedBodyId, long gameTime, Position craftPosition) {
        final int width = 19;
        final int height = 5;
        final int centreX = width / 2;
        final int centreZ = height / 2;
        final double mapRadius = 23_000.0D;
        char[][] grid = new char[height][width];
        for (int row = 0; row < height; row++) {
            java.util.Arrays.fill(grid[row], '.');
        }
        grid[centreZ][centreX] = '*';

        for (Body body : NAVIGABLE) {
            Position position = positionAt(body.id(), gameTime);
            int x = centreX + (int) Math.round(position.x() / mapRadius * (centreX - 1));
            int z = centreZ + (int) Math.round(position.z() / mapRadius * (centreZ));
            x = Math.max(0, Math.min(width - 1, x));
            z = Math.max(0, Math.min(height - 1, z));

            char marker = mapSymbol(body.id());
            if (body.id().equals(selectedBodyId)) marker = Character.toUpperCase(marker);
            if (grid[z][x] == '.' || body.id().equals(selectedBodyId)) {
                grid[z][x] = marker;
            }
        }

        if (craftPosition != null && craftPosition.isFinite()) {
            int craftX = centreX + (int) Math.round(craftPosition.x() / mapRadius * (centreX - 1));
            int craftZ = centreZ + (int) Math.round(craftPosition.z() / mapRadius * centreZ);
            craftX = Math.max(0, Math.min(width - 1, craftX));
            craftZ = Math.max(0, Math.min(height - 1, craftZ));
            grid[craftZ][craftX] = '@';
        }

        Body selected = BY_ID.getOrDefault(selectedBodyId, BY_ID.get("terra"));
        String[] rows = new String[8];
        rows[0] = "-- SOLAR MAP --";
        for (int row = 0; row < height; row++) {
            rows[row + 1] = "|" + new String(grid[row]) + "|";
        }
        rows[6] = "TARGET " + selected.nameRu().toUpperCase(Locale.ROOT);
        rows[7] = craftPosition == null ? "SHIP NO LINK" : "@ SHIP / SHIFT NEXT";
        return rows;
    }

    private static char mapSymbol(String bodyId) {
        return switch (bodyId) {
            case "mercury" -> 'm';
            case "venus" -> 'v';
            case "terra" -> 't';
            case "luna" -> 'l';
            case "mars" -> 'a';
            case "phobos" -> 'f';
            case "deimos" -> 'd';
            case "jupiter" -> 'j';
            case "europa" -> 'e';
            case "saturn" -> 's';
            case "titan" -> 'i';
            case "uranus" -> 'u';
            case "neptune" -> 'n';
            case "pluto" -> 'p';
            default -> '?';
        };
    }

    /** Eight short rows suitable for the physical MFD text area. */
    public static String[] navigationRows(String bodyId, long gameTime) {
        return navigationRows(bodyId, gameTime, null);
    }

    public static String[] navigationRows(String bodyId, long gameTime, Position craftPosition) {
        Body body = BY_ID.getOrDefault(bodyId, BY_ID.get("terra"));
        Position position = positionAt(body.id(), gameTime);
        String parentName = body.parentId() == null
                ? "SYSTEM" : BY_ID.get(body.parentId()).nameRu().toUpperCase(Locale.ROOT);
        double periodDays = body.orbitalPeriodTicks() / 24_000.0D;
        String range = craftPosition == null || !craftPosition.isFinite()
                ? "RANGE NO LINK"
                : String.format(Locale.ROOT, "RANGE %.0fu", position.distance(craftPosition));
        return new String[]{
                "-- SOLAR NAV --",
                "TARGET " + body.nameRu().toUpperCase(Locale.ROOT),
                "TYPE " + body.type(),
                "PARENT " + parentName,
                String.format(Locale.ROOT, "ORBIT %.0fu", body.orbitalRadius()),
                String.format(Locale.ROOT, "PERIOD %.1fd", periodDays),
                range,
                "SHIFT+CLICK: NEXT"
        };
    }
}
