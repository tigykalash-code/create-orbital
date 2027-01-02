package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CelestialSystemTest {
    @Test
    void catalogueContainsPlanetsAndTheirMoons() {
        assertTrue(CelestialSystem.BODIES.size() >= 30);
        assertTrue(CelestialSystem.findBody("terra").isPresent());
        assertTrue(CelestialSystem.findBody("luna").orElseThrow().isMoon());
        assertEquals("terra", CelestialSystem.findBody("luna").orElseThrow().parentId());
    }


    @Test
    void majorMoonSystemsAndDwarfPlanetsArePresent() {
        assertEquals("jupiter", CelestialSystem.findBody("ganymede").orElseThrow().parentId());
        assertEquals("saturn", CelestialSystem.findBody("enceladus").orElseThrow().parentId());
        assertEquals("uranus", CelestialSystem.findBody("titania").orElseThrow().parentId());
        assertEquals("neptune", CelestialSystem.findBody("triton").orElseThrow().parentId());
        assertEquals("pluto", CelestialSystem.findBody("charon").orElseThrow().parentId());
        assertTrue(CelestialSystem.findBody("ceres").orElseThrow().isLandable());
        assertTrue(CelestialSystem.findBody("eris").orElseThrow().isLandable());
    }


    @Test
    void visiblePlanetRadiiStayInsideTheMinecraftFriendlyBudget() {
        int mars = PlanetVisualScale.radiusFor("mars", CelestialSystem.findBody("mars").orElseThrow().physicalRadius());
        int jupiter = PlanetVisualScale.radiusFor("jupiter",
                CelestialSystem.findBody("jupiter").orElseThrow().physicalRadius());
        int saturn = PlanetVisualScale.radiusFor("saturn",
                CelestialSystem.findBody("saturn").orElseThrow().physicalRadius());
        assertTrue(jupiter > mars);
        assertTrue(saturn > mars);
        assertTrue(jupiter <= 20);
        assertTrue(saturn <= 20);
    }

    @Test
    void unknownPlanetVisualScaleUsesASafeMinimum() {
        assertEquals(6, PlanetVisualScale.radiusFor("unknown", Double.NaN));
        assertEquals(6, PlanetVisualScale.radiusFor("unknown", -10.0D));
    }

    @Test
    void oneFullGameOrbitReturnsPlanetToItsStartingPosition() {
        CelestialSystem.Body terra = CelestialSystem.findBody("terra").orElseThrow();
        CelestialSystem.Position start = CelestialSystem.positionAt("terra", 0L);
        CelestialSystem.Position afterPeriod = CelestialSystem.positionAt("terra", terra.orbitalPeriodTicks());

        assertTrue(start.distance(afterPeriod) < 1.0E-6D,
                "A full period should return the planet to its initial orbital position");
    }

    @Test
    void moonsOrbitTheirParentInsteadOfSolDirectly() {
        CelestialSystem.Position terra = CelestialSystem.positionAt("terra", 50_000L);
        CelestialSystem.Position luna = CelestialSystem.positionAt("luna", 50_000L);

        assertTrue(terra.distance(luna) > 1.0D);
        assertNotEquals(terra.x(), luna.x(), 1.0E-6D);
    }

    @Test
    void orbitProfileCalculatesPeriapsisApoapsisAndPeriodFromCatalog() {
        String[] terra = CelestialSystem.orbitProfileRows("terra");
        assertEquals(9, terra.length);
        assertEquals("-- ORBIT PROFILE --", terra[0]);
        assertEquals("BODY ТЕРРА", terra[1]);
        assertEquals("PARENT СОЛНЦЕ", terra[2]);
        assertTrue(terra[3].contains("3540u"));
        assertTrue(terra[4].contains("3660u"));
        assertTrue(terra[8].contains("5.0d"));
    }

    @Test
    void moonOrbitProfileNamesItsParentPlanet() {
        String[] luna = CelestialSystem.orbitProfileRows("luna");
        assertEquals("PARENT ТЕРРА", luna[2]);
        assertTrue(luna[3].contains("491u"));
        assertTrue(luna[4].contains("549u"));
    }

    @Test
    void orbitalPlaneNormalsIncludeInclinationAndAscendingNode() {
        var terraNormal = CelestialSystem.orbitalPlaneNormal("terra");
        var mercuryNormal = CelestialSystem.orbitalPlaneNormal("mercury");
        assertEquals(0.0D, terraNormal.x(), 1.0E-9D);
        assertEquals(-Math.cos(CelestialSystem.findBody("mercury").orElseThrow().inclinationRadians()),
                mercuryNormal.y(), 1.0E-9D);
        assertTrue(CelestialSystem.orbitalPlaneAngleDegrees("terra", "mercury") > 0.0D);
        assertEquals(0.0D, CelestialSystem.orbitalPlaneAngleDegrees("terra", "terra"), 1.0E-9D);
    }

    @Test
    void ascendingNodeLongitudeRotatesTheOrbitalPositionInTheReferencePlane() {
        CelestialSystem.Body mercury = CelestialSystem.findBody("mercury").orElseThrow();
        CelestialSystem.Position position = CelestialSystem.positionAt("mercury", 0L);
        assertNotEquals(0.0D, mercury.ascendingNodeLongitudeRadians());
        assertTrue(position.isFinite());
        assertTrue(CelestialSystem.orbitalPlaneNormal("mercury").isFinite());
    }

    @Test
    void moonPositionAndPlaneNormalShareItsRotatedParentFrame() {
        long gameTime = 62_000L;
        var terra = CelestialSystem.positionAt("terra", gameTime);
        var luna = CelestialSystem.positionAt("luna", gameTime);
        var relative = luna.subtract(terra);
        var normal = CelestialSystem.orbitalPlaneNormal("luna");
        double dot = relative.x() * normal.x()
                + relative.y() * normal.y()
                + relative.z() * normal.z();
        assertEquals(0.0D, dot, 1.0E-6D);
        assertEquals(Math.toDegrees(CelestialSystem.findBody("luna").orElseThrow().inclinationRadians()),
                CelestialSystem.orbitalPlaneAngleDegrees("terra", "luna"), 1.0E-7D);
    }

    @Test
    void invalidOrbitProfileTargetFallsBackToTerra() {
        assertArrayEquals(
                CelestialSystem.orbitProfileRows("terra"),
                CelestialSystem.orbitProfileRows("not-a-body"));
    }

    @Test
    void targetSelectionCyclesOnlyThroughKnownNonStarBodies() {
        String next = CelestialSystem.nextTargetId("terra");
        assertTrue(CelestialSystem.findBody(next).isPresent());
        assertFalse("sol".equals(next));
        assertEquals("charon", CelestialSystem.nextTargetId("pluto"));
        assertEquals("mercury", CelestialSystem.nextTargetId("makemake"));
        assertEquals("mercury", CelestialSystem.nextTargetId("unknown"));
    }

    @Test
    void navigationPageAlwaysContainsEightRowsAndFiniteCoordinates() {
        String[] rows = CelestialSystem.navigationRows("mars", 123_456L);
        assertEquals(8, rows.length);
        assertTrue(rows[0].contains("SOLAR NAV"));
        assertTrue(rows[1].contains("МАРС"));
        assertEquals("RANGE NO LINK", rows[6]);
        assertTrue(CelestialSystem.positionAt("pluto", 9_876_543L).isFinite());
    }

    @Test
    void surfaceMapUsesSavedTerrainEpochButDeepSpaceMapUsesLiveEphemeris() {
        long epoch = 12_000L;
        long now = 98_000L;
        assertEquals(epoch, CelestialSystem.mapTime(true, epoch, now, false));
        assertEquals(now, CelestialSystem.mapTime(true, epoch, now, true));
        assertEquals(now, CelestialSystem.mapTime(false, epoch, now, false));
    }

    @Test
    void solarMapShowsTheSelectedTarget() {
        String[] rows = CelestialSystem.orbitalMapRows("terra", 321_000L);
        assertEquals(8, rows.length);
        assertEquals("-- SOLAR MAP --", rows[0]);
        assertTrue(rows[1].startsWith("|") && rows[5].endsWith("|"));
        assertEquals("TARGET ТЕРРА", rows[6]);
        assertEquals("SHIP NO LINK", rows[7]);
    }

    @Test
    void solarMapPlotsTheCraftWhenTelemetryIsAvailable() {
        CelestialSystem.Position craft = new CelestialSystem.Position(21_000.0D, 0.0D, -18_000.0D);
        String[] rows = CelestialSystem.orbitalMapRows("terra", 321_000L, craft);

        assertEquals("@ SHIP / SHIFT ZOOM", rows[7]);
        assertTrue(java.util.Arrays.stream(rows, 1, 6).anyMatch(row -> row.indexOf('@') >= 0));
    }

    @Test
    void solarMapZoomRecentresTheSelectedBody() {
        String[] rows = CelestialSystem.orbitalMapRows("jupiter", 123L, null, 2);

        assertEquals(8, rows.length);
        assertEquals("-- SOLAR MAP x4 --", rows[0]);
        assertEquals('J', rows[3].charAt(10));
        assertEquals("TARGET ЮПИТЕР", rows[6]);
        assertEquals("SHIP NO LINK", rows[7]);
    }

    @Test
    void maximumSolarMapZoomSeparatesTheMajorJupiterMoons() {
        String[] rows = CelestialSystem.orbitalMapRows("jupiter", 123L, null, 4);
        String map = String.join("", java.util.Arrays.copyOfRange(rows, 1, 6));

        assertEquals("-- SOLAR MAP x16 --", rows[0]);
        assertTrue(map.contains("o"), "Io should be visible at local-system zoom");
        assertTrue(map.contains("e"), "Europa should be visible at local-system zoom");
        assertTrue(map.contains("g"), "Ganymede should be visible at local-system zoom");
        assertTrue(map.contains("k"), "Callisto should be visible at local-system zoom");
    }

    @Test
    void solarMapZoomIsClampedToTheSupportedRange() {
        assertEquals(0, CelestialSystem.clampSolarMapZoom(-10));
        assertEquals(4, CelestialSystem.clampSolarMapZoom(100));
        assertEquals("x1", CelestialSystem.solarMapZoomLabel(-1));
        assertEquals("x16", CelestialSystem.solarMapZoomLabel(99));
    }

    @Test
    void navigationPageShowsRangeWhenCraftCoordinatesAreAvailable() {
        CelestialSystem.Position craft = new CelestialSystem.Position(0.0D, 0.0D, 0.0D);
        String[] rows = CelestialSystem.navigationRows("terra", 321_000L, craft);

        assertTrue(rows[6].startsWith("RANGE "));
        assertFalse(rows[6].contains("NO LINK"));
    }

    @Test
    void unknownNavigationTargetFallsBackToTerra() {
        assertArrayEquals(
                CelestialSystem.navigationRows("terra", 12_345L),
                CelestialSystem.navigationRows("missing-body", 12_345L));
    }
}
