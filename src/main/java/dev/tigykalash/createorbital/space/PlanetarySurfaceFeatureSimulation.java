package dev.tigykalash.createorbital.space;

import java.util.ArrayList;
import java.util.List;

/** Deterministic, Minecraft-scaled geological surface features. */
public final class PlanetarySurfaceFeatureSimulation {
    public record Crater(
            double normalX,
            double normalY,
            double normalZ,
            double angularRadius,
            int depth
    ) {
        public Crater {
            double length = Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
            if (!Double.isFinite(length) || length < 1.0E-9D) {
                normalX = 0.0D;
                normalY = 1.0D;
                normalZ = 0.0D;
            } else {
                normalX /= length;
                normalY /= length;
                normalZ /= length;
            }
            angularRadius = Double.isFinite(angularRadius)
                    ? Math.max(0.08D, Math.min(1.1D, angularRadius)) : 0.3D;
            depth = Math.max(1, Math.min(5, depth));
        }
    }

    private PlanetarySurfaceFeatureSimulation() {
    }

    public static List<Crater> cratersFor(String bodyId, int visualRadius) {
        if (!isCrateredBody(bodyId) || visualRadius < 6) return List.of();
        int count = Math.max(2, Math.min(5, visualRadius / 4));
        int depth = Math.max(1, Math.min(4, visualRadius / 7));
        long seed = bodyId.hashCode() * 0x9E3779B97F4A7C15L;
        double baseAngle = ((seed >>> 16) & 0xFFFFL) / 65535.0D * Math.PI * 2.0D;
        List<Crater> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double azimuth = baseAngle + i * 2.399963229728653D;
            double elevation = -0.42D + (count == 1 ? 0.0D : i * 0.84D / (count - 1));
            double horizontal = Math.cos(elevation);
            double angularRadius = 0.24D + (i % 3) * 0.07D;
            int craterDepth = Math.max(1, depth - (i % 2));
            result.add(new Crater(
                    Math.cos(azimuth) * horizontal,
                    Math.sin(elevation),
                    Math.sin(azimuth) * horizontal,
                    angularRadius,
                    craterDepth
            ));
        }
        return List.copyOf(result);
    }


    public enum LandmarkType {
        SURVEY_BEACON,
        PROBE,
        OUTPOST,
        ICE_GEYSER,
        VOLCANIC_VENT,
        RELAY
    }

    public record Landmark(
            String id,
            String nameRu,
            LandmarkType type,
            double normalX,
            double normalY,
            double normalZ
    ) {
        public Landmark {
            if (id == null || id.isBlank()) id = "unknown";
            if (nameRu == null || nameRu.isBlank()) nameRu = "Неизвестный объект";
            if (type == null) type = LandmarkType.SURVEY_BEACON;
            double length = Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ);
            if (!Double.isFinite(length) || length < 1.0E-9D) {
                normalX = 0.0D;
                normalY = 1.0D;
                normalZ = 0.0D;
            } else {
                normalX /= length;
                normalY /= length;
                normalZ /= length;
            }
        }
    }

    public record LandmarkSite(
            Landmark landmark,
            double x,
            double y,
            double z,
            double distance
    ) {
    }

    public static List<Landmark> landmarksFor(String bodyId, int visualRadius) {
        if (bodyId == null || visualRadius < 6) return List.of();
        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null || body.isStar() || !body.isLandable() || body.id().equals("terra")) {
            return List.of();
        }

        String[] ids;
        String[] names;
        LandmarkType firstType;
        LandmarkType secondType;
        switch (bodyId) {
            case "luna" -> {
                ids = new String[]{"old_lander", "laser_array"};
                names = new String[]{"Старый посадочный модуль", "Лазерный геодезический массив"};
                firstType = LandmarkType.PROBE;
                secondType = LandmarkType.RELAY;
            }
            case "mars" -> {
                ids = new String[]{"rover_station", "olympus_relay"};
                names = new String[]{"Марсианская исследовательская станция", "Ретранслятор Олимп"};
                firstType = LandmarkType.OUTPOST;
                secondType = LandmarkType.SURVEY_BEACON;
            }
            case "europa", "enceladus" -> {
                ids = new String[]{"ice_fissure", "subsurface_array"};
                names = new String[]{"Ледяной разлом", "Подлёдный исследовательский маяк"};
                firstType = LandmarkType.ICE_GEYSER;
                secondType = LandmarkType.RELAY;
            }
            case "io" -> {
                ids = new String[]{"sulfur_vent", "lava_probe"};
                names = new String[]{"Серный вулканический источник", "Зонд вулканической активности"};
                firstType = LandmarkType.VOLCANIC_VENT;
                secondType = LandmarkType.PROBE;
            }
            case "titan" -> {
                ids = new String[]{"haze_station", "methane_marker"};
                names = new String[]{"Атмосферная станция Титана", "Маркер метанового моря"};
                firstType = LandmarkType.OUTPOST;
                secondType = LandmarkType.SURVEY_BEACON;
            }
            case "phobos", "deimos" -> {
                ids = new String[]{"relay_cache"};
                names = new String[]{"Автоматический ретранслятор"};
                firstType = LandmarkType.RELAY;
                secondType = LandmarkType.RELAY;
            }
            default -> {
                ids = new String[]{"geology_probe", "surface_beacon"};
                names = new String[]{"Автоматический геологический зонд", "Геодезический маяк"};
                firstType = LandmarkType.PROBE;
                secondType = LandmarkType.SURVEY_BEACON;
            }
        }

        long seed = bodyId.hashCode() * 0x9E3779B97F4A7C15L;
        double baseAzimuth = ((seed >>> 16) & 0xFFFFL) / 65535.0D * Math.PI * 2.0D;
        List<Landmark> landmarks = new ArrayList<>(ids.length);
        for (int i = 0; i < ids.length; i++) {
            double azimuth = baseAzimuth + i * 2.399963229728653D;
            // Keep POIs near the top cap so the vanilla gravity vector still lets players walk to them.
            double elevation = i == 0 ? 1.20D : 1.08D;
            double horizontal = Math.cos(elevation);
            landmarks.add(new Landmark(
                    ids[i], names[i], i == 0 ? firstType : secondType,
                    Math.cos(azimuth) * horizontal,
                    Math.sin(elevation),
                    Math.sin(azimuth) * horizontal
            ));
        }
        return List.copyOf(landmarks);
    }

    public static List<LandmarkSite> landmarkSites(
            String bodyId, double centerX, double centerY, double centerZ, int visualRadius) {
        if (!Double.isFinite(centerX) || !Double.isFinite(centerY) || !Double.isFinite(centerZ)) {
            return List.of();
        }
        List<LandmarkSite> sites = new ArrayList<>();
        for (Landmark landmark : landmarksFor(bodyId, visualRadius)) {
            double x = centerX + Math.rint(landmark.normalX() * visualRadius);
            double y = centerY + Math.rint(landmark.normalY() * visualRadius);
            double z = centerZ + Math.rint(landmark.normalZ() * visualRadius);
            sites.add(new LandmarkSite(landmark, x, y, z, 0.0D));
        }
        return List.copyOf(sites);
    }

    public static java.util.Optional<LandmarkSite> nearestLandmark(
            String bodyId, double centerX, double centerY, double centerZ, int visualRadius,
            double playerX, double playerY, double playerZ, double maximumDistance) {
        if (!Double.isFinite(playerX) || !Double.isFinite(playerY) || !Double.isFinite(playerZ)
                || !Double.isFinite(maximumDistance) || maximumDistance < 0.0D) {
            return java.util.Optional.empty();
        }
        LandmarkSite best = null;
        double bestDistance = maximumDistance;
        for (LandmarkSite site : landmarkSites(bodyId, centerX, centerY, centerZ, visualRadius)) {
            double dx = site.x() - playerX;
            double dy = site.y() - playerY;
            double dz = site.z() - playerZ;
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = new LandmarkSite(site.landmark(), site.x(), site.y(), site.z(), distance);
            }
        }
        return java.util.Optional.ofNullable(best);
    }

    public static java.util.Optional<Landmark> findLandmark(String bodyId, String landmarkId, int visualRadius) {
        if (landmarkId == null) return java.util.Optional.empty();
        return landmarksFor(bodyId, visualRadius).stream()
                .filter(landmark -> landmark.id().equals(landmarkId))
                .findFirst();
    }

    /**
     * Coherent deterministic 0..3 terrain zones. Low-frequency waves create
     * connected geological patches instead of per-block random speckling.
     */
    public static int surfaceVariant(String bodyId, int x, int y, int z) {
        if (bodyId == null) return 0;
        int seed = bodyId.hashCode();
        double phaseX = (seed & 0xFFFF) * 0.0001D;
        double phaseY = ((seed >>> 8) & 0xFFFF) * 0.0001D;
        double phaseZ = ((seed >>> 16) & 0xFFFF) * 0.0001D;
        double px = x * 0.19D + phaseX;
        double py = y * 0.19D + phaseY;
        double pz = z * 0.19D + phaseZ;
        double field = 0.5D
                + 0.23D * Math.sin(px + pz * 0.21D)
                + 0.18D * Math.cos(pz - py * 0.16D)
                + 0.11D * Math.sin((px - py) * 0.6D + pz * 0.3D);
        field = Math.max(0.0D, Math.min(0.999999D, field));
        return Math.min(3, (int) Math.floor(field * 4.0D));
    }

    public static boolean isCrateredBody(String bodyId) {
        if (bodyId == null) return false;
        return switch (bodyId) {
            case "mercury", "luna", "mars", "phobos", "deimos", "ceres", "vesta",
                    "io", "europa", "ganymede", "callisto", "mimas", "enceladus",
                    "rhea", "iapetus", "miranda", "ariel", "umbriel", "titania",
                    "oberon", "triton", "pluto", "charon", "eris", "haumea", "makemake" -> true;
            default -> false;
        };
    }

    /** Returns the new surface radius at a given angular distance from a crater centre. */
    public static double craterSurfaceRadius(double bodyRadius, Crater crater, double angle) {
        if (!Double.isFinite(bodyRadius) || bodyRadius <= 0.0D || crater == null
                || !Double.isFinite(angle) || angle < 0.0D) {
            return Math.max(0.0D, Double.isFinite(bodyRadius) ? bodyRadius : 0.0D);
        }
        if (angle >= crater.angularRadius()) return bodyRadius;
        double normalized = angle / crater.angularRadius();
        double bowl = 1.0D - normalized * normalized;
        return Math.max(1.0D, bodyRadius - crater.depth() * bowl);
    }
}
