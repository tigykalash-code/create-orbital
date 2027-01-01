package dev.tigykalash.createorbital.space;

/** Validation rules for laboratory analysis of collected planetary samples. */
public final class PlanetaryAnalysisSimulation {
    private PlanetaryAnalysisSimulation() {
    }

    public static boolean isValidSample(String bodyId, String landmarkId) {
        if (bodyId == null || bodyId.isBlank() || landmarkId == null || landmarkId.isBlank()) return false;
        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null || body.isStar() || !body.isLandable() || body.id().equals("terra")) return false;
        int radius = PlanetVisualScale.radiusFor(body.id(), body.physicalRadius());
        return PlanetarySurfaceFeatureSimulation.findLandmark(bodyId, landmarkId, radius).isPresent();
    }

    public static String sampleKey(String bodyId, String landmarkId) {
        return isValidSample(bodyId, landmarkId) ? bodyId + "/" + landmarkId : "";
    }
}
