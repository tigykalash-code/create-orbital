package dev.tigykalash.createorbital.vehicle;

import dev.tigykalash.createorbital.vehicle.VehicleBlueprint.PartPlacement;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VehicleBlueprintConnectionAnalyzerTest {
    @Test
    void connectsCommandModuleToFuselageThroughOpposingMountPorts() {
        final VehicleBlueprint blueprint = blueprint(
                part(VehiclePartCatalog.COMMAND_MODULE, 0, 0, 0, VehicleFacing.UP, 0),
                part(VehiclePartCatalog.FUSELAGE, 0, -1, 0, VehicleFacing.UP, 0)
        );

        final var report = VehicleBlueprintConnectionAnalyzer.analyze(blueprint);

        assertEquals(1, report.structuralConnectionCount());
        assertEquals(1, report.connectedGroupCount());
        assertTrue(report.unmatchedContacts().isEmpty());
    }

    @Test
    void doesNotTreatTouchingPartsAsConnectedWhenMountPortsFaceAway() {
        final VehicleBlueprint blueprint = blueprint(
                part(VehiclePartCatalog.COMMAND_MODULE, 0, 0, 0, VehicleFacing.UP, 0),
                part(VehiclePartCatalog.ENGINE, 0, -1, 0, VehicleFacing.UP, 0)
        );

        final var report = VehicleBlueprintConnectionAnalyzer.analyze(blueprint);

        assertEquals(0, report.structuralConnectionCount());
        assertEquals(2, report.connectedGroupCount());
        assertEquals(1, report.unmatchedContacts().size());
    }

    @Test
    void detectsMatchingPropellantPortsBetweenTankAndEngine() {
        final VehicleBlueprint blueprint = blueprint(
                part(VehiclePartCatalog.FUEL_TANK, 0, 1, 0, VehicleFacing.UP, 0),
                part(VehiclePartCatalog.ENGINE, 0, 0, 0, VehicleFacing.DOWN, 0)
        );

        final var report = VehicleBlueprintConnectionAnalyzer.analyze(blueprint);

        assertEquals(1, report.structuralConnectionCount());
        assertEquals(1, report.propellantConnectionCount());
        assertEquals(1, report.connectedGroupCount());
    }

    @Test
    void rollRotatesTheAsymmetricTankServicePort() {
        final PartPlacement unrolled = part(
                VehiclePartCatalog.FUEL_TANK, 0, 0, 0, VehicleFacing.NORTH, 0);
        final PartPlacement rolled = part(
                VehiclePartCatalog.FUEL_TANK, 0, 0, 0, VehicleFacing.NORTH, 90);

        final var unrolledPorts = VehiclePartConnectionCatalog.portsFor(unrolled);
        final var rolledPorts = VehiclePartConnectionCatalog.portsFor(rolled);

        assertTrue(unrolledPorts.contains(new VehiclePartConnectionCatalog.ConnectionPort(
                VehicleFacing.UP, VehiclePartConnectionCatalog.ConnectorType.PROPELLANT)));
        assertTrue(rolledPorts.contains(new VehiclePartConnectionCatalog.ConnectionPort(
                VehicleFacing.EAST, VehiclePartConnectionCatalog.ConnectorType.PROPELLANT)));
        assertFalse(rolledPorts.contains(new VehiclePartConnectionCatalog.ConnectionPort(
                VehicleFacing.UP, VehiclePartConnectionCatalog.ConnectorType.PROPELLANT)));
    }

    @Test
    void countsDuplicateOccupiedPositions() {
        final VehicleBlueprint blueprint = blueprint(
                part(VehiclePartCatalog.COMMAND_MODULE, 0, 0, 0, VehicleFacing.UP, 0),
                part(VehiclePartCatalog.FUEL_TANK, 0, 0, 0, VehicleFacing.UP, 0)
        );

        final var report = VehicleBlueprintConnectionAnalyzer.analyze(blueprint);

        assertEquals(1, report.duplicatePositionCount());
        assertEquals(2, report.totalPartCount());
    }

    private static VehicleBlueprint blueprint(final PartPlacement... parts) {
        return new VehicleBlueprint(UUID.randomUUID(), "Connection test", List.of(parts));
    }

    private static PartPlacement part(
            final ComponentId id, final int x, final int y, final int z,
            final VehicleFacing facing, final int roll
    ) {
        return new PartPlacement(id, new BlueprintPosition(x, y, z), facing, 0, roll);
    }
}
