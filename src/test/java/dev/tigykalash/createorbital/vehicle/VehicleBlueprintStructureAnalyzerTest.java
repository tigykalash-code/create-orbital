package dev.tigykalash.createorbital.vehicle;

import dev.tigykalash.createorbital.vehicle.VehicleBlueprint.PartPlacement;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VehicleBlueprintStructureAnalyzerTest {
    @Test
    void recognizesFaceAdjacentPartsAsOneGroup() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(), "Connected",
                List.of(
                        part(0, 0, 0),
                        part(1, 0, 0),
                        part(1, 1, 0),
                        part(1, 1, 1)
                )
        );

        final VehicleBlueprintStructureAnalyzer.Report report =
                VehicleBlueprintStructureAnalyzer.analyze(blueprint);

        assertEquals(1, report.connectedGroupCount());
        assertEquals(0, report.detachedPartCount());
        assertEquals(4, report.totalPartCount());
    }

    @Test
    void recognizesSeparateAndDiagonalGroups() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(), "Disconnected",
                List.of(
                        part(0, 0, 0),
                        part(1, 1, 0),
                        part(5, 0, 0),
                        part(5, 1, 0)
                )
        );

        final VehicleBlueprintStructureAnalyzer.Report report =
                VehicleBlueprintStructureAnalyzer.analyze(blueprint);

        assertEquals(3, report.connectedGroupCount());
        assertEquals(2, report.detachedPartCount());
        assertEquals(4, report.totalPartCount());
        assertEquals(2, report.groups().get(0).partCount());
    }

    @Test
    void countsMultiplePartsAtTheSameCoordinateInTheSameGroup() {
        final VehicleBlueprint blueprint = new VehicleBlueprint(
                UUID.randomUUID(), "Duplicate coordinate",
                List.of(part(0, 0, 0), part(0, 0, 0), part(1, 0, 0))
        );

        final VehicleBlueprintStructureAnalyzer.Report report =
                VehicleBlueprintStructureAnalyzer.analyze(blueprint);

        assertEquals(1, report.connectedGroupCount());
        assertEquals(3, report.groups().get(0).partCount());
    }

    @Test
    void handlesEmptyBlueprint() {
        final VehicleBlueprint blueprint =
                new VehicleBlueprint(UUID.randomUUID(), "Empty", List.of());

        final VehicleBlueprintStructureAnalyzer.Report report =
                VehicleBlueprintStructureAnalyzer.analyze(blueprint);

        assertEquals(0, report.connectedGroupCount());
        assertEquals(0, report.detachedPartCount());
    }

    private static PartPlacement part(final int x, final int y, final int z) {
        return new PartPlacement(
                VehiclePartCatalog.FUSELAGE,
                new BlueprintPosition(x, y, z),
                VehicleFacing.NORTH,
                0
        );
    }
}
