package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlanetaryResearchSimulationTest {
    @Test
    void solidPlanetsAndMoonsCanBeSurveyed() {
        assertTrue(PlanetaryResearchSimulation.isSurveyable("mars"));
        assertTrue(PlanetaryResearchSimulation.isSurveyable("luna"));
        assertTrue(PlanetaryResearchSimulation.isSurveyable("europa"));
        assertTrue(PlanetaryResearchSimulation.isSurveyable("titan"));
        assertTrue(PlanetaryResearchSimulation.isSurveyable("charon"));
    }

    @Test
    void starsAndGiantPlanetsCannotBeSurveyedFromALandingSite() {
        assertFalse(PlanetaryResearchSimulation.isSurveyable("sol"));
        assertFalse(PlanetaryResearchSimulation.isSurveyable("jupiter"));
        assertFalse(PlanetaryResearchSimulation.isSurveyable("saturn"));
        assertFalse(PlanetaryResearchSimulation.isSurveyable("neptune"));
    }

    @Test
    void invalidAndTerraIdsAreRejected() {
        assertFalse(PlanetaryResearchSimulation.isSurveyable("unknown"));
        assertFalse(PlanetaryResearchSimulation.isSurveyable("terra"));
        assertFalse(PlanetaryResearchSimulation.isSurveyable(null));
        assertFalse(PlanetaryResearchSimulation.isSurveyable(" "));
    }

    @Test
    void totalLandmarkCatalogIsStableAndLargerThanTheBodyCatalog() {
        int total = PlanetaryResearchSimulation.surveyableLandmarkCount();
        assertTrue(total > PlanetaryResearchSimulation.surveyableBodyCount());
        assertEquals(total, PlanetaryResearchSimulation.surveyableLandmarkCount());
    }

    @Test
    void researchProgressCountsOnlySolidNonTerraDestinations() {
        assertEquals(28, PlanetaryResearchSimulation.surveyableBodyCount());
    }
}
