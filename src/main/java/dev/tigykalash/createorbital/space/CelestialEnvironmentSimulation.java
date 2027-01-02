package dev.tigykalash.createorbital.space;

import java.util.Locale;

/**
 * Game-scaled planetary environment profiles used by the cockpit instruments.
 * The values are gameplay tuning, not real-world environmental guidance.
 */
public final class CelestialEnvironmentSimulation {
    public record Profile(
            double surfaceGravityG,
            double surfaceTemperatureC,
            double surfacePressureKpa,
            double scaleHeight,
            double temperatureLapseCPerUnit,
            String atmosphere,
            boolean breathable
    ) {
        public Profile {
            surfaceGravityG = finiteClamp(surfaceGravityG, 0.0D, 10.0D, 0.0D);
            surfaceTemperatureC = finiteClamp(surfaceTemperatureC, -300.0D, 1000.0D, 0.0D);
            surfacePressureKpa = finiteClamp(surfacePressureKpa, 0.0D, 100_000.0D, 0.0D);
            scaleHeight = finiteClamp(scaleHeight, 1.0D, 10_000.0D, 1.0D);
            temperatureLapseCPerUnit = finiteClamp(temperatureLapseCPerUnit, 0.0D, 10.0D, 0.0D);
            atmosphere = atmosphere == null ? "UNKNOWN" : atmosphere;
        }
    }

    public record Conditions(
            double altitude,
            double gravityG,
            double temperatureC,
            double pressureKpa,
            String atmosphere,
            boolean breathable,
            String classification
    ) {
        public String pressureLabel() {
            return String.format(Locale.ROOT, "%.2f kPa", pressureKpa);
        }
    }

    private CelestialEnvironmentSimulation() {
    }

    public static Profile profile(String bodyId) {
        return switch (bodyId == null ? "" : bodyId) {
            case "mercury" -> new Profile(0.38D, 167.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "venus" -> new Profile(0.90D, 464.0D, 9_200.0D, 75.0D, 0.22D, "CO2 / SO2", false);
            case "terra" -> new Profile(1.00D, 15.0D, 101.3D, 16.0D, 0.08D, "N2 / O2", true);
            case "luna" -> new Profile(0.165D, -20.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "mars" -> new Profile(0.38D, -63.0D, 0.64D, 30.0D, 0.05D, "CO2", false);
            case "phobos" -> new Profile(0.0006D, -40.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "deimos" -> new Profile(0.0003D, -40.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "ceres" -> new Profile(0.029D, -105.0D, 0.0001D, 10.0D, 0.01D, "TRACE EXOSPHERE", false);
            case "vesta" -> new Profile(0.025D, -110.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "jupiter" -> new Profile(2.53D, -110.0D, 100.0D, 150.0D, 0.03D, "H2 / He", false);
            case "io" -> new Profile(0.183D, -130.0D, 0.0001D, 5.0D, 0.01D, "SO2 TRACE", false);
            case "europa" -> new Profile(0.134D, -160.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "ganymede" -> new Profile(0.146D, -160.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "callisto" -> new Profile(0.126D, -139.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "saturn" -> new Profile(1.06D, -140.0D, 100.0D, 180.0D, 0.03D, "H2 / He", false);
            case "mimas" -> new Profile(0.006D, -200.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "enceladus" -> new Profile(0.011D, -198.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "rhea" -> new Profile(0.026D, -174.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "titan" -> new Profile(0.138D, -179.0D, 146.7D, 95.0D, 0.04D, "N2 / CH4", false);
            case "iapetus" -> new Profile(0.022D, -150.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "uranus" -> new Profile(0.89D, -195.0D, 100.0D, 125.0D, 0.03D, "H2 / He", false);
            case "miranda" -> new Profile(0.008D, -187.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "ariel" -> new Profile(0.027D, -190.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "umbriel" -> new Profile(0.023D, -190.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "titania" -> new Profile(0.037D, -200.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "oberon" -> new Profile(0.035D, -200.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "neptune" -> new Profile(1.14D, -200.0D, 100.0D, 130.0D, 0.03D, "H2 / He", false);
            case "triton" -> new Profile(0.079D, -235.0D, 0.0014D, 10.0D, 0.01D, "N2 TRACE", false);
            case "pluto" -> new Profile(0.063D, -225.0D, 0.0001D, 12.0D, 0.02D, "N2 / CH4", false);
            case "charon" -> new Profile(0.028D, -220.0D, 0.0D, 1.0D, 0.0D, "VACUUM", false);
            case "eris" -> new Profile(0.08D, -230.0D, 0.0001D, 10.0D, 0.01D, "N2 TRACE", false);
            case "haumea" -> new Profile(0.40D, -240.0D, 0.0001D, 10.0D, 0.01D, "TRACE EXOSPHERE", false);
            case "makemake" -> new Profile(0.05D, -240.0D, 0.0001D, 10.0D, 0.01D, "TRACE EXOSPHERE", false);
            default -> new Profile(1.00D, 15.0D, 101.3D, 110.0D, 0.08D, "N2 / O2", true);
        };
    }

    /**
     * Atmospheric density relative to Terra sea-level density at a given game-scale altitude.
     * This shared value feeds drag and thermal re-entry calculations.
     */
    /**
     * Game-scale altitude at which the atmosphere reaches the renderer's 0.01 kPa
     * vacuum threshold. Flight qualification, map labels, and sky fading share this boundary.
     */
    public static double fullSpaceTransitionAltitude(String bodyId) {
        Profile profile = profile(bodyId);
        if (profile.surfacePressureKpa() <= 0.01D) return 0.0D;
        double altitude = profile.scaleHeight()
                * Math.log(profile.surfacePressureKpa() / 0.01D);
        return finiteClamp(altitude, 0.0D, 100_000.0D, 0.0D);
    }

    public static double pressureKpaAt(String bodyId, double altitude) {
        Profile profile = profile(bodyId);
        if (profile.surfacePressureKpa() <= 0.0D) return 0.0D;
        double safeAltitude = finiteClamp(altitude, 0.0D, 100_000.0D, 0.0D);
        return finiteClamp(profile.surfacePressureKpa()
                * Math.exp(-safeAltitude / profile.scaleHeight()), 0.0D, 100_000.0D, 0.0D);
    }

    public static double temperatureCAt(String bodyId, double altitude) {
        Profile profile = profile(bodyId);
        double safeAltitude = finiteClamp(altitude, 0.0D, 100_000.0D, 0.0D);
        return Math.max(-270.0D,
                profile.surfaceTemperatureC() - safeAltitude * profile.temperatureLapseCPerUnit());
    }

    /** Mass density relative to Terra sea-level density, with a temperature correction. */
    public static double densityRatioAt(String bodyId, double altitude) {
        double pressure = pressureKpaAt(bodyId, altitude);
        if (pressure <= 0.0D) return 0.0D;
        // Compare every body with Terra sea-level density, not with its own surface baseline.
        double referenceTemperatureK = 288.15D;
        double localTemperatureK = Math.max(60.0D, temperatureCAt(bodyId, altitude) + 273.15D);
        double pressureRatio = pressure / 101.3D;
        double temperatureCorrection = referenceTemperatureK / localTemperatureK;
        return finiteClamp(pressureRatio * temperatureCorrection, 0.0D, 1_000.0D, 0.0D);
    }

    public static Conditions conditionsAt(String bodyId, double altitude) {
        Profile profile = profile(bodyId);
        double safeAltitude = finiteClamp(altitude, 0.0D, 100_000.0D, 0.0D);
        double pressure = pressureKpaAt(bodyId, safeAltitude);
        double bodyRadius = CelestialSystem.findBody(bodyId)
                .map(CelestialSystem.Body::physicalRadius).orElse(16.0D);
        double gravityRadius = Math.max(8.0D, bodyRadius * 4.0D);
        double gravity = profile.surfaceGravityG()
                / Math.pow(1.0D + safeAltitude / gravityRadius, 2.0D);
        double temperature = temperatureCAt(bodyId, safeAltitude);

        String classification;
        if (pressure < 0.01D) {
            classification = "VACUUM";
        } else if (profile.breathable() && pressure >= 70.0D && pressure <= 130.0D) {
            classification = "BREATHABLE";
        } else if (pressure >= 500.0D) {
            classification = "HIGH PRESSURE";
        } else {
            classification = "UNSAFE AIR";
        }
        return new Conditions(safeAltitude, gravity, temperature, pressure,
                profile.atmosphere(), profile.breathable() && pressure >= 70.0D, classification);
    }

    public static Conditions deepSpace() {
        return new Conditions(0.0D, 0.0D, -270.0D, 0.0D,
                "VACUUM", false, "DEEP SPACE");
    }

    private static double finiteClamp(double value, double min, double max, double fallback) {
        if (!Double.isFinite(value)) return fallback;
        return Math.max(min, Math.min(max, value));
    }
}
