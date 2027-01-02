package dev.tigykalash.createorbital.space;

/**
 * Deterministic game-scale weather cycles for atmospheric planetary surfaces.
 * These values are gameplay effects, not real-world meteorological predictions.
 */
public final class PlanetaryWeatherSimulation {
    public enum Type {
        VACUUM,
        CLEAR,
        CLOUDY,
        RAIN,
        SNOW,
        DUST_HAZE,
        DUST_STORM,
        ACID_STORM,
        METHANE_HAZE,
        METHANE_RAIN,
        HEAT_GALE,
        HIGH_WIND
    }

    public record State(
            Type type,
            String nameRu,
            double windSpeed,
            double visibility,
            double temperatureOffsetC,
            double intensity
    ) {
        public State {
            if (type == null) type = Type.CLEAR;
            if (nameRu == null || nameRu.isBlank()) nameRu = "Ясно";
            windSpeed = finiteClamp(windSpeed, 0.0D, 250.0D, 0.0D);
            visibility = finiteClamp(visibility, 0.02D, 1.0D, 1.0D);
            temperatureOffsetC = finiteClamp(temperatureOffsetC, -100.0D, 100.0D, 0.0D);
            intensity = finiteClamp(intensity, 0.0D, 1.0D, 0.0D);
        }

        private static double finiteClamp(double value, double min, double max, double fallback) {
            if (!Double.isFinite(value)) return fallback;
            return Math.max(min, Math.min(max, value));
        }
    }

    private static final long WEATHER_PERIOD_TICKS = 24_000L;

    private PlanetaryWeatherSimulation() { }

    public static State at(String bodyId, PlanetaryBiomeSimulation.Biome biome,
                           double localX, double localZ, long gameTime) {
        if (bodyId == null || bodyId.isBlank()) return vacuum();
        CelestialEnvironmentSimulation.Profile profile = CelestialEnvironmentSimulation.profile(bodyId);
        if (profile.surfacePressureKpa() < 0.01D) return vacuum();

        long cellX = Double.isFinite(localX) ? (long) Math.floor(localX / 32.0D) : 0L;
        long cellZ = Double.isFinite(localZ) ? (long) Math.floor(localZ / 32.0D) : 0L;
        long seed = bodyId.hashCode() * 31L + cellX * 73_856_093L + cellZ * 19_349_663L;
        long offset = Math.floorMod(seed, WEATHER_PERIOD_TICKS);
        double phase = Math.floorMod(gameTime + offset, WEATHER_PERIOD_TICKS)
                / (double) WEATHER_PERIOD_TICKS;
        double signal = 0.5D + 0.5D * Math.sin(phase * Math.PI * 2.0D);
        PlanetaryBiomeSimulation.Kind kind = biome == null
                ? PlanetaryBiomeSimulation.Kind.REGOLITH : biome.kind();

        return switch (bodyId) {
            case "terra" -> {
                if (kind == PlanetaryBiomeSimulation.Kind.TERRA_POLAR && signal > 0.45D) {
                    yield state(Type.SNOW, "Снегопад", 5.0D + signal * 8.0D,
                            0.55D, -8.0D, signal);
                }
                if (signal > 0.91D) yield state(Type.RAIN, "Ливень", 9.0D + signal * 8.0D,
                        0.45D, -5.0D, signal);
                if (signal > 0.67D) yield state(Type.CLOUDY, "Облачно", 3.0D + signal * 4.0D,
                        0.82D, -2.0D, signal);
                yield state(Type.CLEAR, "Ясно", 1.0D + signal * 3.0D, 1.0D, 0.0D, signal);
            }
            case "mars" -> {
                if (signal > 0.78D) yield state(Type.DUST_STORM, "Пылевая буря",
                        12.0D + signal * 22.0D, 0.18D, 6.0D, signal);
                if (signal > 0.48D) yield state(Type.DUST_HAZE, "Пылевая взвесь",
                        5.0D + signal * 12.0D, 0.62D, 2.0D, signal);
                yield state(Type.CLEAR, "Разреженная атмосфера", 1.0D + signal * 4.0D,
                        0.95D, 0.0D, signal);
            }
            case "venus" -> signal > 0.56D
                    ? state(Type.ACID_STORM, "Кислотный шторм", 30.0D + signal * 40.0D,
                            0.12D, 18.0D, signal)
                    : state(Type.HEAT_GALE, "Перегретый ветер", 18.0D + signal * 24.0D,
                            0.48D, 12.0D, signal);
            case "titan" -> signal > 0.82D
                    ? state(Type.METHANE_RAIN, "Метановый дождь", 4.0D + signal * 9.0D,
                            0.35D, -10.0D, signal)
                    : state(Type.METHANE_HAZE, "Метановая дымка", 2.0D + signal * 6.0D,
                            0.62D, -4.0D, signal);
            case "jupiter", "saturn", "uranus", "neptune" -> state(Type.HIGH_WIND,
                    "Сильные ветра", 90.0D + signal * 120.0D, 0.30D, 0.0D, signal);
            default -> state(signal > 0.72D ? Type.HIGH_WIND : Type.CLOUDY,
                    signal > 0.72D ? "Порывистый ветер" : "Дымка",
                    4.0D + signal * 8.0D, signal > 0.72D ? 0.7D : 0.85D, 0.0D, signal);
        };
    }

    public static State vacuum() {
        return state(Type.VACUUM, "Вакуум", 0.0D, 1.0D, 0.0D, 0.0D);
    }

    private static State state(Type type, String name, double wind, double visibility,
                               double temperatureOffset, double intensity) {
        return new State(type, name, wind, visibility, temperatureOffset, intensity);
    }
}
