package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LifeSupportSimulationTest {
    @Test
    void occupiedSealedCabinConsumesOxygenAndMaintainsPressure() {
        LifeSupportSimulation.State state = LifeSupportSimulation.State.initial();
        for (int i = 0; i < 2_000; i++) {
            state = state.tick(2);
        }
        assertTrue(state.oxygen() < 100.0D);
        assertEquals(100.0D, state.pressure(), 1.0E-9D);
        assertEquals(2, state.crew());
        assertTrue(state.oxygenFlowActive());
    }

    @Test
    void ventingDropsPressureAndClosingAllowsRecovery() {
        LifeSupportSimulation.State state = LifeSupportSimulation.State.initial().withVent(true);
        for (int i = 0; i < 100; i++) state = state.tick(1);
        assertTrue(state.pressure() < 100.0D);
        state = state.withVent(false);
        for (int i = 0; i < 100; i++) state = state.tick(1);
        assertTrue(state.pressure() > 80.0D);
    }

    @Test
    void depletedOxygenWithCrewCausesPressureLoss() {
        LifeSupportSimulation.State state = new LifeSupportSimulation.State(0.0D, 80.0D, 1, true, false);
        state = state.tick(1);
        assertTrue(state.pressure() < 80.0D);
        assertFalse(state.oxygenFlowActive());
    }

    @Test
    void crewLeavingStopsOxygenConsumption() {
        LifeSupportSimulation.State state = LifeSupportSimulation.State.initial();
        for (int i = 0; i < 500; i++) state = state.tick(1);
        double afterCrew = state.oxygen();
        for (int i = 0; i < 500; i++) state = state.tick(0);
        assertEquals(afterCrew, state.oxygen(), 1.0E-9D);
        assertEquals(0, state.crew());
    }

    @Test
    void cartridgeRefillAddsHalfTankAndCapsAtMaximum() {
        LifeSupportSimulation.State state = new LifeSupportSimulation.State(
                25.0D, 65.0D, 1, true, false);
        state = state.withOxygenAdded(50.0D);
        assertEquals(75.0D, state.oxygen(), 1.0E-9D);
        state = state.withOxygenAdded(50.0D);
        assertEquals(100.0D, state.oxygen(), 1.0E-9D);
    }

    @Test
    void alertThresholdsAndInputClampingAreStable() {
        assertEquals(0, new LifeSupportSimulation.State(100.0D, 100.0D, 0, true, false).alertLevel());
        assertEquals(1, new LifeSupportSimulation.State(20.0D, 90.0D, 0, true, false).alertLevel());
        assertEquals(2, new LifeSupportSimulation.State(100.0D, 20.0D, 0, true, false).alertLevel());
        LifeSupportSimulation.State clamped = new LifeSupportSimulation.State(200.0D, -4.0D, -2, true, false);
        assertEquals(100.0D, clamped.oxygen());
        assertEquals(0.0D, clamped.pressure());
        assertEquals(0, clamped.crew());
    }
}
