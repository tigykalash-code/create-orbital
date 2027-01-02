package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbitalFlightSimulationTest {
    @Test
    void launchRequiresPhysicalTelemetryAndArmedEngines() {
        var initial = OrbitalFlightSimulation.State.initial();

        assertFalse(OrbitalFlightSimulation.beginLaunch(
                initial, false, true, true, 1.0F, 2, 64.0D).accepted());
        assertFalse(OrbitalFlightSimulation.beginLaunch(
                initial, true, true, false, 1.0F, 2, 64.0D).accepted());
        assertFalse(OrbitalFlightSimulation.beginLaunch(
                initial, true, true, true, 0.0F, 2, 64.0D).accepted());
        assertTrue(OrbitalFlightSimulation.beginLaunch(
                initial, true, true, true, 0.5F, 2, 64.0D).accepted());
    }

    @Test
    void launchRequiresFuelWhenLiquidFuelTanksAreDetected() {
        var initial = OrbitalFlightSimulation.State.initial();

        assertFalse(OrbitalFlightSimulation.beginLaunch(
                initial, true, true, true, 0.75F, 2, 0, 1000, 64.0D).accepted());
        assertTrue(OrbitalFlightSimulation.beginLaunch(
                initial, true, true, true, 0.75F, 2, 250, 1000, 64.0D).accepted());
        // Engines without a detected liquid-fuel tank are not blocked by this check.
        assertTrue(OrbitalFlightSimulation.beginLaunch(
                initial, true, true, true, 0.75F, 2, 0, 0, 64.0D).accepted());
    }

    @Test
    void ascentReachesOrbitOnlyWhenTheMeasuredBoundOrbitClearsTheBody() {
        var ascent = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.ASCENT, "terra", "mars",
                64.0D, 0, 0, 0, 0, "Ascent");
        double mu = OrbitalPhysicsSimulation.gravitationalParameter("terra");
        double surfaceRadius = OrbitalPhysicsSimulation.referenceRadius("terra");
        double orbitAltitude = OrbitalFlightSimulation.launchRequirements("terra").altitudeGain();
        double radius = surfaceRadius + orbitAltitude;
        double circularSpeed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, radius);
        var circularOrbit = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(radius, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, circularSpeed), mu);

        var entered = OrbitalFlightSimulation.tick(ascent, 224.0D, circularSpeed,
                circularOrbit, surfaceRadius);
        assertEquals(OrbitalFlightSimulation.Phase.LOW_ORBIT, entered.phase());

        var impact = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(surfaceRadius + 10_000.0D, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, circularSpeed * 0.7D), mu);
        var notYet = OrbitalFlightSimulation.tick(ascent, 10_000.0D, 5.0D, impact, surfaceRadius);
        assertEquals(OrbitalFlightSimulation.Phase.ASCENT, notYet.phase());

        var escape = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(radius, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, circularSpeed * 2.0D), mu);
        var notBound = OrbitalFlightSimulation.tick(ascent, orbitAltitude, circularSpeed * 2.0D,
                escape, surfaceRadius);
        assertEquals(OrbitalFlightSimulation.Phase.ASCENT, notBound.phase());
    }

    @Test
    void ascentOnlyCompletesAfterAltitudeAndHorizontalSpeedThresholds() {
        var launched = OrbitalFlightSimulation.beginLaunch(
                OrbitalFlightSimulation.State.initial(), true, true, true, 0.75F, 1, 70.0D).state();

        var tooLow = OrbitalFlightSimulation.tick(launched, 100_000.0D, 8_000.0D);
        assertEquals(OrbitalFlightSimulation.Phase.ASCENT, tooLow.phase());

        var tooSlow = OrbitalFlightSimulation.tick(launched, 180_000.0D, 1_000.0D);
        assertEquals(OrbitalFlightSimulation.Phase.ASCENT, tooSlow.phase());

        var orbit = OrbitalFlightSimulation.tick(launched, 180_000.0D, 8_000.0D);
        assertEquals(OrbitalFlightSimulation.Phase.LOW_ORBIT, orbit.phase());
    }

    @Test
    void atmosphereEdgeIsSharedWithTheOrbitQualificationModel() {
        double terraEdge = CelestialEnvironmentSimulation.fullSpaceTransitionAltitude("terra");
        assertTrue(terraEdge > 75_000.0D && terraEdge < 80_000.0D);
        assertEquals(0.01D, CelestialEnvironmentSimulation.pressureKpaAt("terra", terraEdge), 1.0E-8D);
        assertEquals(0.0D, CelestialEnvironmentSimulation.fullSpaceTransitionAltitude("luna"));
        assertTrue(CelestialEnvironmentSimulation.fullSpaceTransitionAltitude("venus")
                > terraEdge + 100_000.0D);
    }

    @Test
    void atmosphereControlsRequiredLaunchHeight() {
        assertEquals(160_000.0D, OrbitalFlightSimulation.launchRequirements("terra").altitudeGain(), 1.0E-9D);
        assertTrue(OrbitalFlightSimulation.launchRequirements("venus").altitudeGain() >= 250_000.0D);
        assertTrue(OrbitalFlightSimulation.launchRequirements("titan").altitudeGain() >= 250_000.0D);
        assertTrue(OrbitalFlightSimulation.launchRequirements("mars").altitudeGain() < 160_000.0D);
    }

    @Test
    void launchRequirementsScaleWithTheSurfaceGravity() {
        var terra = OrbitalFlightSimulation.launchRequirements("terra");
        var luna = OrbitalFlightSimulation.launchRequirements("luna");
        var mars = OrbitalFlightSimulation.launchRequirements("mars");
        var phobos = OrbitalFlightSimulation.launchRequirements("phobos");

        assertEquals(OrbitalFlightSimulation.ORBIT_ALTITUDE, terra.altitudeGain(), 1.0E-9D);
        assertTrue(terra.horizontalSpeed() > 7_700.0D && terra.horizontalSpeed() < 7_900.0D);
        assertTrue(luna.altitudeGain() < terra.altitudeGain());
        assertTrue(luna.horizontalSpeed() < terra.horizontalSpeed());
        assertTrue(mars.altitudeGain() < terra.altitudeGain());
        assertTrue(mars.horizontalSpeed() < terra.horizontalSpeed());
        assertEquals(5_000.0D, phobos.altitudeGain(), 1.0E-9D);
        assertTrue(phobos.horizontalSpeed() > 0.1D);
    }

    @Test
    void cockpitLaunchRequirementLabelReflectsTheCurrentBodyGravity() {
        String terra = OrbitalFlightSimulation.launchRequirementsLabel("terra");
        String luna = OrbitalFlightSimulation.launchRequirementsLabel("luna");
        assertTrue(terra.startsWith("REQ H160000"));
        assertTrue(luna.startsWith("REQ H"));
        assertNotEquals(terra, luna);
        assertTrue(terra.length() <= 32);
        assertTrue(luna.length() <= 32);
    }

    @Test
    void gasGiantsAndTheSunCannotLaunchFromAPlanetarySurface() {
        var onJupiter = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.SURFACE, "jupiter", "jupiter",
                96.0D, 0, 0, 0, 0, "");
        var onSun = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.SURFACE, "sol", "sol",
                96.0D, 0, 0, 0, 0, "");
        assertFalse(OrbitalFlightSimulation.beginLaunch(
                onJupiter, true, true, true, 1.0F, 2, 1000, 1000, 96.0D).accepted());
        assertFalse(OrbitalFlightSimulation.beginLaunch(
                onSun, true, true, true, 1.0F, 2, 1000, 1000, 96.0D).accepted());
    }

    @Test
    void moonCanReachOrbitWithLowerGameScaledAscentThresholds() {
        var launchState = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.ASCENT, "luna", "luna",
                100.0D, 0, 0, 0, 0, "");
        var requirements = OrbitalFlightSimulation.launchRequirements("luna");
        var stillAscending = OrbitalFlightSimulation.tick(
                launchState, 100.0D + requirements.altitudeGain() - 1.0D,
                requirements.horizontalSpeed() + 1.0D);
        var orbit = OrbitalFlightSimulation.tick(
                launchState, 100.0D + requirements.altitudeGain(),
                requirements.horizontalSpeed());
        assertEquals(OrbitalFlightSimulation.Phase.ASCENT, stillAscending.phase());
        assertEquals(OrbitalFlightSimulation.Phase.LOW_ORBIT, orbit.phase());
    }

    @Test
    void transferEtaExpiresWithoutFakingArrival() {
        var state = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.LOW_ORBIT, "terra", "mars",
                64.0D, 0, 0, 0, 0, "Ready");
        var action = OrbitalFlightSimulation.beginTransfer(state, 100_000L);
        assertTrue(action.accepted());
        assertEquals(OrbitalFlightSimulation.Phase.TRANSFER, action.state().phase());

        var current = action.state();
        for (int i = 0; i < action.state().transferTicksTotal(); i++) {
            current = OrbitalFlightSimulation.tick(current, 0.0D, 0.0D);
        }
        assertEquals(OrbitalFlightSimulation.Phase.TRANSFER, current.phase());
        assertEquals(0, current.transferTicksRemaining());
        assertTrue(current.message().contains("захват"));
        var afterEta = OrbitalFlightSimulation.tick(current, 0.0D, 0.0D);
        assertEquals(OrbitalFlightSimulation.Phase.TRANSFER, afterEta.phase());
        assertEquals("mars", afterEta.targetBodyId());
    }

    @Test
    void lowOrbitAltitudeMatchesTheWorldSpaceOrbitBand() {
        var state = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT, "terra", "jupiter",
                0.0D, 0, 0, 0, 0, "");
        double altitude = OrbitalFlightSimulation.altitudeAboveBody(state, 0.0D);
        assertEquals(OrbitalFlightSimulation.launchRequirements("jupiter").altitudeGain(), altitude);
        var map = OrbitalFlightSimulation.mapPosition(state, 123_456L, 0.0D);
        var body = CelestialSystem.positionAt("jupiter", 123_456L);
        assertEquals(OrbitalPhysicsSimulation.visualSurfaceRadius("jupiter")
                + OrbitalFlightSimulation.launchRequirements("jupiter").altitudeGain(),
                map.y() - body.y(), 1.0E-6D);
    }

    @Test
    void arrivalOrbitCanDepartAgainAfterSelectingANewTarget() {
        var arrival = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT, "mars", "mars",
                0.0D, 0, 0, 0, 0, "");
        var selected = arrival.withTarget("jupiter", "Jupiter selected");
        var action = OrbitalFlightSimulation.beginTransfer(selected, 100_000L);
        assertTrue(action.accepted());
        assertEquals("mars", action.state().currentBodyId());
        assertEquals("jupiter", action.state().targetBodyId());
    }

    @Test
    void descentEstimateCannotDeclareSurfaceWithoutPhysicalTouchdown() {
        var descent = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.DESCENT, "terra", "terra",
                0.0D, 0, 0, OrbitalFlightSimulation.LANDING_DURATION_TICKS, 1, "Landing");
        var afterEta = OrbitalFlightSimulation.tick(descent, 0.0D, 0.0D);
        assertEquals(OrbitalFlightSimulation.Phase.DESCENT, afterEta.phase());
        assertEquals(0, afterEta.descentTicksRemaining());
        assertTrue(afterEta.message().contains("Посадка ещё не подтверждена"));
        var aborted = OrbitalFlightSimulation.abort(afterEta);
        assertEquals(OrbitalFlightSimulation.Phase.DESCENT, aborted.state().phase());
    }

    @Test
    void lowOrbitCanLandBackOnItsCurrentBody() {
        var lowOrbit = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.LOW_ORBIT, "terra", "mars",
                0.0D, 0, 0, 0, 0, "");
        var action = OrbitalFlightSimulation.beginLanding(lowOrbit);
        assertTrue(action.accepted());
        assertEquals(OrbitalFlightSimulation.Phase.DESCENT, action.state().phase());
        assertEquals("terra", action.state().targetBodyId());
    }

    @Test
    void transferDurationMatchesPhysicalRouteDistanceAndIsBounded() {
        assertEquals(600, OrbitalFlightSimulation.transferDurationTicks(0.0D));
        assertEquals(1_150, OrbitalFlightSimulation.transferDurationTicks(1_000.0D));
        assertEquals(18_000, OrbitalFlightSimulation.transferDurationTicks(100_000.0D));
        assertEquals(600, OrbitalFlightSimulation.transferDurationTicks(Double.NaN));
    }

    @Test
    void transferCanUseThePersistedPhysicalDistance() {
        var state = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.LOW_ORBIT, "terra", "mars",
                0.0D, 0, 0, 0, 0, "");
        var action = OrbitalFlightSimulation.beginTransfer(state, 100_000L, 2_000.0D);
        assertTrue(action.accepted());
        assertEquals(1_700, action.state().transferTicksTotal());
    }

    @Test
    void transferFuelCostScalesWithRouteDistanceAndIsBounded() {
        assertEquals(5, OrbitalFlightSimulation.transferFuelCostMb(0.0D));
        assertEquals(14, OrbitalFlightSimulation.transferFuelCostMb(2_000.0D));
        assertEquals(62, OrbitalFlightSimulation.transferFuelCostMb(100_000.0D));
        assertEquals(200, OrbitalFlightSimulation.transferFuelCostMb(10_000_000.0D));
        assertEquals(0, OrbitalFlightSimulation.transferFuelCostMb(Double.NaN));
    }

    @Test
    void transferRequiresEnoughFuelForTheCalculatedImpulse() {
        var state = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.LOW_ORBIT, "terra", "mars",
                0.0D, 0, 0, 0, 0, "");
        int cost = OrbitalFlightSimulation.transferFuelCostMb(2_000.0D);
        assertFalse(OrbitalFlightSimulation.beginTransfer(
                state, 0L, 2_000.0D, true, true, true, 1.0F,
                1, cost - 1, 1000).accepted());
        assertTrue(OrbitalFlightSimulation.beginTransfer(
                state, 0L, 2_000.0D, true, true, true, 1.0F,
                1, cost, 1000).accepted());
        assertTrue(OrbitalFlightSimulation.beginTransfer(
                state, 0L, 2_000.0D, true, true, true, 1.0F,
                1, 0, 0).accepted());
    }

    @Test
    void cockpitTransferRequiresTelemetryArmedEnginesAndFuel() {
        var lowOrbit = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.LOW_ORBIT, "terra", "mars",
                64.0D, 0, 0, 0, 0, "");

        assertFalse(OrbitalFlightSimulation.beginTransfer(
                lowOrbit, 100_000L, 2_000.0D,
                false, true, true, 1.0F, 2, 500, 1000).accepted());
        assertFalse(OrbitalFlightSimulation.beginTransfer(
                lowOrbit, 100_000L, 2_000.0D,
                true, false, true, 1.0F, 2, 500, 1000).accepted());
        assertFalse(OrbitalFlightSimulation.beginTransfer(
                lowOrbit, 100_000L, 2_000.0D,
                true, true, false, 1.0F, 2, 500, 1000).accepted());
        assertFalse(OrbitalFlightSimulation.beginTransfer(
                lowOrbit, 100_000L, 2_000.0D,
                true, true, true, 0.1F, 2, 500, 1000).accepted());
        assertFalse(OrbitalFlightSimulation.beginTransfer(
                lowOrbit, 100_000L, 2_000.0D,
                true, true, true, 0.75F, 2, 0, 1000).accepted());
        assertFalse(OrbitalFlightSimulation.beginTransfer(
                lowOrbit, 100_000L, 2_000.0D,
                true, true, true, 0.75F, 0, 0, 0).accepted());

        assertTrue(OrbitalFlightSimulation.beginTransfer(
                lowOrbit, 100_000L, 2_000.0D,
                true, true, true, 0.75F, 2, 250, 1000).accepted());
        // An engine without reported liquid-fuel capacity is not blocked by a false empty-tank reading.
        assertTrue(OrbitalFlightSimulation.beginTransfer(
                lowOrbit, 100_000L, 2_000.0D,
                true, true, true, 0.75F, 2, 0, 0).accepted());
    }

    @Test
    void transferCannotStartFromSurfaceOrTargetCurrentBody() {
        assertFalse(OrbitalFlightSimulation.beginTransfer(
                OrbitalFlightSimulation.State.initial(), 0L).accepted());

        var sameBody = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.LOW_ORBIT, "terra", "terra",
                0.0D, 0, 0, 0, 0, "");
        assertFalse(OrbitalFlightSimulation.beginTransfer(sameBody, 0L).accepted());
    }

    @Test
    void gasGiantsHaveNoLandingButTheirMoonsDo() {
        var jupiter = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT, "terra", "jupiter",
                0.0D, 0, 0, 0, 0, "");
        assertFalse(OrbitalFlightSimulation.beginLanding(jupiter).accepted());

        var europa = jupiter.withTarget("europa", "Europa selected");
        assertTrue(OrbitalFlightSimulation.beginLanding(europa).accepted());
    }

    @Test
    void descentEtaDoesNotDeclareSurfaceBeforePhysicalTouchdown() {
        var arrival = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT, "terra", "luna",
                0.0D, 0, 0, 0, 0, "");
        var action = OrbitalFlightSimulation.beginLanding(arrival);
        assertTrue(action.accepted());

        var current = action.state();
        for (int i = 0; i < OrbitalFlightSimulation.LANDING_DURATION_TICKS; i++) {
            current = OrbitalFlightSimulation.tick(current, 0.0D, 0.0D);
        }
        assertEquals(OrbitalFlightSimulation.Phase.DESCENT, current.phase());
        assertEquals("terra", current.currentBodyId());
        assertEquals("luna", current.targetBodyId());
        assertEquals(0, current.descentTicksRemaining());
    }

    @Test
    void abortReturnsToThePreviousSafePhase() {
        var transfer = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.TRANSFER, "terra", "mars",
                0.0D, 1000, 500, 0, 0, "");
        var aborted = OrbitalFlightSimulation.abort(transfer);
        assertTrue(aborted.accepted());
        assertEquals(OrbitalFlightSimulation.Phase.LOW_ORBIT, aborted.state().phase());
        assertEquals("terra", aborted.state().targetBodyId());
    }

    @Test
    void mapPositionIsFiniteAcrossAllPhases() {
        var base = OrbitalFlightSimulation.State.initial();
        var lowOrbit = new OrbitalFlightSimulation.State(
                OrbitalFlightSimulation.Phase.LOW_ORBIT, "terra", "mars",
                64.0D, 0, 0, 0, 0, "");
        var transfer = OrbitalFlightSimulation.beginTransfer(lowOrbit, 123_456L).state();
        assertTrue(OrbitalFlightSimulation.mapPosition(base, 123_456L, 64.0D).isFinite());
        assertTrue(OrbitalFlightSimulation.mapPosition(lowOrbit, 123_456L, 64.0D).isFinite());
        assertTrue(OrbitalFlightSimulation.mapPosition(transfer, 123_456L, 64.0D).isFinite());
    }
}
