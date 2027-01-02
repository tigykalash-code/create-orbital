package dev.tigykalash.createorbital.space;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OrbitalCoordinateFrameTest {
    private static SolarSystemSavedData initializedSystem(long epoch) {
        SolarSystemSavedData data = new SolarSystemSavedData();
        CelestialSystem.Position terra = CelestialSystem.positionAt("terra", epoch);
        data.initializeIfAbsent("terra", 12_000.0D + terra.x(), -8_000.0D + terra.z(), epoch);
        return data;
    }

    @Test
    void conversionAtTheSurfaceAnchorPreservesPositionAndAddsPlanetVelocity() {
        long epoch = 120_000L;
        SolarSystemSavedData system = initializedSystem(epoch);
        Vector3d position = OrbitalCoordinateFrame.surfaceAnchor("terra", system, epoch)
                .add(0.0D, 84.0D, 0.0D);
        Vector3d velocity = new Vector3d(0.0D, 7.5D, 0.0D);

        var converted = OrbitalCoordinateFrame.surfaceToDeepSpace(
                "terra", position, velocity, system, epoch);
        var restored = OrbitalCoordinateFrame.deepSpaceToSurface(
                "terra", converted.position(), converted.velocity(), system, epoch);

        assertEquals(position.x, converted.position().x, 1.0E-8D);
        assertEquals(position.y, converted.position().y, 1.0E-8D);
        assertEquals(position.z, converted.position().z, 1.0E-8D);
        assertEquals(position.x, restored.position().x, 1.0E-8D);
        assertEquals(position.y, restored.position().y, 1.0E-8D);
        assertEquals(position.z, restored.position().z, 1.0E-8D);
        assertEquals(velocity.x, restored.velocity().x, 1.0E-8D);
        assertEquals(velocity.y, restored.velocity().y, 1.0E-8D);
        assertEquals(velocity.z, restored.velocity().z, 1.0E-8D);
        assertTrue(OrbitalCoordinateFrame.orbitalVelocity("terra", epoch).length() > 0.0D);
    }

    @Test
    void deepSpaceCoordinatesFollowTheCurrentMovingPlanetRatherThanItsSavedAnchor() {
        long epoch = 0L;
        long currentTime = 55_000L;
        SolarSystemSavedData system = initializedSystem(epoch);
        Vector3d surfaceAnchor = OrbitalCoordinateFrame.surfaceAnchor("terra", system, currentTime);
        Vector3d dynamicCentre = OrbitalCoordinateFrame.deepSpaceCentre("terra", system, currentTime);
        assertTrue(dynamicCentre.distance(surfaceAnchor) > 1.0D);

        Vector3d surfacePosition = new Vector3d(surfaceAnchor).add(0.0D, 120.0D, 0.0D);
        var converted = OrbitalCoordinateFrame.surfaceToDeepSpace(
                "terra", surfacePosition, new Vector3d(0.0D, 10.0D, 0.0D), system, currentTime);
        assertEquals(120.0D, converted.position().distance(dynamicCentre), 1.0E-6D);
    }

    @Test
    void nestedMoonCoordinateFrameIncludesItsParentMotion() {
        long time = 80_000L;
        Vector3d moonVelocity = OrbitalCoordinateFrame.orbitalVelocity("luna", time);
        Vector3d terraVelocity = OrbitalCoordinateFrame.orbitalVelocity("terra", time);
        assertTrue(moonVelocity.length() > 0.0D);
        assertTrue(terraVelocity.length() > 0.0D);
        assertTrue(new Vector3d(moonVelocity).sub(terraVelocity).length() > 0.0D);
    }

    @Test
    void gasGiantsAndStarsCannotBeUsedAsSurfaceFrames() {
        assertFalse(OrbitalCoordinateFrame.supportsSurfaceFrame("jupiter"));
        assertFalse(OrbitalCoordinateFrame.supportsSurfaceFrame("sol"));
        assertFalse(OrbitalCoordinateFrame.supportsSurfaceFrame("unknown"));
        assertTrue(OrbitalCoordinateFrame.supportsSurfaceFrame("terra"));
        assertTrue(OrbitalCoordinateFrame.supportsSurfaceFrame("luna"));
    }
}
