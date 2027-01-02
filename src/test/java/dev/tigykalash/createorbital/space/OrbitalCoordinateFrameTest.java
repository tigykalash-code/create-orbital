package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbitalCoordinateFrameTest {
    private static OrbitalMechanicsSimulation.Vector3 v(double x, double y, double z) {
        return new OrbitalMechanicsSimulation.Vector3(x, y, z);
    }

    @Test
    void conversionAtTheSurfaceAnchorPreservesPositionAndAddsPlanetVelocity() {
        var anchor = v(12_000.0D, 0.0D, -8_000.0D);
        var dynamicCentre = v(12_500.0D, 0.0D, -7_700.0D);
        var surfacePosition = anchor.add(v(0.0D, 84.0D, 0.0D));
        var surfaceVelocity = v(0.0D, 7.5D, 0.0D);
        var planetVelocity = v(4.0D, 0.0D, -2.0D);

        var converted = OrbitalFrameSimulation.surfaceToInertial(
                surfacePosition, anchor, dynamicCentre, surfaceVelocity, planetVelocity);
        var restored = OrbitalFrameSimulation.inertialToSurface(
                converted.position(), anchor, dynamicCentre, converted.velocity(), planetVelocity);

        assertEquals(12000.0D, converted.position().x() - 500.0D, 1.0E-8D);
        assertEquals(84.0D, converted.position().y() - dynamicCentre.y(), 1.0E-8D);
        assertEquals(surfacePosition.x(), restored.position().x(), 1.0E-8D);
        assertEquals(surfacePosition.y(), restored.position().y(), 1.0E-8D);
        assertEquals(surfacePosition.z(), restored.position().z(), 1.0E-8D);
        assertEquals(surfaceVelocity.x(), restored.velocity().x(), 1.0E-8D);
        assertEquals(surfaceVelocity.y(), restored.velocity().y(), 1.0E-8D);
        assertEquals(surfaceVelocity.z(), restored.velocity().z(), 1.0E-8D);
        assertEquals(4.0D, converted.velocity().x(), 1.0E-8D);
        assertEquals(-2.0D, converted.velocity().z(), 1.0E-8D);
    }

    @Test
    void deepSpaceCoordinatesFollowTheCurrentMovingPlanetRatherThanItsSavedAnchor() {
        var savedAnchor = v(0.0D, 0.0D, 0.0D);
        var currentCentre = v(900.0D, 35.0D, -250.0D);
        var surfacePosition = savedAnchor.add(v(0.0D, 120.0D, 0.0D));
        var converted = OrbitalFrameSimulation.surfaceToInertial(
                surfacePosition, savedAnchor, currentCentre, v(0.0D, 10.0D, 0.0D), v(2.0D, 0.0D, 1.0D));
        assertEquals(120.0D, converted.position().subtract(currentCentre).length(), 1.0E-8D);
        assertTrue(converted.position().subtract(surfacePosition).length() > 1.0D);
    }

    @Test
    void nestedMoonVelocityIncludesItsParentMotion() {
        var parentVelocity = v(1.5D, 0.0D, -0.5D);
        var localMoonVelocity = v(0.0D, 0.4D, 0.0D);
        var globalMoonVelocity = OrbitalFrameSimulation.composeNestedVelocity(
                parentVelocity, localMoonVelocity);
        assertEquals(parentVelocity.x(), globalMoonVelocity.x(), 1.0E-9D);
        assertEquals(0.4D, globalMoonVelocity.y(), 1.0E-9D);
        assertEquals(parentVelocity.z(), globalMoonVelocity.z(), 1.0E-9D);
        assertTrue(globalMoonVelocity.subtract(parentVelocity).length() > 0.0D);
    }

    @Test
    void velocityFiniteDifferenceUsesTicksAndRejectsInvalidIntervals() {
        var velocity = OrbitalFrameSimulation.finiteDifferenceVelocity(
                v(0.0D, 0.0D, 0.0D), v(2.0D, 4.0D, 6.0D), 4.0D);
        assertEquals(10.0D, velocity.x(), 1.0E-9D);
        assertEquals(20.0D, velocity.y(), 1.0E-9D);
        assertEquals(30.0D, velocity.z(), 1.0E-9D);
        assertEquals(0.0D, OrbitalFrameSimulation.finiteDifferenceVelocity(
                v(0,0,0), v(1,1,1), 0.0D).length());
    }

    @Test
    void nestedEphemerisVelocityContainsTheParentPlanetMotion() {
        long gameTime = 93_000L;
        var moonBefore = CelestialSystem.positionAt("luna", gameTime - 4L);
        var moonAfter = CelestialSystem.positionAt("luna", gameTime + 4L);
        var terraBefore = CelestialSystem.positionAt("terra", gameTime - 4L);
        var terraAfter = CelestialSystem.positionAt("terra", gameTime + 4L);

        var moonVelocity = OrbitalFrameSimulation.finiteDifferenceVelocity(
                v(moonBefore.x(), moonBefore.y(), moonBefore.z()),
                v(moonAfter.x(), moonAfter.y(), moonAfter.z()), 8.0D);
        var terraVelocity = OrbitalFrameSimulation.finiteDifferenceVelocity(
                v(terraBefore.x(), terraBefore.y(), terraBefore.z()),
                v(terraAfter.x(), terraAfter.y(), terraAfter.z()), 8.0D);

        assertTrue(moonVelocity.isFinite());
        assertTrue(terraVelocity.isFinite());
        assertTrue(terraVelocity.length() > 0.0D);
        // Luna's global velocity contains both Terra's heliocentric motion and
        // its own local orbital motion around Terra.
        assertTrue(moonVelocity.subtract(terraVelocity).length() > 0.0D);
    }

    @Test
    void conversionsRejectNonFiniteCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> OrbitalFrameSimulation.surfaceToInertial(
                v(Double.NaN,0,0), v(0,0,0), v(0,0,0), v(0,0,0), v(0,0,0)));
    }
}
