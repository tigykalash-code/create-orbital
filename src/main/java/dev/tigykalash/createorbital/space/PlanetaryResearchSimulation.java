package dev.tigykalash.createorbital.space;

/** Rules for which celestial bodies can be surveyed from a landing site. */
public final class PlanetaryResearchSimulation {
    private PlanetaryResearchSimulation() {
    }

    public static boolean isSurveyable(String bodyId) {
        if (bodyId == null || bodyId.isBlank()) return false;
        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElse(null);
        return body != null && !body.isStar() && body.isLandable() && !body.id().equals("terra");
    }

    public static int surveyableBodyCount() {
        return (int) CelestialSystem.BODIES.stream().filter(body -> isSurveyable(body.id())).count();
    }

    public static int surveyableLandmarkCount() {
        return CelestialSystem.BODIES.stream()
                .filter(body -> isSurveyable(body.id()))
                .mapToInt(body -> PlanetarySurfaceFeatureSimulation.landmarksFor(
                        body.id(), PlanetVisualScale.radiusFor(body.id(), body.physicalRadius())).size())
                .sum();
    }
}
