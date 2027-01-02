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

        public Position subtract(Position other) {
            return new Position(x - other.x, y - other.y, z - other.z);
        }

        public double dot(Position other) {
            return x * other.x + y * other.y + z * other.z;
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
            double phaseRadians,
            double ascendingNodeLongitudeRadians
    ) {
        /** Backwards-compatible constructor for bodies with a zero node longitude. */
        public Body(String id, String nameRu, String type, String parentId,
                    double orbitalRadius, long orbitalPeriodTicks, double eccentricity,
                    double physicalRadius, double inclinationRadians, double phaseRadians) {
            this(id, nameRu, type, parentId, orbitalRadius, orbitalPeriodTicks,
                    eccentricity, physicalRadius, inclinationRadians, phaseRadians, 0.0D);
        }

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
            new Body("mercury", "Меркурий", "ROCKY", "sol", 1600.0D, 48_000L, 0.2056D, 8.0D, 0.122D, 0.2D, Math.toRadians(48.331D)),
            new Body("venus", "Венера", "ROCKY", "sol", 2500.0D, 78_000L, 0.0068D, 15.0D, 0.059D, 1.1D, Math.toRadians(76.680D)),
            new Body("terra", "Терра", "HABITABLE", "sol", 3600.0D, 120_000L, 0.0167D, 16.0D, 0.041D, 2.0D, Math.toRadians(0.0D)),
            new Body("luna", "Луна", "MOON", "terra", 520.0D, 24_000L, 0.0549D, 4.0D, 0.090D, 0.7D, Math.toRadians(125.08D)),
            new Body("mars", "Марс", "DESERT", "sol", 5100.0D, 200_000L, 0.0934D, 12.0D, 0.032D, 2.7D, Math.toRadians(49.558D)),
            new Body("phobos", "Фобос", "MOON", "mars", 190.0D, 8_500L, 0.0151D, 2.0D, 0.010D, 0.4D),
            new Body("deimos", "Деймос", "MOON", "mars", 360.0D, 21_000L, 0.0003D, 1.5D, 0.018D, 2.1D),
            new Body("ceres", "Церера", "DWARF", "sol", 6500.0D, 315_000L, 0.0758D, 4.0D, 0.184D, 1.4D, Math.toRadians(80.305D)),
            new Body("vesta", "Веста", "ASTEROID", "sol", 6750.0D, 325_000L, 0.089D, 2.6D, 0.123D, 0.5D, Math.toRadians(103.8D)),
            new Body("jupiter", "Юпитер", "GAS_GIANT", "sol", 7800.0D, 420_000L, 0.0489D, 82.0D, 0.023D, 0.9D, Math.toRadians(100.464D)),
            new Body("io", "Ио", "MOON", "jupiter", 430.0D, 42_000L, 0.0041D, 6.0D, 0.001D, 0.8D),
            new Body("europa", "Европа", "MOON", "jupiter", 620.0D, 55_000L, 0.009D, 6.0D, 0.031D, 1.8D),
            new Body("ganymede", "Ганимед", "MOON", "jupiter", 900.0D, 85_000L, 0.0013D, 8.0D, 0.003D, 2.3D),
            new Body("callisto", "Каллисто", "MOON", "jupiter", 1450.0D, 205_000L, 0.0074D, 7.0D, 0.005D, 1.1D),
            new Body("saturn", "Сатурн", "RINGED_GIANT", "sol", 10_800.0D, 700_000L, 0.0565D, 72.0D, 0.043D, 1.6D, Math.toRadians(113.665D)),
            new Body("mimas", "Мимас", "MOON", "saturn", 250.0D, 30_000L, 0.0196D, 2.0D, 0.028D, 2.6D),
            new Body("enceladus", "Энцелад", "MOON", "saturn", 360.0D, 36_000L, 0.0047D, 2.5D, 0.009D, 0.3D),
            new Body("rhea", "Рея", "MOON", "saturn", 650.0D, 78_000L, 0.001D, 4.5D, 0.002D, 1.2D),
            new Body("titan", "Титан", "MOON", "saturn", 900.0D, 90_000L, 0.0288D, 9.0D, 0.026D, 0.6D, Math.toRadians(168.0D)),
            new Body("iapetus", "Япет", "MOON", "saturn", 1550.0D, 300_000L, 0.0283D, 4.5D, 0.015D, 2.4D),
            new Body("uranus", "Уран", "ICE_GIANT", "sol", 14_300.0D, 1_100_000L, 0.046D, 49.0D, 0.013D, 2.3D, Math.toRadians(74.006D)),
            new Body("miranda", "Миранда", "MOON", "uranus", 330.0D, 34_000L, 0.0013D, 2.4D, 0.074D, 0.7D),
            new Body("ariel", "Ариэль", "MOON", "uranus", 520.0D, 55_000L, 0.0012D, 4.0D, 0.001D, 1.8D),
            new Body("umbriel", "Умбриэль", "MOON", "uranus", 700.0D, 86_000L, 0.0039D, 3.9D, 0.001D, 2.5D),
            new Body("titania", "Титания", "MOON", "uranus", 900.0D, 160_000L, 0.0011D, 5.0D, 0.001D, 0.4D),
            new Body("oberon", "Оберон", "MOON", "uranus", 1200.0D, 230_000L, 0.0014D, 4.7D, 0.001D, 1.4D),
            new Body("neptune", "Нептун", "ICE_GIANT", "sol", 18_000.0D, 1_600_000L, 0.009D, 46.0D, 0.030D, 0.3D, Math.toRadians(131.784D)),
            new Body("triton", "Тритон", "MOON", "neptune", 750.0D, 140_000L, 0.000016D, 4.2D, 0.156D, 0.9D),
            new Body("pluto", "Плутон", "DWARF", "sol", 21_000.0D, 2_300_000L, 0.2488D, 5.0D, 0.170D, 2.8D, Math.toRadians(110.299D)),
            new Body("charon", "Харон", "MOON", "pluto", 65.0D, 12_000L, 0.0002D, 2.5D, 0.0D, 0.2D),
            new Body("eris", "Эрида", "DWARF", "sol", 23_400.0D, 2_600_000L, 0.44D, 4.0D, 0.440D, 1.0D, Math.toRadians(35.95D)),
            new Body("haumea", "Хаумеа", "DWARF", "sol", 20_400.0D, 2_100_000L, 0.19D, 4.5D, 0.280D, 2.0D, Math.toRadians(122.2D)),
            new Body("makemake", "Макемаке", "DWARF", "sol", 20_900.0D, 2_200_000L, 0.16D, 3.8D, 0.290D, 0.6D, Math.toRadians(79.6D))
    );

    public static String[] orbitProfileRows(String bodyId) {
        Body body = BY_ID.getOrDefault(bodyId, BY_ID.get("terra"));
        String parentName = body.parentId() == null
                ? "SYSTEM CENTER" : BY_ID.get(body.parentId()).nameRu().toUpperCase(Locale.ROOT);
        double eccentricity = Math.max(0.0D, Math.min(0.999D, body.eccentricity()));
        double periapsis = body.orbitalRadius() * (1.0D - eccentricity);
        double apoapsis = body.orbitalRadius() * (1.0D + eccentricity);
        double inclinationDegrees = Math.toDegrees(body.inclinationRadians());
        double nodeLongitudeDegrees = Math.toDegrees(body.ascendingNodeLongitudeRadians());
        double periodDays = body.orbitalPeriodTicks() / 24_000.0D;
        return new String[]{
                "-- ORBIT PROFILE --",
                "BODY " + body.nameRu().toUpperCase(Locale.ROOT),
                "PARENT " + parentName,
                String.format(Locale.ROOT, "PERIAP %.0fu", periapsis),
                String.format(Locale.ROOT, "APOAP  %.0fu", apoapsis),
                String.format(Locale.ROOT, "ECCEN %.3f", eccentricity),
                String.format(Locale.ROOT, "INCL %+5.1fdeg", inclinationDegrees),
                String.format(Locale.ROOT, "NODE %5.1fdeg", nodeLongitudeDegrees),
                String.format(Locale.ROOT, "PERIOD %.1fd", periodDays)
        };
    }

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

    /** Global unit normal of a body's catalogued orbital plane. */
    public static Position orbitalPlaneNormal(String bodyId) {
        Body body = BY_ID.get(bodyId);
        if (body == null || body.isStar()) return new Position(0.0D, -1.0D, 0.0D);
        double sinInclination = Math.sin(body.inclinationRadians());
        double cosInclination = Math.cos(body.inclinationRadians());
        double sinNode = Math.sin(body.ascendingNodeLongitudeRadians());
        double cosNode = Math.cos(body.ascendingNodeLongitudeRadians());
        Position localNormal = new Position(
                -sinInclination * sinNode,
                -cosInclination,
                sinInclination * cosNode);
        return body.parentId() == null
                ? localNormal
                : transformByAncestorFrames(body.parentId(), localNormal, 0);
    }

    /**
     * Rotates a vector from a body's local orbital frame into its parent's frame.
     * The +Y axis is opposite the reference plane normal (-Y).
     */
    private static Position rotateByOrbitalFrame(Position vector, Body frameBody) {
        double inclination = frameBody.inclinationRadians();
        double node = frameBody.ascendingNodeLongitudeRadians();
        double y = vector.y() * Math.cos(inclination) + vector.z() * Math.sin(inclination);
        double z = -vector.y() * Math.sin(inclination) + vector.z() * Math.cos(inclination);
        double x = vector.x();
        double cosNode = Math.cos(node);
        double sinNode = Math.sin(node);
        return new Position(
                x * cosNode - z * sinNode,
                y,
                x * sinNode + z * cosNode);
    }

    /** Applies each ancestor's orbital-frame rotation until the solar reference frame. */
    private static Position transformByAncestorFrames(String frameBodyId, Position vector, int depth) {
        if (depth > 8 || frameBodyId == null) return vector;
        Body frameBody = BY_ID.get(frameBodyId);
        if (frameBody == null || frameBody.isStar()) return vector;
        Position transformed = rotateByOrbitalFrame(vector, frameBody);
        return frameBody.parentId() == null
                ? transformed
                : transformByAncestorFrames(frameBody.parentId(), transformed, depth + 1);
    }

    /** Three-dimensional angle between two catalogued orbital-plane normals. */
    public static double orbitalPlaneAngleDegrees(String firstBodyId, String secondBodyId) {
        Position first = orbitalPlaneNormal(firstBodyId);
        Position second = orbitalPlaneNormal(secondBodyId);
        double dot = first.x() * second.x() + first.y() * second.y() + first.z() * second.z();
        double safeDot = Math.max(-1.0D, Math.min(1.0D, dot));
        return Math.toDegrees(Math.acos(safeDot));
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
        // The body's own elements are expressed in its parent's orbital frame.
        Position local = rotateByOrbitalFrame(new Position(x, 0.0D, z), body);
        if (body.parentId() == null) return local;
        Position globalOffset = transformByAncestorFrames(body.parentId(), local, 0);
        return positionAt(body.parentId(), gameTime, depth + 1).add(globalOffset);
    }

    /**
     * Compact 19x5 top-down map for the MFD. The selected body is uppercase;
     * moons and planets are plotted at their current positions relative to Sol.
     */
    public static final int SOLAR_MAP_ZOOM_LEVELS = 5;

    public static int clampSolarMapZoom(int zoomLevel) {
        return Math.max(0, Math.min(SOLAR_MAP_ZOOM_LEVELS - 1, zoomLevel));
    }

    public static String solarMapZoomLabel(int zoomLevel) {
        return "x" + (1 << clampSolarMapZoom(zoomLevel));
    }

    /**
     * Surface maps are pinned to the epoch used to generate voxel terrain.
     * Deep-space maps follow the live moving ephemeris.
     */
    public static long mapTime(boolean epochValid, long epochGameTime,
                               long currentGameTime, boolean inertialFrame) {
        return inertialFrame || !epochValid ? currentGameTime : epochGameTime;
    }

    public static String[] orbitalMapRows(String selectedBodyId, long gameTime) {
        return orbitalMapRows(selectedBodyId, gameTime, null, 0);
    }

    public static String[] orbitalMapRows(String selectedBodyId, long gameTime, Position craftPosition) {
        return orbitalMapRows(selectedBodyId, gameTime, craftPosition, 0);
    }

    /**
     * Draws a compact MFD map. Zoom 0 shows the whole system around Sol;
     * higher levels centre the map on the selected body to reveal its local
     * neighbourhood and moons without changing the navigation ephemeris.
     */
    public static String[] orbitalMapRows(
            String selectedBodyId, long gameTime, Position craftPosition, int requestedZoomLevel) {
        final int width = 19;
        final int height = 5;
        final int centreX = width / 2;
        final int centreZ = height / 2;
        final int zoomLevel = clampSolarMapZoom(requestedZoomLevel);
        final double mapRadius = 23_000.0D / (1 << zoomLevel);
        Body selected = BY_ID.getOrDefault(selectedBodyId, BY_ID.get("terra"));
        Position focus = zoomLevel == 0
                ? new Position(0.0D, 0.0D, 0.0D)
                : positionAt(selected.id(), gameTime);

        char[][] grid = new char[height][width];
        for (int row = 0; row < height; row++) {
            java.util.Arrays.fill(grid[row], '.');
        }
        grid[centreZ][centreX] = zoomLevel == 0
                ? '*' : Character.toUpperCase(mapSymbol(selected.id()));

        if (zoomLevel > 0) {
            Position sun = positionAt("sol", gameTime);
            double sunX = sun.x() - focus.x();
            double sunZ = sun.z() - focus.z();
            if (Math.abs(sunX) <= mapRadius && Math.abs(sunZ) <= mapRadius) {
                int x = centreX + (int) Math.round(sunX / mapRadius * (centreX - 1));
                int z = centreZ + (int) Math.round(sunZ / mapRadius * centreZ);
                if (grid[z][x] == '.') grid[z][x] = '*';
            }
        }

        for (Body body : NAVIGABLE) {
            Position position = positionAt(body.id(), gameTime);
            double relativeX = position.x() - focus.x();
            double relativeZ = position.z() - focus.z();
            if (Math.abs(relativeX) > mapRadius || Math.abs(relativeZ) > mapRadius) continue;

            int x = centreX + (int) Math.round(relativeX / mapRadius * (centreX - 1));
            int z = centreZ + (int) Math.round(relativeZ / mapRadius * centreZ);
            char marker = mapSymbol(body.id());
            if (body.id().equals(selected.id())) marker = Character.toUpperCase(marker);
            if (grid[z][x] == '.' || body.id().equals(selected.id())) {
                grid[z][x] = marker;
            }
        }

        boolean craftVisible = false;
        if (craftPosition != null && craftPosition.isFinite()) {
            double relativeX = craftPosition.x() - focus.x();
            double relativeZ = craftPosition.z() - focus.z();
            if (Math.abs(relativeX) <= mapRadius && Math.abs(relativeZ) <= mapRadius) {
                int craftX = centreX + (int) Math.round(relativeX / mapRadius * (centreX - 1));
                int craftZ = centreZ + (int) Math.round(relativeZ / mapRadius * centreZ);
                grid[craftZ][craftX] = '@';
                craftVisible = true;
            }
        }

        String[] rows = new String[8];
        rows[0] = zoomLevel == 0 ? "-- SOLAR MAP --"
                : "-- SOLAR MAP " + solarMapZoomLabel(zoomLevel) + " --";
        for (int row = 0; row < height; row++) {
            rows[row + 1] = "|" + new String(grid[row]) + "|";
        }
        rows[6] = "TARGET " + selected.nameRu().toUpperCase(Locale.ROOT);
        rows[7] = craftPosition == null ? "SHIP NO LINK"
                : craftVisible ? "@ SHIP / SHIFT ZOOM" : "SHIP OFF MAP";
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
            case "ceres" -> 'c';
            case "vesta" -> 'w';
            case "jupiter" -> 'j';
            case "io" -> 'o';
            case "europa" -> 'e';
            case "ganymede" -> 'g';
            case "callisto" -> 'k';
            case "saturn" -> 's';
            case "mimas" -> 'x';
            case "enceladus" -> 'q';
            case "rhea" -> 'r';
            case "titan" -> 'h';
            case "iapetus" -> 'b';
            case "uranus" -> 'u';
            case "miranda" -> 'y';
            case "ariel" -> 'z';
            case "umbriel" -> 'U';
            case "titania" -> 'A';
            case "oberon" -> 'B';
            case "neptune" -> 'n';
            case "triton" -> 'D';
            case "pluto" -> 'p';
            case "charon" -> 'C';
            case "eris" -> 'E';
            case "haumea" -> 'H';
            case "makemake" -> 'K';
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
