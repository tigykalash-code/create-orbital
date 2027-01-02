package dev.tigykalash.createorbital.space;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ThermalProtectionSimulationTest {
    @Test
    void hullDamageRequiresDenseAirAndEntrySpeed() {
        assertEquals(0.0D, ThermalProtectionSimulation.hullExposureRate(0.0D, 100.0D));
        assertEquals(0.0D, ThermalProtectionSimulation.hullExposureRate(1.0D, 20.0D));
        assertTrue(ThermalProtectionSimulation.hullExposureRate(1.0D, 100.0D)
                > ThermalProtectionSimulation.hullExposureRate(0.1D, 100.0D));
    }

    @Test
    void faceIncidenceControlsAerodynamicHeating() {
        double frontal = ThermalProtectionSimulation.hullExposureRate(1.0D, 100.0D, 1.0D);
        double angled = ThermalProtectionSimulation.hullExposureRate(1.0D, 100.0D, 0.5D);
        assertTrue(frontal > angled);
        assertEquals(0.0D, ThermalProtectionSimulation.hullExposureRate(1.0D, 100.0D, 0.0D));
    }

    @Test
    void exposedHullAccumulatesDamageAndEventuallyFails() {
        double exposure = 0.0D;
        for (int i = 0; i < 40; i++)
            exposure = ThermalProtectionSimulation.nextExposure(exposure, 1.0D, 100.0D, 0.25D);
        assertTrue(ThermalProtectionSimulation.shouldBreakHull(exposure));
    }

    @Test
    void obliqueSurfaceHeatsMoreSlowlyThanFrontalSurface() {
        double frontal = ThermalProtectionSimulation.nextExposure(0.0D, 1.0D, 100.0D, 1.0D, 0.5D);
        double side = ThermalProtectionSimulation.nextExposure(0.0D, 1.0D, 100.0D, 0.25D, 0.5D);
        assertTrue(frontal > side);
    }

    @Test
    void leavingAtmosphereStopsAccumulation() {
        assertEquals(1.0D, ThermalProtectionSimulation.nextExposure(1.0D, 0.0D, 100.0D, 0.25D));
    }

    @Test
    void parachuteAddsAerodynamicDecelerationOnlyInAir() {
        assertEquals(0.0D, ThermalProtectionSimulation.parachuteDeceleration(0.0D, 100.0D, 1.0D));
        assertTrue(ThermalProtectionSimulation.parachuteDeceleration(1.0D, 100.0D, 1.0D) > 0.0D);
        assertTrue(ThermalProtectionSimulation.parachuteDeceleration(1.0D, 100.0D, 2.0D)
                > ThermalProtectionSimulation.parachuteDeceleration(1.0D, 100.0D, 1.0D));
        assertTrue(ThermalProtectionSimulation.parachuteDeceleration(1.0D, 10_000.0D, 4.0D)
                <= ThermalProtectionSimulation.MAX_PARACHUTE_DECELERATION);
    }

    @Test
    void thermalShieldAblatesMoreSlowlyThanBareHull() {
        double bareRate = ThermalProtectionSimulation.hullExposureRate(1.0D, 100.0D, 1.0D);
        double shieldRate = ThermalProtectionSimulation.shieldWearRate(1.0D, 100.0D, 1.0D);
        assertTrue(shieldRate > 0.0D);
        assertTrue(shieldRate < bareRate);

        double wear = 0.0D;
        for (int i = 0; i < 500; i++)
            wear = ThermalProtectionSimulation.nextShieldWear(wear, 1.0D, 100.0D, 1.0D, 0.25D);
        assertTrue(ThermalProtectionSimulation.shouldFailShield(wear));
    }

    @Test
    void shieldDoesNotWearInVacuumOrOnUnexposedFaces() {
        assertEquals(0.0D, ThermalProtectionSimulation.shieldWearRate(0.0D, 100.0D, 1.0D));
        assertEquals(0.0D, ThermalProtectionSimulation.shieldWearRate(1.0D, 100.0D, 0.0D));
        assertEquals(2.0D,
                ThermalProtectionSimulation.nextShieldWear(2.0D, 1.0D, 100.0D, 1.0D, Double.NaN));
    }

    @Test
    void parachuteTearsWhenDynamicPressureIsTooHigh() {
        assertFalse(ThermalProtectionSimulation.shouldTearParachute(0.0D, 500.0D));
        assertFalse(ThermalProtectionSimulation.shouldTearParachute(0.1D, 100.0D));
        assertTrue(ThermalProtectionSimulation.shouldTearParachute(1.0D, 150.0D));
        assertTrue(ThermalProtectionSimulation.shouldTearParachute(100.0D, 20.0D));
    }

    @Test
    void entryAndSonicEffectsNeedAirAndSufficientSpeed() {
        assertFalse(ThermalProtectionSimulation.shouldRenderEntryEffects(0.0D, 100.0D));
        assertFalse(ThermalProtectionSimulation.shouldRenderEntryEffects(1.0D, 10.0D));
        assertTrue(ThermalProtectionSimulation.shouldRenderEntryEffects(0.1D, 100.0D));
        assertFalse(ThermalProtectionSimulation.shouldCreateSonicShockwave(0.0D, 120.0D));
        assertFalse(ThermalProtectionSimulation.shouldCreateSonicShockwave(1.0D, 50.0D));
        assertTrue(ThermalProtectionSimulation.shouldCreateSonicShockwave(0.1D, 100.0D));
    }

    @Test
    void invalidInputsStayFinite() {
        assertEquals(0.0D, ThermalProtectionSimulation.hullExposureRate(Double.NaN, Double.POSITIVE_INFINITY));
        assertEquals(0.0D, ThermalProtectionSimulation.parachuteDeceleration(Double.NaN, 100.0D, 1.0D));
        assertEquals(2.0D, ThermalProtectionSimulation.nextExposure(2.0D, 1.0D, 100.0D, Double.NaN));
    }
}