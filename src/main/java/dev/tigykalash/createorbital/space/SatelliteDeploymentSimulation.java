package dev.tigykalash.createorbital.space;

/** Game-scale deployment rules for persistent orbital satellites. */
public final class SatelliteDeploymentSimulation {
    public record OrbitSlot(double x, double y, double z, double radius, double phaseRadians) {
        public boolean isFinite() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                    && Double.isFinite(radius) && Double.isFinite(phaseRadians);
        }
    }

    private SatelliteDeploymentSimulation() {
    }

    /** Direct handheld scan range plus relay-assisted range from local satellites. */
    public static double surveyRangeForRelayCount(int localSatelliteCount) {
        int count = Math.max(0, localSatelliteCount);
        if (count == 0) return 16.0D;
        if (count < 4) return 64.0D;
        return 96.0D;
    }

    public static boolean canDeploy(OrbitalFlightSimulation.Phase phase) {
        return phase == OrbitalFlightSimulation.Phase.LOW_ORBIT
                || phase == OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT;
    }

    public static double orbitRadius(CelestialSystem.Body body) {
        if (body == null || body.isStar() || !body.isLandable() && body.physicalRadius() <= 0.0D) {
            return 0.0D;
        }
        return PlanetVisualScale.radiusFor(body.id(), body.physicalRadius())
                + OrbitalFlightSimulation.launchRequirements(body.id()).altitudeGain() + 32.0D;
    }

    public static OrbitSlot slotFor(
            String bodyId,
            double centerX,
            double centerY,
            double centerZ,
            int sequence
    ) {
        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null || body.isStar()
                || !Double.isFinite(centerX) || !Double.isFinite(centerY) || !Double.isFinite(centerZ)) {
            return new OrbitSlot(0.0D, 0.0D, 0.0D, 0.0D, 0.0D);
        }

        int safeSequence = Math.max(0, sequence);
        double radius = orbitRadius(body);
        double phase = Math.IEEEremainder(
                bodyId.hashCode() * 0.0001D + safeSequence * 2.399963229728653D,
                Math.PI * 2.0D);
        return new OrbitSlot(
                centerX + Math.cos(phase) * radius,
                centerY,
                centerZ + Math.sin(phase) * radius,
                radius,
                phase
        );
    }
}
