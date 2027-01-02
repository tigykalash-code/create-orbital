package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbitalMechanicsSimulationTest {
    @Test
    void gravityFallsWithInverseSquareDistance() {
        var near = OrbitalMechanicsSimulation.gravityAcceleration(
                new OrbitalMechanicsSimulation.Vector3(10, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 0), 1000, 10);
        var far = OrbitalMechanicsSimulation.gravityAcceleration(
                new OrbitalMechanicsSimulation.Vector3(20, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 0), 1000, 10);
        assertEquals(4.0D, near.length() / far.length(), 1.0E-9D);
        assertTrue(near.x() < 0.0D);
    }

    @Test
    void gravityIsFiniteAtThePlanetCentreAndLinearInsideReferenceRadius() {
        var centre = OrbitalMechanicsSimulation.gravityAcceleration(
                new OrbitalMechanicsSimulation.Vector3(0, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 0), 1000, 10);
        var inside = OrbitalMechanicsSimulation.gravityAcceleration(
                new OrbitalMechanicsSimulation.Vector3(5, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 0), 1000, 10);
        assertTrue(centre.isFinite());
        assertEquals(0.0D, centre.length());
        assertEquals(5.0D, inside.length(), 1.0E-9D);
    }

    @Test
    void circularOrbitHasZeroEccentricityAndMatchingApsides() {
        double mu = 40_000.0D;
        double radius = 200.0D;
        double speed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, radius);
        var elements = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(radius, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, speed), mu);
        assertTrue(elements.bound());
        assertEquals(0.0D, elements.eccentricity(), 1.0E-9D);
        assertEquals(radius, elements.periapsis(), 1.0E-7D);
        assertEquals(radius, elements.apoapsis(), 1.0E-7D);
        assertTrue(OrbitalMechanicsSimulation.isSafeOrbit(elements, 190, 210, 0.01));
    }

    @Test
    void ellipticalOrbitReturnsDistinctPeriapsisAndApoapsis() {
        double mu = 40_000.0D;
        var elements = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(100, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 25), mu);
        assertTrue(elements.bound());
        assertTrue(elements.eccentricity() > 0.0D);
        assertTrue(elements.periapsis() < elements.apoapsis());
        assertTrue(elements.isFinite());
    }

    @Test
    void orbitalInclinationUsesTheSolarSystemReferencePlane() {
        double mu = 40_000.0D;
        double speed = 12.0D;
        var equatorial = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(100.0D, 0.0D, 0.0D),
                new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, speed), mu);
        double tilt = Math.toRadians(35.0D);
        var inclined = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(100.0D, 0.0D, 0.0D),
                new OrbitalMechanicsSimulation.Vector3(
                        0.0D, speed * Math.sin(tilt), speed * Math.cos(tilt)), mu);
        var retrograde = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(100.0D, 0.0D, 0.0D),
                new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, -speed), mu);

        assertEquals(0.0D, equatorial.inclinationDegrees(), 1.0E-9D);
        assertEquals(35.0D, inclined.inclinationDegrees(), 1.0E-9D);
        assertEquals(180.0D, retrograde.inclinationDegrees(), 1.0E-9D);
        assertTrue(inclined.isFinite());
    }

    @Test
    void hyperbolicTrajectoryIsNotMisclassifiedAsBoundOrbit() {
        double mu = 1000.0D;
        var elements = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(100, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 20), mu);
        assertFalse(elements.bound());
        assertFalse(OrbitalMechanicsSimulation.isSafeOrbit(elements, 50, 1000, 0.8));
    }

    @Test
    void atmosphericDragOpposesMotionAndFallsWithAltitude() {
        var low = OrbitalMechanicsSimulation.atmosphericDrag(
                new OrbitalMechanicsSimulation.Vector3(100, 0, 0), 0, 101.3, 16, 0.00008, 40);
        var high = OrbitalMechanicsSimulation.atmosphericDrag(
                new OrbitalMechanicsSimulation.Vector3(100, 0, 0), 160, 101.3, 16, 0.00008, 40);
        assertTrue(low.x() < 0.0D);
        assertTrue(low.length() > high.length());
        assertEquals(0.0D, OrbitalMechanicsSimulation.atmosphericDrag(
                new OrbitalMechanicsSimulation.Vector3(100, 0, 0), 0, 0, 16, 0.00008, 40).length());
    }

    @Test
    void burnDeltaVUsesActualThrustMassTimeAndAlignment() {
        assertEquals(5.0D,
                OrbitalMechanicsSimulation.projectedDeltaV(100.0D, 10.0D, 0.5D, 1.0D), 1.0E-9D);
        assertEquals(4.0D,
                OrbitalMechanicsSimulation.projectedDeltaV(100.0D, 10.0D, 0.5D, 0.8D), 1.0E-9D);
        assertEquals(0.0D,
                OrbitalMechanicsSimulation.projectedDeltaV(100.0D, 10.0D, 0.5D, 0.74D), 1.0E-9D);
        assertEquals(0.0D,
                OrbitalMechanicsSimulation.projectedDeltaV(Double.NaN, 10.0D, 0.5D, 1.0D), 1.0E-9D);
    }

    @Test
    void circularizationBurnCalculatesTheRequiredVelocityCorrection() {
        var burn = OrbitalMechanicsSimulation.circularizationBurn(
                new OrbitalMechanicsSimulation.Vector3(200, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 10), 40_000);
        assertTrue(burn.isValid());
        assertEquals(1.0D, burn.direction().length(), 1.0E-9D);
        assertEquals(Math.sqrt(200.0D) - 10.0D, burn.deltaV(), 1.0E-9D);
        assertTrue(burn.direction().z() > 0.99D);
    }

    @Test
    void circularizationBurnIsZeroForAnAlreadyCircularOrbit() {
        double mu = 40_000.0D;
        double speed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, 200.0D);
        var burn = OrbitalMechanicsSimulation.circularizationBurn(
                new OrbitalMechanicsSimulation.Vector3(200, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, speed), mu);
        assertTrue(burn.isValid());
        assertEquals(0.0D, burn.deltaV(), 1.0E-9D);
    }

    @Test
    void deorbitBurnLowersPeriapsisFromACircularOrbit() {
        double mu = 40_000.0D;
        double currentRadius = 200.0D;
        double targetRadius = 100.0D;
        double circularSpeed = OrbitalMechanicsSimulation.circularOrbitSpeed(mu, currentRadius);
        var burn = OrbitalMechanicsSimulation.deorbitBurn(
                new OrbitalMechanicsSimulation.Vector3(currentRadius, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, circularSpeed), mu, targetRadius);
        assertTrue(burn.isValid());
        assertTrue(burn.deltaV() > 0.0D);
        assertTrue(burn.direction().z() < -0.99D);
        var postBurnVelocity = new OrbitalMechanicsSimulation.Vector3(0, 0, circularSpeed)
                .add(burn.direction().multiply(burn.deltaV()));
        var resultingOrbit = OrbitalMechanicsSimulation.calculateOrbit(
                new OrbitalMechanicsSimulation.Vector3(currentRadius, 0, 0), postBurnVelocity, mu);
        assertTrue(resultingOrbit.bound());
        assertEquals(targetRadius, resultingOrbit.periapsis(), 1.0E-7D);
        assertEquals(currentRadius, resultingOrbit.apoapsis(), 1.0E-7D);
    }

    @Test
    void softTouchdownRequiresLowSpeedAndNearSurfaceAltitude() {
        assertTrue(OrbitalMechanicsSimulation.isSoftTouchdown(1.0D, 1.5D, -0.5D, 2.5D));
        assertFalse(OrbitalMechanicsSimulation.isSoftTouchdown(12.0D, 1.0D, -0.5D, 2.5D));
        assertFalse(OrbitalMechanicsSimulation.isSoftTouchdown(1.0D, 5.0D, -0.5D, 2.5D));
        assertFalse(OrbitalMechanicsSimulation.isSoftTouchdown(1.0D, 1.0D, 4.0D, 2.5D));
    }

    @Test
    void sphereOfInfluenceUsesPatchedConicRadiusAndSafetyBounds() {
        double radius = OrbitalMechanicsSimulation.sphereOfInfluenceRadius(
                5_000, 500, 50_000, 100, 2_000);
        assertTrue(radius > 100 && radius < 2_000);
        assertEquals(100.0D, OrbitalMechanicsSimulation.sphereOfInfluenceRadius(
                5_000, 1, 1_000_000, 100, 2_000), 1.0E-9D);
    }

    @Test
    void hohmannTransferReturnsFiniteDeltaVAndFlightTime() {
        var maneuver = OrbitalMechanicsSimulation.hohmannTransfer(51_000, 3600, 5100);
        assertTrue(maneuver.isFinite());
        assertTrue(maneuver.transferTimeSeconds() > 0.0D);
        assertTrue(maneuver.departureDeltaV() > 0.0D);
        assertTrue(maneuver.arrivalDeltaV() > 0.0D);
        assertEquals(maneuver.departureDeltaV() + maneuver.arrivalDeltaV(),
                maneuver.totalDeltaV(), 1.0E-9D);
    }

    @Test
    void closestApproachPredictsHeadOnInterceptAndCrossTrackMissDistance() {
        var headOn = OrbitalMechanicsSimulation.closestApproach(
                new OrbitalMechanicsSimulation.Vector3(100, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(-2, 0, 0), 120.0D);
        assertTrue(headOn.isFinite());
        assertEquals(50.0D, headOn.timeSeconds(), 1.0E-9D);
        assertEquals(0.0D, headOn.distance(), 1.0E-9D);

        var crossTrack = OrbitalMechanicsSimulation.closestApproach(
                new OrbitalMechanicsSimulation.Vector3(100, 10, 0),
                new OrbitalMechanicsSimulation.Vector3(-2, 0, 0), 120.0D);
        assertTrue(crossTrack.isFinite());
        assertEquals(50.0D, crossTrack.timeSeconds(), 1.0E-9D);
        assertEquals(10.0D, crossTrack.distance(), 1.0E-9D);
    }

    @Test
    void closestApproachDoesNotPredictPastNowForRecedingOrStationaryTargets() {
        var receding = OrbitalMechanicsSimulation.closestApproach(
                new OrbitalMechanicsSimulation.Vector3(100, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(2, 0, 0), 120.0D);
        assertTrue(receding.isFinite());
        assertEquals(0.0D, receding.timeSeconds(), 1.0E-9D);
        assertEquals(100.0D, receding.distance(), 1.0E-9D);

        var stationary = OrbitalMechanicsSimulation.closestApproach(
                new OrbitalMechanicsSimulation.Vector3(3, 4, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 0), 120.0D);
        assertTrue(stationary.isFinite());
        assertEquals(0.0D, stationary.timeSeconds(), 1.0E-9D);
        assertEquals(5.0D, stationary.distance(), 1.0E-9D);
    }

    @Test
    void closestApproachRespectsPredictionHorizonAndRejectsInvalidInputs() {
        var capped = OrbitalMechanicsSimulation.closestApproach(
                new OrbitalMechanicsSimulation.Vector3(100, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(-2, 0, 0), 20.0D);
        assertTrue(capped.isFinite());
        assertEquals(20.0D, capped.timeSeconds(), 1.0E-9D);
        assertEquals(60.0D, capped.distance(), 1.0E-9D);

        var invalid = OrbitalMechanicsSimulation.closestApproach(
                new OrbitalMechanicsSimulation.Vector3(Double.NaN, 0, 0),
                new OrbitalMechanicsSimulation.Vector3(0, 0, 0), 20.0D);
        assertFalse(invalid.isFinite());
    }

    @Test
    void rendezvousStatusUsesRangeRateToDistinguishClosingAndRecedingTargets() {
        assertEquals(OrbitalMechanicsSimulation.RendezvousStatus.OUT_OF_RANGE,
                OrbitalMechanicsSimulation.rendezvousStatus(100, 0.1, -1.0, 20, 1));
        assertEquals(OrbitalMechanicsSimulation.RendezvousStatus.CLOSING,
                OrbitalMechanicsSimulation.rendezvousStatus(40, 0.5, -0.2, 20, 1));
        assertEquals(OrbitalMechanicsSimulation.RendezvousStatus.RECEDING,
                OrbitalMechanicsSimulation.rendezvousStatus(40, 0.5, 0.2, 20, 1));
        assertEquals(OrbitalMechanicsSimulation.RendezvousStatus.TANGENTIAL,
                OrbitalMechanicsSimulation.rendezvousStatus(40, 0.5, 0.0, 20, 1));
        assertEquals(OrbitalMechanicsSimulation.RendezvousStatus.CAPTURE_READY,
                OrbitalMechanicsSimulation.rendezvousStatus(10, 0.5, -0.2, 20, 1));
        assertEquals(OrbitalMechanicsSimulation.RendezvousStatus.DOCKED,
                OrbitalMechanicsSimulation.rendezvousStatus(1, 0.1, 0.0, 20, 1));
    }
}
