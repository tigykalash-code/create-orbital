package dev.tigykalash.createorbital.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlanetVisualMathTest {
    @Test
    void planetAppearsSmallerAtGreaterAltitude() {
        double near = PlanetVisualMath.apparentAngularRadius(120_000.0D, 10_000.0D);
        double far = PlanetVisualMath.apparentAngularRadius(120_000.0D, 1_000_000.0D);
        assertTrue(near > far);
        assertTrue(near > Math.toRadians(60.0D));
    }

    @Test
    void cloudRevealIsSmoothAndBounded() {
        assertEquals(0.0D, PlanetVisualMath.cloudRevealAlpha(-1.0D, 320.0D));
        assertEquals(0.0D, PlanetVisualMath.cloudRevealAlpha(0.0D, 320.0D));
        assertEquals(0.5D, PlanetVisualMath.cloudRevealAlpha(160.0D, 320.0D), 1.0E-9D);
        assertEquals(1.0D, PlanetVisualMath.cloudRevealAlpha(320.0D, 320.0D));
        assertEquals(1.0D, PlanetVisualMath.cloudRevealAlpha(500.0D, 320.0D));
    }

    @Test
    void renderedSphereRadiusShrinksWithAltitude() {
        double near = PlanetVisualMath.renderedRadius(320.0D, 120_000.0D, 10_000.0D);
        double far = PlanetVisualMath.renderedRadius(320.0D, 120_000.0D, 1_000_000.0D);
        assertTrue(near > far);
        assertTrue(near < 320.0D);
    }

    @Test
    void gameScaleVisualPlanetBecomesClearlySmallerByLowOrbit() {
        double aboveClouds = PlanetVisualMath.apparentAngularRadius(120_000.0D, 2_000.0D);
        double lowOrbit = PlanetVisualMath.apparentAngularRadius(120_000.0D, 160_000.0D);

        assertTrue(aboveClouds > Math.toRadians(70.0D));
        assertTrue(lowOrbit < Math.toRadians(40.0D));
        assertTrue(aboveClouds > lowOrbit);
    }

    @Test
    void invalidInputsDoNotProduceNan() {
        assertEquals(0.0D, PlanetVisualMath.apparentAngularRadius(Double.NaN, 100.0D));
        assertEquals(0.0D, PlanetVisualMath.renderedRadius(0.0D, 120_000.0D, 100.0D));
    }
}
