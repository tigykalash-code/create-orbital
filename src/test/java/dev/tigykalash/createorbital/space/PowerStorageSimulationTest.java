package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PowerStorageSimulationTest {
    @Test
    void initialCellIsFullAndEnabled() {
        PowerStorageSimulation.State state = PowerStorageSimulation.State.initial();
        assertEquals(1_000.0D, state.charge());
        assertTrue(state.outputEnabled());
        assertEquals(100.0D, state.percentage());
    }

    @Test
    void consumesEnergyUntilCellRunsOut() {
        PowerStorageSimulation.State state = new PowerStorageSimulation.State(1.0D, true);
        state = state.consume(0.4D);
        assertEquals(0.6D, state.charge(), 1.0E-9D);
        state = state.consume(0.8D);
        assertEquals(0.6D, state.charge(), 1.0E-9D);
    }

    @Test
    void disabledOutputDoesNotSupplyEnergy() {
        PowerStorageSimulation.State state = PowerStorageSimulation.State.initial().withOutput(false);
        assertFalse(state.canSupply(1.0D));
        assertEquals(1_000.0D, state.consume(10.0D).charge());
    }

    @Test
    void energyCartridgeRechargeIsCappedAtCapacity() {
        PowerStorageSimulation.State state = new PowerStorageSimulation.State(750.0D, true);
        state = state.recharge(500.0D);
        assertEquals(1_000.0D, state.charge());
    }

    @Test
    void invalidValuesCannotCorruptStoredEnergy() {
        PowerStorageSimulation.State state = new PowerStorageSimulation.State(Double.NaN, true);
        assertEquals(0.0D, state.charge());
        state = PowerStorageSimulation.State.initial().recharge(Double.POSITIVE_INFINITY);
        assertEquals(1_000.0D, state.charge());
    }
}
