package dev.tigykalash.createorbital.space;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CelestialSystemTest {
    @Test
    void catalogueContainsPlanetsAndTheirMoons() {
        assertTrue(CelestialSystem.BODIES.size() >= 14);
        assertTrue(CelestialSystem.findBody("terra").isPresent());
        assertTrue(CelestialSystem.findBody("luna").orElseThrow().isMoon());
        assertEquals("terra", CelestialSystem.findBody("luna").orElseThrow().parentId());
    }

    @Test
    void oneFullGameOrbitReturnsPlanetToItsStartingPosition() {
        CelestialSystem.Body terra = CelestialSystem.findBody("terra").orElseThrow();
        Vector3d start = CelestialSystem.positionAt("terra", 0L);
        Vector3d afterPeriod = CelestialSystem.positionAt("terra", terra.orbitalPeriodTicks());

        assertTrue(start.distance(afterPeriod) < 1.0E-6D,
                "A full period should return the planet to its initial orbital position");
    }

    @Test
    void moonsOrbitTheirParentInsteadOfSolDirectly() {
        Vector3d terra = CelestialSystem.positionAt("terra", 50_000L);
        Vector3d luna = CelestialSystem.positionAt("luna", 50_000L);

        assertTrue(terra.distance(luna) > 1.0D);
        assertNotEquals(terra.x, luna.x, 1.0E-6D);
    }

    @Test
    void targetSelectionCyclesOnlyThroughKnownNonStarBodies() {
        String next = CelestialSystem.nextTargetId("terra");
        assertTrue(CelestialSystem.findBody(next).isPresent());
        assertFalse("sol".equals(next));
        assertEquals("mercury", CelestialSystem.nextTargetId("pluto"));
        assertEquals("mercury", CelestialSystem.nextTargetId("unknown"));
    }

    @Test
    void navigationPageAlwaysContainsEightRowsAndFiniteCoordinates() {
        String[] rows = CelestialSystem.navigationRows("mars", 123_456L);
        assertEquals(8, rows.length);
        assertTrue(rows[0].contains("SOLAR NAV"));
        assertTrue(rows[1].contains("МАРС"));
        assertTrue(rows[6].matches("MAP X[-+]?\\d+ Z[-+]?\\d+"));
        assertTrue(CelestialSystem.positionAt("pluto", 9_876_543L).isFinite());
    }

    @Test
    void unknownNavigationTargetFallsBackToTerra() {
        assertArrayEquals(
                CelestialSystem.navigationRows("terra", 12_345L),
                CelestialSystem.navigationRows("missing-body", 12_345L));
    }
}
