package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbitalMotionSimulationTest {
    @Test
    void circularOrbitVelocityIsTangentToTheCurrentRadius() {
        var velocity = OrbitalMotionSimulation.targetOrbitVelocity(
                100.0D, 0.0D, 100.0D, 96.0D, 96.0D, 24.0D);
        assertEquals(0.0D, velocity.x(), 1.0E-9D);
        assertEquals(0.0D, velocity.y(), 1.0E-9D);
        assertEquals(24.0D, velocity.z(), 1.0E-9D);
    }

    @Test
    void orbitControllerCorrectsRadialAndVerticalDrift() {
        var tooFar = OrbitalMotionSimulation.targetOrbitVelocity(
                120.0D, 0.0D, 100.0D, 110.0D, 96.0D, 24.0D);
        assertTrue(tooFar.x() < 0.0D);
        assertTrue(tooFar.y() < 0.0D);
        var tooClose = OrbitalMotionSimulation.targetOrbitVelocity(
                80.0D, 0.0D, 100.0D, 80.0D, 96.0D, 24.0D);
        assertTrue(tooClose.x() > 0.0D);
    }

    @Test
    void transferPathStartsAtDepartureAndEndsAtArrival() {
        var start = new OrbitalMotionSimulation.Vector(10.0D, 96.0D, 20.0D);
        var end = new OrbitalMotionSimulation.Vector(500.0D, 96.0D, -80.0D);
        assertEquals(start, OrbitalMotionSimulation.transferPosition(start, end, 0.0D, 48.0D));
        assertEquals(end, OrbitalMotionSimulation.transferPosition(start, end, 1.0D, 48.0D));
    }

    @Test
    void transferPathUsesABoundedArcAndFiniteCoordinates() {
        var start = new OrbitalMotionSimulation.Vector(0.0D, 96.0D, 0.0D);
        var end = new OrbitalMotionSimulation.Vector(1000.0D, 96.0D, 0.0D);
        var middle = OrbitalMotionSimulation.transferPosition(start, end, 0.5D, 48.0D);
        assertEquals(96.0D + 48.0D, middle.y(), 1.0E-9D);
        var bounded = OrbitalMotionSimulation.transferPosition(start, end, 0.5D, 500.0D);
        assertEquals(144.0D, bounded.y(), 1.0E-9D);
    }

    @Test
    void invalidOrbitInputsReturnFiniteZeroVelocity() {
        var velocity = OrbitalMotionSimulation.targetOrbitVelocity(
                Double.NaN, 0.0D, 100.0D, 96.0D, 96.0D, 24.0D);
        assertTrue(velocity.isFinite());
        assertEquals(0.0D, velocity.x());
        assertEquals(0.0D, velocity.y());
        assertEquals(0.0D, velocity.z());
    }

    @Test
    void descentInterpolationStartsAndEndsExactlyAtItsEndpoints() {
        var start = new OrbitalMotionSimulation.Vector(100.0D, 96.0D, 20.0D);
        var end = new OrbitalMotionSimulation.Vector(0.0D, 120.0D, 0.0D);
        assertEquals(start, OrbitalMotionSimulation.descentPosition(start, end, 0.0D));
        assertEquals(end, OrbitalMotionSimulation.descentPosition(start, end, 1.0D));
        var middle = OrbitalMotionSimulation.descentPosition(start, end, 0.5D);
        assertEquals(50.0D, middle.x(), 1.0E-9D);
        assertEquals(108.0D, middle.y(), 1.0E-9D);
        assertEquals(10.0D, middle.z(), 1.0E-9D);
    }
}
