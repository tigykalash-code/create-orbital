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
    void inwardHohmannWindowUsesCorrectTargetTravelDirection() {
        long gameTime = 1000L;
        var plan = OrbitalNavigationSimulation.planTransfer("terra", "mercury", gameTime);
        assertTrue(plan.valid());
        assertFalse(plan.localRoute());

        var sun = CelestialSystem.positionAt("sol", gameTime);
        var origin = CelestialSystem.positionAt("terra", gameTime);
        var target = CelestialSystem.positionAt("mercury", gameTime);
        double originRadius = origin.distance(sun);
        double targetRadius = target.distance(sun);
        assertTrue(targetRadius < originRadius);
        var maneuver = OrbitalMechanicsSimulation.hohmannTransfer(
                OrbitalNavigationSimulation.solarGravitationalParameter(), originRadius, targetRadius);
        double targetMeanMotion = 2.0D * Math.PI
                / CelestialSystem.findBody("mercury").orElseThrow().orbitalPeriodTicks();
        double targetTravel = targetMeanMotion * maneuver.transferTimeSeconds()
                * OrbitalMechanicsSimulation.TICKS_PER_SECOND;
        double expectedPhase = (Math.PI - targetTravel) % (Math.PI * 2.0D);
        if (expectedPhase < 0.0D) expectedPhase += Math.PI * 2.0D;
        assertEquals(Math.toDegrees(expectedPhase), plan.requiredPhaseDegrees(), 1.0E-8D);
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
    void planeChangeEstimateUsesFullThreeDimensionalPlaneNormals() {
        double earthToMars = OrbitalNavigationSimulation.planeChangeDeltaV("terra", "mars", 0L);
        double earthToMercury = OrbitalNavigationSimulation.planeChangeDeltaV("terra", "mercury", 0L);
        assertTrue(Double.isFinite(earthToMars));
        assertTrue(Double.isFinite(earthToMercury));
        assertTrue(earthToMercury > earthToMars);
        assertTrue(CelestialSystem.orbitalPlaneAngleDegrees("terra", "mercury")
                > CelestialSystem.orbitalPlaneAngleDegrees("terra", "mars"));
    }

    @Test
    void siblingMoonTransferUsesTheFullLocalOrbitalPlaneOrientation() {
        double ioEuropa = OrbitalNavigationSimulation.planeChangeDeltaV("io", "europa", 0L);
        double lunaTerra = OrbitalNavigationSimulation.planeChangeDeltaV("luna", "terra", 0L);
        assertTrue(ioEuropa > 0.0D);
        assertTrue(lunaTerra > 0.0D);
        assertEquals(CelestialSystem.orbitalPlaneAngleDegrees("luna", "terra"),
                Math.toDegrees(CelestialSystem.findBody("luna").orElseThrow().inclinationRadians()), 1.0E-7D);
        assertEquals(0.0D, OrbitalNavigationSimulation.planeChangeDeltaV("terra", "terra", 0L));
    }

    @Test
    void predictsNextAscendingAndDescendingNodesForEllipticalOrbit() {
        double mu = 12_000.0D;
        double a = 500.0D;
        double e = 0.25D;
        double period = 2.0D * Math.PI * Math.sqrt(a * a * a / mu);
        var orbit = new OrbitalMechanicsSimulation.OrbitElements(true, a, e, a * (1.0D - e),
                a * (1.0D + e), period, -mu / (2.0D * a), 0.0D, 35.0D,
                72.0D, 40.0D, 100.0D);
        var nodes = OrbitalNavigationSimulation.predictManeuverNodes(orbit, mu);
        assertTrue(nodes.isFinite());
        assertEquals("AN", nodes.ascending().label());
        assertEquals("DN", nodes.descending().label());
        assertTrue(nodes.ascending().timeToNodeSeconds() >= 0.0D);
        assertTrue(nodes.descending().timeToNodeSeconds() >= 0.0D);
        assertTrue(nodes.ascending().timeToNodeSeconds() < period);
        assertTrue(nodes.descending().timeToNodeSeconds() < period);
        assertEquals(72.0D, nodes.ascending().longitudeDegrees(), 1.0E-9D);
        assertEquals(252.0D, nodes.descending().longitudeDegrees(), 1.0E-9D);
        assertTrue(nodes.ascending().planeChangeDeltaV() > 0.0D);
        assertTrue(nodes.descending().planeChangeDeltaV() > 0.0D);
    }

    @Test
    void circularInclinedOrbitUsesArgumentOfLatitudeForNodeTimes() {
        double mu = 10_000.0D;
        double radius = 200.0D;
        double speed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, radius);
        double period = 2.0D * Math.PI * radius / speed;
        var orbit = new OrbitalMechanicsSimulation.OrbitElements(true, radius, 0.0D,
                radius, radius, period, -mu / (2.0D * radius), 0.0D, 60.0D,
                15.0D, 0.0D, 90.0D);
        var nodes = OrbitalNavigationSimulation.predictManeuverNodes(orbit, mu);
        assertTrue(nodes.isFinite());
        assertEquals(period * 0.75D, nodes.ascending().timeToNodeSeconds(), 1.0E-7D);
        assertEquals(period * 0.25D, nodes.descending().timeToNodeSeconds(), 1.0E-7D);
    }

    @Test
    void coplanarAndOpenOrbitsDoNotInventAscendingOrDescendingNodes() {
        var coplanar = new OrbitalMechanicsSimulation.OrbitElements(true, 200.0D, 0.0D,
                200.0D, 200.0D, 100.0D, -1.0D, 0.0D, 0.0D, 0.0D, 0.0D, 45.0D);
        assertFalse(OrbitalNavigationSimulation.predictManeuverNodes(coplanar, 100.0D).valid());
        var open = new OrbitalMechanicsSimulation.OrbitElements(false, -200.0D, 1.5D,
                0.0D, Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, 1.0D,
                0.0D, 20.0D, 0.0D, 0.0D, 45.0D);
        assertFalse(OrbitalNavigationSimulation.predictManeuverNodes(open, 100.0D).valid());
        assertFalse(OrbitalNavigationSimulation.predictManeuverNodes(null, 100.0D).valid());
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

    @Test
    void interplanetaryTransferPathFollowsPlannedHohmannArcAndConnectsEndpoints() {
        var path = OrbitalNavigationSimulation.transferPath("terra", "mars", 0L, null, 48);
        assertTrue(path.isFinite());
        assertFalse(path.localRoute());
        assertEquals(49, path.points().size());
        var departure = CelestialSystem.positionAt("terra", path.departureTick());
        var arrival = CelestialSystem.positionAt("mars", path.arrivalTick());
        assertEquals(departure.x(), path.points().get(0).x(), 1.0E-7D);
        assertEquals(departure.z(), path.points().get(0).z(), 1.0E-7D);
        assertEquals(arrival.x(), path.points().get(path.points().size() - 1).x(), 1.0E-7D);
        assertEquals(arrival.z(), path.points().get(path.points().size() - 1).z(), 1.0E-7D);
        assertTrue(path.arrivalTick() > path.departureTick());
    }

    @Test
    void localMoonTransferPathReturnsFiniteRendezvousCurve() {
        var path = OrbitalNavigationSimulation.transferPath("luna", "terra", 2_000L, null, 24);
        assertTrue(path.isFinite());
        assertTrue(path.localRoute());
        assertEquals(25, path.points().size());
        assertTrue(path.arrivalTick() > path.departureTick());
    }

    @Test
    void invalidTransferPathDoesNotInventAFlightArc() {
        var path = OrbitalNavigationSimulation.transferPath("terra", "sol", 0L, null, 32);
        assertFalse(path.valid());
        assertTrue(path.points().isEmpty());
    }

    @Test
    void maneuverNodesCanUseTheSelectedCelestialBodyPlane() {
        double mu = 12_000.0D;
        double a = 500.0D;
        double e = 0.25D;
        double period = 2.0D * Math.PI * Math.sqrt(a * a * a / mu);
        var orbit = new OrbitalMechanicsSimulation.OrbitElements(true, a, e, a * (1.0D - e),
                a * (1.0D + e), period, -mu / (2.0D * a), 0.0D, 35.0D,
                72.0D, 40.0D, 100.0D);
        var ecliptic = OrbitalNavigationSimulation.predictManeuverNodes(
                orbit, mu, new CelestialSystem.Position(0.0D, -1.0D, 0.0D));
        var erisPlane = OrbitalNavigationSimulation.predictManeuverNodes(
                orbit, mu, "eris");
        assertTrue(ecliptic.isFinite());
        assertTrue(erisPlane.isFinite());
        assertNotEquals(ecliptic.ascending().trueAnomalyDegrees(),
                erisPlane.ascending().trueAnomalyDegrees(), 1.0E-4D);
        assertNotEquals(ecliptic.ascending().planeChangeDeltaV(),
                erisPlane.ascending().planeChangeDeltaV(), 1.0E-4D);
    }


    @Test
    void maneuverPreviewShowsTheOrbitAfterAProgradeImpulse() {
        double mu = 10_000.0D;
        double radius = 200.0D;
        double speed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, radius);
        double period = 2.0D * Math.PI * radius / speed;
        var circular = new OrbitalMechanicsSimulation.OrbitElements(true, radius, 0.0D,
                radius, radius, period, -mu / (2.0D * radius), 0.0D,
                0.0D, 0.0D, 0.0D, 35.0D);

        var preview = OrbitalNavigationSimulation.previewOrbitAfterImpulse(
                circular, mu, 0.75D, 0.0D, 0.0D, 96);

        assertTrue(preview.isFinite());
        assertEquals(97, preview.currentOrbit().size());
        assertEquals(97, preview.predictedOrbit().size());
        assertTrue(preview.predictedElements().bound());
        assertTrue(preview.predictedElements().eccentricity() > 0.0D);
        assertTrue(preview.predictedElements().apoapsis() > circular.apoapsis());
        assertEquals(radius, preview.predictedElements().periapsis(), 1.0E-5D);
    }

    @Test
    void maneuverPreviewSupportsRadialAndNormalImpulses() {
        double mu = 10_000.0D;
        double radius = 200.0D;
        double speed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, radius);
        double period = 2.0D * Math.PI * radius / speed;
        var circular = new OrbitalMechanicsSimulation.OrbitElements(true, radius, 0.0D,
                radius, radius, period, -mu / (2.0D * radius), 0.0D,
                0.0D, 0.0D, 0.0D, 35.0D);

        var normal = OrbitalNavigationSimulation.previewOrbitAfterImpulse(
                circular, mu, 0.0D, 0.7D, 0.0D, 64);
        var radial = OrbitalNavigationSimulation.previewOrbitAfterImpulse(
                circular, mu, 0.0D, 0.0D, 0.7D, 64);

        assertTrue(normal.isFinite());
        assertTrue(radial.isFinite());
        assertTrue(normal.predictedElements().inclinationDegrees() > 0.0D);
        assertTrue(radial.predictedElements().eccentricity() > 0.0D);
    }

    @Test
    void maneuverPreviewCanDrawAnOpenHyperbolicEscapePath() {
        double mu = 10_000.0D;
        double radius = 200.0D;
        double speed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, radius);
        double period = 2.0D * Math.PI * radius / speed;
        var circular = new OrbitalMechanicsSimulation.OrbitElements(true, radius, 0.0D,
                radius, radius, period, -mu / (2.0D * radius), 0.0D,
                0.0D, 0.0D, 0.0D, 0.0D);

        var preview = OrbitalNavigationSimulation.previewOrbitAfterImpulse(
                circular, mu, 4.0D, 0.0D, 0.0D, 64);

        assertTrue(preview.isFinite());
        assertFalse(preview.predictedElements().bound());
        assertTrue(preview.predictedElements().eccentricity() > 1.0D);
    }

    @Test
    void maneuverPreviewRejectsInvalidOrbitOrImpulseInputs() {
        var invalid = OrbitalNavigationSimulation.previewOrbitAfterImpulse(
                null, 10_000.0D, 1.0D, 0.0D, 0.0D, 64);
        assertFalse(invalid.valid());
        assertTrue(OrbitalNavigationSimulation.previewOrbitAfterImpulse(
                null, 10_000.0D, Double.NaN, 0.0D, 0.0D, 64).predictedOrbit().isEmpty());
    }

    @Test
    void hyperbolicConicsAreAcceptedByTheMapRenderer() {
        double mu = 10_000.0D;
        double radius = 200.0D;
        double speed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, radius);
        double period = 2.0D * Math.PI * radius / speed;
        var circular = new OrbitalMechanicsSimulation.OrbitElements(true, radius, 0.0D,
                radius, radius, period, -mu / (2.0D * radius), 0.0D,
                0.0D, 0.0D, 0.0D, 0.0D);
        var preview = OrbitalNavigationSimulation.previewOrbitAfterImpulse(
                circular, mu, 4.0D, 0.0D, 0.0D, 64);
        assertTrue(preview.isFinite());
        assertTrue(OrbitalNavigationSimulation.canRenderOrbit(preview.predictedElements()));
        assertTrue(OrbitalNavigationSimulation.canRenderOrbit(preview.currentElements()));
    }

}
