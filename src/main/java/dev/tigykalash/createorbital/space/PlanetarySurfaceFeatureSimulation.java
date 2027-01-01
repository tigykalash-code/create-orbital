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
