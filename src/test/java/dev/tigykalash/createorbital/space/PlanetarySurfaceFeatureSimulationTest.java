package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlanetarySurfaceFeatureSimulationTest {
    @Test
    void rockyAndIcyBodiesReceiveDeterministicCraters() {
        var luna = PlanetarySurfaceFeatureSimulation.cratersFor("luna", 16);
        assertFalse(luna.isEmpty());
        assertEquals(luna, PlanetarySurfaceFeatureSimulation.cratersFor("luna", 16));
        assertNotEquals(luna, PlanetarySurfaceFeatureSimulation.cratersFor("mars", 12));
    }

    @Test
    void gasGiantsAndTerraDoNotReceiveImpactCraters() {
        assertTrue(PlanetarySurfaceFeatureSimulation.cratersFor("terra", 16).isEmpty());
        assertTrue(PlanetarySurfaceFeatureSimulation.cratersFor("jupiter", 20).isEmpty());
        assertTrue(PlanetarySurfaceFeatureSimulation.cratersFor("saturn", 18).isEmpty());
        assertTrue(PlanetarySurfaceFeatureSimulation.cratersFor("sun", 20).isEmpty());
    }

    @Test
    void craterBowlIsDeepestAtItsCentreAndReturnsToOriginalRadiusAtEdge() {
        var crater = new PlanetarySurfaceFeatureSimulation.Crater(0.0D, 1.0D, 0.0D, 0.5D, 3);
        assertEquals(13.0D,
                PlanetarySurfaceFeatureSimulation.craterSurfaceRadius(16.0D, crater, 0.0D), 1.0E-9D);
        assertEquals(15.25D,
                PlanetarySurfaceFeatureSimulation.craterSurfaceRadius(16.0D, crater, 0.25D), 1.0E-9D);
        assertEquals(16.0D,
                PlanetarySurfaceFeatureSimulation.craterSurfaceRadius(16.0D, crater, 0.5D), 1.0E-9D);
    }

    @Test
    void invalidCraterAndBodyValuesAreSafelyClamped() {
        var crater = new PlanetarySurfaceFeatureSimulation.Crater(Double.NaN, 0.0D, 0.0D, Double.NaN, 99);
        assertEquals(0.0D, crater.normalX());
        assertEquals(1.0D, crater.normalY());
        assertEquals(5, crater.depth());
        assertEquals(0.0D,
                PlanetarySurfaceFeatureSimulation.craterSurfaceRadius(Double.NaN, crater, 0.0D));
    }
}
