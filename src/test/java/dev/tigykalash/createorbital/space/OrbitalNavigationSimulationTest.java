package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbitalNavigationSimulationTest {
    @Test
    void interplanetaryPlanProvidesHohmannWindowAndDeltaV() {
        var plan = OrbitalNavigationSimulation.planTransfer("terra", "mars", 0L);
        assertTrue(plan.valid());
        assertFalse(plan.localRoute());
        assertTrue(plan.flightTicks() > 0L);
        assertTrue(plan.waitTicks() >= 0L);
        assertTrue(plan.departureDeltaV() > 0.0D);
        assertTrue(plan.arrivalDeltaV() > 0.0D);
        assertTrue(plan.totalDeltaV() >= plan.departureDeltaV());
        assertTrue(plan.isFinite());
    }

    @Test
    void transferWindowChangesAsThePlanetsMoveAlongTheirEphemerides() {
        var first = OrbitalNavigationSimulation.planTransfer("terra", "mars", 0L);
        var later = OrbitalNavigationSimulation.planTransfer("terra", "mars", 25_000L);
        assertTrue(first.valid());
        assertTrue(later.valid());
        assertNotEquals(first.currentPhaseDegrees(), later.currentPhaseDegrees(), 1.0E-5D);
    }

    @Test
    void moonToItsParentUsesLocalRendezvousPlanner() {
        var plan = OrbitalNavigationSimulation.planTransfer("luna", "terra", 1000L);
        assertTrue(plan.valid());
        assertTrue(plan.localRoute());
        assertTrue(plan.windowOpen());
        assertTrue(plan.flightTicks() > 0L);
        assertTrue(plan.totalDeltaV() > 0.0D);
    }

    @Test
    void departureDirectionProvidesProgradeAndRetrogradeVectors() {
        var outbound = OrbitalNavigationSimulation.departureDirection("terra", "mars", 120_000L);
        var inbound = OrbitalNavigationSimulation.departureDirection("terra", "mercury", 120_000L);
        assertTrue(outbound.isFinite());
        assertTrue(inbound.isFinite());
        assertEquals(1.0D, outbound.length(), 1.0E-9D);
        assertEquals(1.0D, inbound.length(), 1.0E-9D);
        assertEquals(-1.0D, outbound.dot(inbound), 1.0E-9D);
    }

    @Test
    void sameBodyOrStarTargetsAreRejected() {
        assertFalse(OrbitalNavigationSimulation.planTransfer("terra", "terra", 0L).valid());
        assertFalse(OrbitalNavigationSimulation.planTransfer("terra", "sol", 0L).valid());
    }

    @Test
    void moonToMarsWindowUsesPrimaryOrbitalBodies() {
        var plan = OrbitalNavigationSimulation.planTransfer("luna", "mars", 250_000L);
        assertTrue(plan.valid());
        assertFalse(plan.localRoute());
        assertTrue(plan.synodicPeriodTicks() > 0.0D);
    }
}
