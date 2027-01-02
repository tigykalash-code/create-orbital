package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoverDriveSimulationTest {
    @Test
    void forwardInputProducesForwardImpulse() {
        var result = RoverDriveSimulation.calculate(1.0D, 0.0D, 0.0D, 0.0D, 1_000.0D, 0.05D);
        assertTrue(result.linear() > 0.0D);
        assertEquals(0.0D, result.yaw(), 1.0E-9D);
    }

    @Test
    void reverseInputProducesNegativeImpulse() {
        var result = RoverDriveSimulation.calculate(-1.0D, 0.0D, 0.0D, 0.0D, 1_000.0D, 0.05D);
        assertTrue(result.linear() < 0.0D);
    }

    @Test
    void steeringOnlyTakesEffectWhenTheRoverIsMoving() {
        var stationary = RoverDriveSimulation.calculate(0.0D, 1.0D, 0.0D, 0.0D, 1_000.0D, 0.05D);
        var moving = RoverDriveSimulation.calculate(0.0D, 1.0D, 4.0D, 0.0D, 1_000.0D, 0.05D);
        assertEquals(0.0D, stationary.yaw(), 1.0E-9D);
        assertTrue(moving.yaw() > 0.0D);
    }

    @Test
    void coastingAppliesDampingInsteadOfAddingSpeed() {
        var result = RoverDriveSimulation.calculate(0.0D, 0.0D, 5.0D, 0.0D, 1_000.0D, 0.05D);
        assertTrue(result.linear() < 0.0D);
    }

    @Test
    void excessiveInputsAreBoundedAndInvalidPhysicsReturnsZero() {
        var bounded = RoverDriveSimulation.calculate(9.0D, -8.0D, 0.0D, 0.0D, 1_000.0D, 0.05D);
        var clamped = RoverDriveSimulation.calculate(1.0D, -1.0D, 0.0D, 0.0D, 1_000.0D, 0.05D);
        assertEquals(clamped, bounded);
        assertEquals(new RoverDriveSimulation.Impulse(0.0D, 0.0D),
                RoverDriveSimulation.calculate(1.0D, 1.0D, 0.0D, 0.0D, Double.NaN, 0.05D));
    }

    @Test
    void invalidTimeStepIsRejected() {
        assertEquals(new RoverDriveSimulation.Impulse(0.0D, 0.0D),
                RoverDriveSimulation.calculate(1.0D, 1.0D, 0.0D, 0.0D, 100.0D, 0.5D));
    }
}
