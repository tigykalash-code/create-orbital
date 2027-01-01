package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PlanetSurfaceLocatorTest {
    @Test
    void detectsPlayerStandingOnMoonSurface() {
        var anchors = List.of(new PlanetSurfaceLocator.Anchor("luna", 100.0D, -50.0D));
        var found = PlanetSurfaceLocator.locate(anchors, 100.0D, 103.0D, -50.0D, 96.0D, 4.5D);
        assertTrue(found.isPresent());
        assertEquals("luna", found.orElseThrow().bodyId());
        assertEquals(1.0D, found.orElseThrow().altitude(), 1.0E-6D);
    }

    @Test
    void rejectsTerraAndNonLandableGasGiants() {
        var anchors = List.of(
                new PlanetSurfaceLocator.Anchor("terra", 0.0D, 0.0D),
                new PlanetSurfaceLocator.Anchor("jupiter", 100.0D, 0.0D));
        assertTrue(PlanetSurfaceLocator.locate(
                anchors, 0.0D, 97.0D, 0.0D, 96.0D, 4.5D).isEmpty());
        assertTrue(PlanetSurfaceLocator.locate(
                anchors, 120.0D, 96.0D, 0.0D, 96.0D, 4.5D).isEmpty());
    }

    @Test
    void scannerCanFindAPlanetFromTheHoveringLanderButEvaRadiusStaysNarrow() {
        var anchors = List.of(new PlanetSurfaceLocator.Anchor("europa", 0.0D, 0.0D));
        // The ship's saved landing position is 8 blocks above the pad.
        var scannerRange = PlanetSurfaceLocator.locate(
                anchors, 0.0D, 111.0D, 0.0D, 96.0D, 12.5D);
        assertTrue(scannerRange.isPresent());
        assertEquals(9.0D, scannerRange.orElseThrow().altitude(), 1.0E-6D);
        assertTrue(PlanetSurfaceLocator.locate(
                anchors, 0.0D, 111.0D, 0.0D, 96.0D, 4.5D).isEmpty());
    }

    @Test
    void rejectsPlayersAboveTheSurfaceBand() {
        var anchors = List.of(new PlanetSurfaceLocator.Anchor("mars", 0.0D, 0.0D));
        assertTrue(PlanetSurfaceLocator.locate(
                anchors, 0.0D, 130.0D, 0.0D, 96.0D, 4.5D).isEmpty());
    }

    @Test
    void choosesTheNearestSurfaceWhenBodiesAreClose() {
        var anchors = List.of(
                new PlanetSurfaceLocator.Anchor("luna", 0.0D, 0.0D),
                new PlanetSurfaceLocator.Anchor("mars", 2.0D, 0.0D));
        var found = PlanetSurfaceLocator.locate(
                anchors, 0.0D, 103.0D, 0.0D, 96.0D, 4.5D);
        assertTrue(found.isPresent());
        assertEquals("luna", found.orElseThrow().bodyId());
    }

    @Test
    void invalidCoordinatesReturnEmpty() {
        var anchors = List.of(new PlanetSurfaceLocator.Anchor("luna", 0.0D, 0.0D));
        assertTrue(PlanetSurfaceLocator.locate(
                anchors, Double.NaN, 96.0D, 0.0D, 96.0D, 4.5D).isEmpty());
    }
}
