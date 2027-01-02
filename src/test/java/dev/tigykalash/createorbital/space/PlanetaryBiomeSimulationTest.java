package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlanetaryBiomeSimulationTest {
    @Test
    void polarAndEquatorialMarsRegionsAreDifferent() {
        var polar = PlanetaryBiomeSimulation.at("mars", 0.0D, 1.0D, 0.0D, 12.0D);
        var equatorial = PlanetaryBiomeSimulation.at("mars", 1.0D, 0.0D, 0.0D, 12.0D);
        assertEquals(PlanetaryBiomeSimulation.Kind.MARS_POLAR, polar.kind());
        assertNotEquals(PlanetaryBiomeSimulation.Kind.MARS_POLAR, equatorial.kind());
    }

    @Test
    void biomeClassificationIsDeterministicAtTheSameSurfacePoint() {
        var first = PlanetaryBiomeSimulation.at("europa", 3.0D, 8.0D, -5.0D, 9.0D);
        var second = PlanetaryBiomeSimulation.at("europa", 3.0D, 8.0D, -5.0D, 9.0D);
        assertEquals(first, second);
        assertTrue(first.materialVariant() >= 0 && first.materialVariant() <= 3);
    }

    @Test
    void everyKnownBodyHasAValidSurfaceRegionResult() {
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            var biome = PlanetaryBiomeSimulation.at(body.id(), 1.0D, 2.0D, 3.0D, 16.0D);
            assertNotNull(biome.kind(), body.id());
            assertFalse(biome.nameRu().isBlank(), body.id());
            assertTrue(Double.isFinite(biome.temperatureOffsetC()), body.id());
        }
    }

    @Test
    void invalidCoordinatesFallBackToRegolith() {
        var biome = PlanetaryBiomeSimulation.at("mars", Double.NaN, 0.0D, 0.0D, 12.0D);
        assertEquals(PlanetaryBiomeSimulation.Kind.REGOLITH, biome.kind());
    }
}
