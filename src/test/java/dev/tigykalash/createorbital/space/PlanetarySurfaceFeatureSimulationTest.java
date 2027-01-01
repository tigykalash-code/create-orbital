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
    void solidWorldsHaveStableSurfaceLandmarks() {
        var luna = PlanetarySurfaceFeatureSimulation.landmarksFor("luna", 16);
        var mars = PlanetarySurfaceFeatureSimulation.landmarksFor("mars", 12);
        assertEquals(2, luna.size());
        assertEquals(2, mars.size());
        assertNotEquals(luna.get(0).id(), luna.get(1).id());
        assertNotEquals(luna.get(0).nameRu(), mars.get(0).nameRu());
        assertEquals(luna,
                PlanetarySurfaceFeatureSimulation.landmarksFor("luna", 16));
    }

    @Test
    void landmarksStayOnUpperHalfOfTheBodyAndCanBeFoundNearby() {
        var sites = PlanetarySurfaceFeatureSimulation.landmarkSites("europa", 100.0D, 96.0D, -50.0D, 8);
        assertFalse(sites.isEmpty());
        var site = sites.get(0);
        assertTrue(site.landmark().normalY() > 0.85D);
        assertTrue(site.y() > 96.0D);
        var found = PlanetarySurfaceFeatureSimulation.nearestLandmark(
                "europa", 100.0D, 96.0D, -50.0D, 8,
                site.x(), site.y(), site.z(), 0.1D);
        assertTrue(found.isPresent());
        assertEquals(site.landmark().id(), found.orElseThrow().landmark().id());
        assertEquals(0.0D, found.orElseThrow().distance(), 1.0E-9D);
    }

    @Test
    void gasGiantsAndTerraHaveNoSurfaceLandmarks() {
        assertTrue(PlanetarySurfaceFeatureSimulation.landmarksFor("terra", 16).isEmpty());
        assertTrue(PlanetarySurfaceFeatureSimulation.landmarksFor("jupiter", 20).isEmpty());
        assertTrue(PlanetarySurfaceFeatureSimulation.landmarksFor("sol", 20).isEmpty());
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
        assertEquals(13.75D,
                PlanetarySurfaceFeatureSimulation.craterSurfaceRadius(16.0D, crater, 0.25D), 1.0E-9D);
        assertEquals(16.0D,
                PlanetarySurfaceFeatureSimulation.craterSurfaceRadius(16.0D, crater, 0.5D), 1.0E-9D);
    }

    @Test
    void surfaceMaterialVariationIsDeterministicAndBounded() {
        int first = PlanetarySurfaceFeatureSimulation.surfaceVariant("mars", 3, 7, -2);
        int second = PlanetarySurfaceFeatureSimulation.surfaceVariant("mars", 3, 7, -2);
        assertEquals(first, second);
        assertTrue(first >= 0 && first <= 3);
        assertTrue(PlanetarySurfaceFeatureSimulation.surfaceVariant("luna", 3, 7, -2) >= 0);
    }

    @Test
    void nearbyTerrainSamplesCanProduceDifferentSurfacePatches() {
        java.util.Set<Integer> variants = new java.util.HashSet<>();
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                variants.add(PlanetarySurfaceFeatureSimulation.surfaceVariant("europa", x, 8, z));
            }
        }
        assertTrue(variants.size() > 1);
    }

    @Test
    void geologicalMaterialPatchesAreSpatiallyCoherent() {
        int[][] variants = new int[17][17];
        java.util.Set<Integer> distinct = new java.util.HashSet<>();
        int sameNeighbourEdges = 0;
        int totalEdges = 0;
        for (int x = 0; x < 17; x++) {
            for (int z = 0; z < 17; z++) {
                variants[x][z] = PlanetarySurfaceFeatureSimulation.surfaceVariant(
                        "europa", x - 8, 8, z - 8);
                distinct.add(variants[x][z]);
            }
        }
        for (int x = 0; x < 17; x++) {
            for (int z = 0; z < 17; z++) {
                if (x < 16) {
                    totalEdges++;
                    if (variants[x][z] == variants[x + 1][z]) sameNeighbourEdges++;
                }
                if (z < 16) {
                    totalEdges++;
                    if (variants[x][z] == variants[x][z + 1]) sameNeighbourEdges++;
                }
            }
        }
        assertTrue(distinct.size() > 1);
        assertTrue(sameNeighbourEdges > totalEdges / 2,
                "Surface materials should form coherent patches, not per-block noise");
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
