package dev.tigykalash.createorbital.space;

/**
 * Deterministic surface-region classification for generated solid worlds.
 * Regions are evaluated from a point on the spherical surface, so every player
 * and every scan receives the same biome at the same coordinates.
 */
public final class PlanetaryBiomeSimulation {
    public enum Kind {
        TERRA_GRASSLAND,
        TERRA_HIGHLANDS,
        TERRA_WETLANDS,
        TERRA_POLAR,
        MARS_DUNES,
        MARS_IRON_RIDGES,
        MARS_BASALT_PLAINS,
        MARS_POLAR,
        LUNAR_HIGHLANDS,
        LUNAR_MARIA,
        VENUS_VOLCANIC_PLATEAU,
        VENUS_SULFUR_BASIN,
        IO_LAVA_FIELDS,
        IO_SULFUR_FIELDS,
        TITAN_ORGANIC_DUNES,
        TITAN_METHANE_PLAINS,
        TITAN_POLAR,
        ICE_FRACTURES,
        ICE_PLAINS,
        MERCURY_SCORCHED_PLAINS,
        MERCURY_CRATER_FIELDS,
        REGOLITH,
        GAS_CLOUDS
    }

    public record Biome(Kind kind, String nameRu, double temperatureOffsetC, int materialVariant) {
        public Biome {
            if (kind == null) kind = Kind.REGOLITH;
            if (nameRu == null || nameRu.isBlank()) nameRu = "Реголит";
            if (!Double.isFinite(temperatureOffsetC)) temperatureOffsetC = 0.0D;
            temperatureOffsetC = Math.max(-120.0D, Math.min(120.0D, temperatureOffsetC));
            materialVariant = Math.max(0, Math.min(3, materialVariant));
        }
    }

    private PlanetaryBiomeSimulation() { }

    public static Biome at(String bodyId, double x, double y, double z, double radius) {
        if (bodyId == null || bodyId.isBlank() || !Double.isFinite(x)
                || !Double.isFinite(y) || !Double.isFinite(z)
                || !Double.isFinite(radius) || radius <= 0.0D) {
            return biome(Kind.REGOLITH, "Реголит", 0.0D, 0);
        }
        double length = Math.sqrt(x * x + y * y + z * z);
        if (!Double.isFinite(length) || length < 1.0E-8D) {
            return biome(Kind.REGOLITH, "Реголит", 0.0D, 0);
        }
        double nx = x / length;
        double ny = y / length;
        double nz = z / length;
        double latitude = Math.abs(ny);
        double field = regionField(bodyId, nx, ny, nz);
        int variant = Math.max(0, Math.min(3, (int) Math.floor((field + 1.0D) * 2.0D)));

        return switch (bodyId) {
            case "terra" -> {
                if (latitude > 0.78D) yield biome(Kind.TERRA_POLAR, "Полярные льды", -32.0D, variant);
                if (field > 0.34D) yield biome(Kind.TERRA_HIGHLANDS, "Умеренные нагорья", 5.0D, variant);
                if (field < -0.30D) yield biome(Kind.TERRA_WETLANDS, "Влажные низины", 3.0D, variant);
                yield biome(Kind.TERRA_GRASSLAND, "Умеренные равнины", 0.0D, variant);
            }
            case "mars" -> {
                if (latitude > 0.73D) yield biome(Kind.MARS_POLAR, "Полярная шапка", -38.0D, variant);
                if (field > 0.30D) yield biome(Kind.MARS_DUNES, "Красные песчаные дюны", 8.0D, variant);
                if (field < -0.28D) yield biome(Kind.MARS_IRON_RIDGES, "Железистые гряды", 2.0D, variant);
                yield biome(Kind.MARS_BASALT_PLAINS, "Базальтовые равнины", -4.0D, variant);
            }
            case "luna" -> field > 0.12D
                    ? biome(Kind.LUNAR_MARIA, "Лунные моря", -2.0D, variant)
                    : biome(Kind.LUNAR_HIGHLANDS, "Кратерные нагорья", -12.0D, variant);
            case "venus" -> field > 0.18D
                    ? biome(Kind.VENUS_VOLCANIC_PLATEAU, "Вулканические плато", 42.0D, variant)
                    : biome(Kind.VENUS_SULFUR_BASIN, "Серные низины", 28.0D, variant);
            case "io" -> field > 0.16D
                    ? biome(Kind.IO_LAVA_FIELDS, "Лавовые поля", 80.0D, variant)
                    : biome(Kind.IO_SULFUR_FIELDS, "Серные равнины", 35.0D, variant);
            case "titan" -> {
                if (latitude > 0.72D) yield biome(Kind.TITAN_POLAR, "Полярные метановые льды", -18.0D, variant);
                if (field > 0.22D) yield biome(Kind.TITAN_ORGANIC_DUNES, "Органические дюны", 6.0D, variant);
                yield biome(Kind.TITAN_METHANE_PLAINS, "Метановые равнины", -4.0D, variant);
            }
            case "europa", "ganymede", "callisto", "enceladus", "triton" -> field > 0.16D
                    ? biome(Kind.ICE_FRACTURES, "Ледяные разломы", -10.0D, variant)
                    : biome(Kind.ICE_PLAINS, "Ледяные равнины", -24.0D, variant);
            case "mercury" -> field > 0.25D
                    ? biome(Kind.MERCURY_CRATER_FIELDS, "Кратерные поля", 18.0D, variant)
                    : biome(Kind.MERCURY_SCORCHED_PLAINS, "Выжженные равнины", 45.0D, variant);
            case "jupiter", "saturn", "uranus", "neptune" ->
                    biome(Kind.GAS_CLOUDS, "Облачные пояса", 0.0D, variant);
            default -> biome(Kind.REGOLITH, "Каменистый реголит", 0.0D, variant);
        };
    }

    private static double regionField(String bodyId, double x, double y, double z) {
        double seed = Math.floorMod(bodyId.hashCode(), 10_000) * 0.0017D;
        double broad = Math.sin(x * 5.1D + seed)
                + Math.cos(z * 4.7D - seed * 0.8D)
                + Math.sin((x + y + z) * 3.4D + seed * 1.3D);
        double detail = Math.sin((x - z) * 10.2D + seed * 0.3D) * 0.18D;
        return Math.max(-1.0D, Math.min(1.0D, broad / 3.0D + detail));
    }

    private static Biome biome(Kind kind, String name, double temperature, int variant) {
        return new Biome(kind, name, temperature, variant);
    }
}
