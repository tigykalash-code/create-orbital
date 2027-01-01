package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlanetaryAnalysisSimulationTest {
    @Test
    void validDiscoveredPoiIdsCanBeUsedAsSamples() {
        assertTrue(PlanetaryAnalysisSimulation.isValidSample("luna", "old_lander"));
        assertTrue(PlanetaryAnalysisSimulation.isValidSample("mars", "rover_station"));
        assertTrue(PlanetaryAnalysisSimulation.isValidSample("europa", "ice_fissure"));
        assertEquals("mars/rover_station", PlanetaryAnalysisSimulation.sampleKey("mars", "rover_station"));
    }

    @Test
    void unknownBodiesAndLandmarkIdsAreRejected() {
        assertFalse(PlanetaryAnalysisSimulation.isValidSample("mars", "not-a-poi"));
        assertFalse(PlanetaryAnalysisSimulation.isValidSample("not-a-body", "old_lander"));
        assertFalse(PlanetaryAnalysisSimulation.isValidSample("mars", ""));
        assertFalse(PlanetaryAnalysisSimulation.isValidSample("", "rover_station"));
        assertFalse(PlanetaryAnalysisSimulation.isValidSample(null, null));
        assertEquals("", PlanetaryAnalysisSimulation.sampleKey("mars", "not-a-poi"));
    }

    @Test
    void gasGiantsTerraAndTheSunCannotHaveLaboratorySurfaceSamples() {
        assertFalse(PlanetaryAnalysisSimulation.isValidSample("terra", "old_lander"));
        assertFalse(PlanetaryAnalysisSimulation.isValidSample("jupiter", "geology_probe"));
        assertFalse(PlanetaryAnalysisSimulation.isValidSample("sol", "geology_probe"));
    }
}
