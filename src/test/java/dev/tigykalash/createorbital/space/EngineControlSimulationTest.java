package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EngineControlSimulationTest {
    @Test void newControllerStartsSafe() {
        EngineControlSimulation.State state = EngineControlSimulation.State.safe();
        assertFalse(state.armed());
        assertEquals(0.0F, state.throttle());
        assertEquals(0.0F, state.output(true, true));
    }
    @Test void throttleCyclesInTwentyFivePercentSteps() {
        EngineControlSimulation.State state = EngineControlSimulation.State.safe();
        float[] expected = {0.25F, 0.5F, 0.75F, 1.0F, 0.0F};
        for (float value : expected) {
            state = state.nextThrottle();
            assertEquals(value, state.throttle(), 1.0E-6F);
        }
        assertFalse(state.armed());
    }
    @Test void outputRequiresArmPowerAndLinkedPanel() {
        EngineControlSimulation.State state = new EngineControlSimulation.State(true, 0.75F);
        assertEquals(0.75F, state.output(true, true), 1.0E-6F);
        assertEquals(0.0F, state.output(false, true), 1.0E-6F);
        assertEquals(0.0F, state.output(true, false), 1.0E-6F);
        assertEquals(0.0F, state.toggleArm().output(true, true), 1.0E-6F);
    }
    @Test void invalidThrottleFailsSafe() {
        assertEquals(1.0F, new EngineControlSimulation.State(true, 2.0F).throttle());
        assertEquals(0.0F, new EngineControlSimulation.State(true, Float.NaN).throttle());
        assertEquals(0.0F, new EngineControlSimulation.State(true, -1.0F).throttle());
    }
}
