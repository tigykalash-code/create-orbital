package dev.tigykalash.createorbital.space;

/** Pure game-scale radii for Minecraft block-built planets. */
public final class PlanetVisualScale {
    private PlanetVisualScale() {
    }

    public static int radiusFor(String bodyId, double physicalRadius) {
        return switch (bodyId == null ? "" : bodyId) {
            case "mercury" -> 10;
            case "venus" -> 14;
            case "mars" -> 12;
            case "jupiter" -> 20;
            case "saturn" -> 18;
            case "uranus", "neptune" -> 16;
            case "pluto", "eris", "haumea", "makemake" -> 8;
            case "ceres" -> 7;
            case "vesta" -> 6;
            case "terra" -> 16;
            default -> Math.max(6, Math.min(8,
                    Double.isFinite(physicalRadius) ? (int) Math.round(physicalRadius) : 6));
        };
    }
}
