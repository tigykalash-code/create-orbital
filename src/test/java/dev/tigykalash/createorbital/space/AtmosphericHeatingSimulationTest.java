package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AtmosphericHeatingSimulationTest {
    @Test
    void vacuumDoesNotCreateAerodynamicHeating() {
        var initial = AtmosphericHeatingSimulation.State.initial();
        var cooled = AtmosphericHeatingSimulation.tick(initial, 0.0D, 20.0D, 120.0D, 0.25D);

        assertEquals(initial.hullTemperatureC(), cooled.hullTemperatureC(), 0.0D);
        assertEquals(0.0D, cooled.netHeatingRateCPerSecond(), 0.0D);
        assertEquals(initial.peakTemperatureC(), cooled.peakTemperatureC(), 0.0D);
    }

    @Test
    void denserAirAndHigherSpeedIncreaseAerodynamicHeating() {
        var initial = AtmosphericHeatingSimulation.State.initial();
        var thinAir = AtmosphericHeatingSimulation.tick(initial, 0.01D, -63.0D, 80.0D, 0.25D);
        var denseAir = AtmosphericHeatingSimulation.tick(initial, 1.0D, -63.0D, 80.0D, 0.25D);
        var faster = AtmosphericHeatingSimulation.tick(initial, 1.0D, -63.0D, 120.0D, 0.25D);

        assertTrue(denseAir.hullTemperatureC() > thinAir.hullTemperatureC());
        assertTrue(faster.hullTemperatureC() > denseAir.hullTemperatureC());
    }

    @Test
    void highSpeedAtmosphericEntryCanReachCriticalTemperature() {
        var state = AtmosphericHeatingSimulation.State.initial();
        for (int i = 0; i < 100; i++) {
            state = AtmosphericHeatingSimulation.tick(state, 1.0D, 15.0D, 100.0D, 0.25D);
        }

        assertEquals(2, state.alertLevel());
        assertEquals("CRITICAL", state.statusLabel());
        assertEquals(100.0D, state.heatLoadPercent(), 1.0E-9D);
        assertTrue(state.peakTemperatureC() >= AtmosphericHeatingSimulation.CRITICAL_TEMPERATURE_C);
    }

    @Test
    void thermalStateCoolsAfterLeavingTheAtmosphere() {
        var hot = new AtmosphericHeatingSimulation.State(700.0D, 710.0D, 20.0D);
        var cooled = hot;
        for (int i = 0; i < 120; i++) {
            cooled = AtmosphericHeatingSimulation.tick(cooled, 0.0D, -270.0D, 0.0D, 0.25D);
        }

        assertTrue(cooled.hullTemperatureC() < hot.hullTemperatureC());
        assertTrue(cooled.netHeatingRateCPerSecond() < 0.0D);
        assertEquals(710.0D, cooled.peakTemperatureC(), 1.0E-9D);
    }

    @Test
    void warningAndCriticalThresholdsAreDistinct() {
        var warm = new AtmosphericHeatingSimulation.State(500.0D, 500.0D, 0.0D);
        var critical = new AtmosphericHeatingSimulation.State(900.0D, 900.0D, 0.0D);

        assertEquals(1, warm.alertLevel());
        assertEquals("WARNING", warm.statusLabel());
        assertEquals(2, critical.alertLevel());
        assertEquals("CRITICAL", critical.statusLabel());
    }

    @Test
    void invalidInputsCannotCorruptThermalState() {
        var initial = AtmosphericHeatingSimulation.State.initial();
        assertSame(initial, AtmosphericHeatingSimulation.tick(initial, 1.0D, 15.0D, 80.0D, Double.NaN));

        var result = AtmosphericHeatingSimulation.tick(initial,
                Double.NaN, Double.NaN, Double.POSITIVE_INFINITY, 0.25D);
        assertTrue(result.isFinite());
        assertTrue(result.hullTemperatureC() >= -270.0D);
        assertTrue(result.hullTemperatureC() <= AtmosphericHeatingSimulation.MAX_TEMPERATURE_C);
    }

    @Test
    void peakTemperatureIsNeverLowerThanCurrentTemperature() {
        var state = new AtmosphericHeatingSimulation.State(600.0D, 450.0D, 0.0D);
        assertEquals(600.0D, state.peakTemperatureC());
    }
}
