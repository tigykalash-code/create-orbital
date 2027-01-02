package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlanetaryWeatherSimulationTest {
    @Test
    void bodiesWithoutMeaningfulAtmospheresUseVacuumWeather() {
        var biome = PlanetaryBiomeSimulation.at("luna", 0.0D, 1.0D, 0.0D, 4.0D);
        var weather = PlanetaryWeatherSimulation.at("luna", biome, 0.0D, 0.0D, 12_000L);
        assertEquals(PlanetaryWeatherSimulation.Type.VACUUM, weather.type());
        assertEquals(0.0D, weather.windSpeed());
    }

    @Test
    void marsWeatherIsDeterministicForARegionAndTime() {
        var biome = PlanetaryBiomeSimulation.at("mars", 1.0D, 0.0D, 0.0D, 12.0D);
        var first = PlanetaryWeatherSimulation.at("mars", biome, 14.0D, -28.0D, 8_000L);
        var second = PlanetaryWeatherSimulation.at("mars", biome, 14.0D, -28.0D, 8_000L);
        assertEquals(first, second);
        assertTrue(first.windSpeed() >= 0.0D);
        assertTrue(first.visibility() > 0.0D && first.visibility() <= 1.0D);
    }

    @Test
    void venusAlternatesBetweenHeatGalesAndAcidStorms() {
        var biome = PlanetaryBiomeSimulation.at("venus", 1.0D, 0.0D, 0.0D, 15.0D);
        java.util.Set<PlanetaryWeatherSimulation.Type> observed = new java.util.HashSet<>();
        for (long time = 0L; time < 24_000L; time += 1_000L) {
            observed.add(PlanetaryWeatherSimulation.at("venus", biome, 0.0D, 0.0D, time).type());
        }
        assertTrue(observed.contains(PlanetaryWeatherSimulation.Type.ACID_STORM));
        assertTrue(observed.contains(PlanetaryWeatherSimulation.Type.HEAT_GALE));
    }

    @Test
    void allWeatherValuesRemainFiniteForTheCelestialCatalogue() {
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            var biome = PlanetaryBiomeSimulation.at(body.id(), 2.0D, 3.0D, 4.0D, 20.0D);
            var weather = PlanetaryWeatherSimulation.at(body.id(), biome, 2.0D, 4.0D, 6_000L);
            assertNotNull(weather.type(), body.id());
            assertTrue(Double.isFinite(weather.windSpeed()), body.id());
            assertTrue(Double.isFinite(weather.visibility()), body.id());
            assertTrue(Double.isFinite(weather.temperatureOffsetC()), body.id());
            assertTrue(Double.isFinite(weather.intensity()), body.id());
        }
    }
}
