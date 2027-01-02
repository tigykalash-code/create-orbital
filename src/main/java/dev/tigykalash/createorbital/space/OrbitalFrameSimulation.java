package dev.tigykalash.createorbital.space;

/**
 * Pure mathematical operations for switching between static planetary surface
 * anchors and moving inertial orbital coordinates. Kept free of Minecraft and
 * rendering dependencies so the coordinate conversions are unit-testable.
 */
public final class OrbitalFrameSimulation {
    public record Kinematics(OrbitalMechanicsSimulation.Vector3 position,
                             OrbitalMechanicsSimulation.Vector3 velocity) {
        public Kinematics {
            if (position == null || velocity == null
                    || !position.isFinite() || !velocity.isFinite()) {
                throw new IllegalArgumentException("Kinematics must be finite");
            }
        }
    }

    private OrbitalFrameSimulation() { }

    public static Kinematics surfaceToInertial(
            OrbitalMechanicsSimulation.Vector3 surfacePosition,
            OrbitalMechanicsSimulation.Vector3 surfaceAnchor,
            OrbitalMechanicsSimulation.Vector3 movingBodyCentre,
            OrbitalMechanicsSimulation.Vector3 surfaceRelativeVelocity,
            OrbitalMechanicsSimulation.Vector3 bodyOrbitalVelocity) {
        requireFinite(surfacePosition, surfaceAnchor, movingBodyCentre,
                surfaceRelativeVelocity, bodyOrbitalVelocity);
        OrbitalMechanicsSimulation.Vector3 position =
                surfacePosition.subtract(surfaceAnchor).add(movingBodyCentre);
        OrbitalMechanicsSimulation.Vector3 velocity =
                surfaceRelativeVelocity.add(bodyOrbitalVelocity);
        return new Kinematics(position, velocity);
    }

    public static Kinematics inertialToSurface(
            OrbitalMechanicsSimulation.Vector3 inertialPosition,
            OrbitalMechanicsSimulation.Vector3 surfaceAnchor,
            OrbitalMechanicsSimulation.Vector3 movingBodyCentre,
            OrbitalMechanicsSimulation.Vector3 inertialVelocity,
            OrbitalMechanicsSimulation.Vector3 bodyOrbitalVelocity) {
        requireFinite(inertialPosition, surfaceAnchor, movingBodyCentre,
                inertialVelocity, bodyOrbitalVelocity);
        OrbitalMechanicsSimulation.Vector3 position =
                inertialPosition.subtract(movingBodyCentre).add(surfaceAnchor);
        OrbitalMechanicsSimulation.Vector3 velocity =
                inertialVelocity.subtract(bodyOrbitalVelocity);
        return new Kinematics(position, velocity);
    }

    /** Add a parent's translational velocity to a satellite's local orbital velocity. */
    public static OrbitalMechanicsSimulation.Vector3 composeNestedVelocity(
            OrbitalMechanicsSimulation.Vector3 parentVelocity,
            OrbitalMechanicsSimulation.Vector3 localOrbitalVelocity) {
        requireFinite(parentVelocity, localOrbitalVelocity);
        return parentVelocity.add(localOrbitalVelocity);
    }

    /** Centred finite difference, with positions in world units and time in ticks. */
    public static OrbitalMechanicsSimulation.Vector3 finiteDifferenceVelocity(
            OrbitalMechanicsSimulation.Vector3 before,
            OrbitalMechanicsSimulation.Vector3 after,
            double elapsedTicks) {
        requireFinite(before, after);
        if (!Double.isFinite(elapsedTicks) || elapsedTicks <= 0.0D) {
            return new OrbitalMechanicsSimulation.Vector3(0.0D, 0.0D, 0.0D);
        }
        return after.subtract(before).multiply(20.0D / elapsedTicks);
    }

    private static void requireFinite(OrbitalMechanicsSimulation.Vector3... vectors) {
        for (OrbitalMechanicsSimulation.Vector3 vector : vectors) {
            if (vector == null || !vector.isFinite()) {
                throw new IllegalArgumentException("Coordinate frame values must be finite");
            }
        }
    }
}
