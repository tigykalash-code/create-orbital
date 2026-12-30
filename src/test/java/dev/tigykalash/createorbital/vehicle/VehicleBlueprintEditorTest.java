package dev.tigykalash.createorbital.vehicle;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VehicleBlueprintEditorTest {
    private static final ComponentId COMMAND = VehiclePartCatalog.COMMAND_MODULE;
    private static final ComponentId TANK = VehiclePartCatalog.CREATE_FLUID_TANK;
    private static final ComponentId ENGINE = VehiclePartCatalog.PROPULSION_THRUSTER;

    private static VehicleBlueprint sample() {
        return new VehicleBlueprint(
                UUID.randomUUID(),
                "Editor test",
                List.of(
                        new VehicleBlueprint.PartPlacement(COMMAND, new BlueprintPosition(0, 4, 0), VehicleFacing.UP, 0),
                        new VehicleBlueprint.PartPlacement(TANK, new BlueprintPosition(0, 2, 0), VehicleFacing.UP, 0),
                        new VehicleBlueprint.PartPlacement(ENGINE, new BlueprintPosition(0, 0, 0), VehicleFacing.DOWN, 0)
                )
        );
    }

    @Test
    void addsAndRemovesPartsWithoutMutatingOriginal() {
        final VehicleBlueprint original = sample();
        final VehicleBlueprint added = VehicleBlueprintEditor.add(
                original,
                new VehicleBlueprint.PartPlacement(
                        VehiclePartCatalog.FUSELAGE, new BlueprintPosition(0, 3, 0), VehicleFacing.UP, 0
                )
        );
        assertEquals(3, original.parts().size());
        assertEquals(4, added.parts().size());

        final VehicleBlueprint removed = VehicleBlueprintEditor.remove(added, new BlueprintPosition(0, 3, 0));
        assertEquals(3, removed.parts().size());
        assertEquals(added.id(), removed.id());
    }

    @Test
    void rejectsOccupiedPositions() {
        final VehicleBlueprint original = sample();
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.add(
                original,
                new VehicleBlueprint.PartPlacement(
                        TANK, new BlueprintPosition(0, 4, 0), VehicleFacing.UP, 0
                )
        ));
    }

    @Test
    void removesGroupAtomicallyAndPreservesUnselectedParts() {
        final VehicleBlueprint original = sample();
        final VehicleBlueprint removed = VehicleBlueprintEditor.removeGroup(original,
                List.of(new BlueprintPosition(0, 4, 0), new BlueprintPosition(0, 0, 0)));
        assertEquals(1, removed.parts().size());
        assertEquals(new BlueprintPosition(0, 2, 0), removed.parts().get(0).localPosition());
        assertEquals(3, original.parts().size());
    }

    @Test
    void groupRemovalRejectsEmptyDuplicateAndMissingPositions() {
        final VehicleBlueprint original = sample();
        final BlueprintPosition present = new BlueprintPosition(0, 4, 0);
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.removeGroup(original, List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.removeGroup(original, List.of(present, present)));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.removeGroup(original, List.of(new BlueprintPosition(9, 9, 9))));
    }

    @Test
    void movesPartsAndRejectsOccupiedDestination() {
        final VehicleBlueprint original = sample();
        final VehicleBlueprint moved = VehicleBlueprintEditor.move(
                original, new BlueprintPosition(0, 2, 0), new BlueprintPosition(1, 2, 0)
        );
        assertTrue(moved.parts().stream().anyMatch(p -> p.localPosition().equals(new BlueprintPosition(1, 2, 0))));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.move(
                original, new BlueprintPosition(0, 2, 0), new BlueprintPosition(0, 4, 0)
        ));
    }

    @Test
    void mirrorsGroupAcrossXAndZAndPreservesStage() {
        final BlueprintPosition pivot = new BlueprintPosition(0, 0, 0);
        final VehicleBlueprint original = new VehicleBlueprint(UUID.randomUUID(), "Mirror test", List.of(
                new VehicleBlueprint.PartPlacement(COMMAND, pivot, VehicleFacing.UP, 0),
                new VehicleBlueprint.PartPlacement(TANK, new BlueprintPosition(2, 0, 1), VehicleFacing.EAST, 1, 90),
                new VehicleBlueprint.PartPlacement(ENGINE, new BlueprintPosition(0, 1, 2), VehicleFacing.NORTH, 2)
        ));
        final VehicleBlueprint mirroredX = VehicleBlueprintEditor.mirrorGroup(original,
                List.of(pivot, new BlueprintPosition(2, 0, 1)), pivot, "x");
        assertEquals(new BlueprintPosition(-2, 0, 1), mirroredX.parts().get(1).localPosition());
        assertEquals(VehicleFacing.WEST, mirroredX.parts().get(1).facing());
        assertEquals(270, mirroredX.parts().get(1).rollDegrees());
        assertEquals(1, mirroredX.parts().get(1).stageIndex());

        final VehicleBlueprint mirroredZ = VehicleBlueprintEditor.mirrorGroup(original,
                List.of(pivot, new BlueprintPosition(0, 1, 2)), pivot, "z");
        assertEquals(new BlueprintPosition(0, 1, -2), mirroredZ.parts().get(2).localPosition());
        assertEquals(VehicleFacing.SOUTH, mirroredZ.parts().get(2).facing());
        assertEquals(new BlueprintPosition(0, 1, 2), original.parts().get(2).localPosition());
    }

    @Test
    void groupMirroringRejectsInvalidAxisPivotCollisionsAndBounds() {
        final BlueprintPosition pivot = new BlueprintPosition(0, 0, 0);
        final VehicleBlueprint collision = new VehicleBlueprint(UUID.randomUUID(), "Mirror collision", List.of(
                new VehicleBlueprint.PartPlacement(COMMAND, pivot, VehicleFacing.UP, 0),
                new VehicleBlueprint.PartPlacement(TANK, new BlueprintPosition(1, 0, 0), VehicleFacing.EAST, 0),
                new VehicleBlueprint.PartPlacement(ENGINE, new BlueprintPosition(-1, 0, 0), VehicleFacing.WEST, 0)
        ));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.mirrorGroup(
                collision, List.of(pivot, new BlueprintPosition(1, 0, 0)), pivot, "x"));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.mirrorGroup(
                collision, List.of(new BlueprintPosition(1, 0, 0)), pivot, "x"));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.mirrorGroup(
                collision, List.of(pivot), pivot, "y"));

        final BlueprintPosition edgePivot = new BlueprintPosition(64, 0, 0);
        final VehicleBlueprint edge = new VehicleBlueprint(UUID.randomUUID(), "Mirror edge", List.of(
                new VehicleBlueprint.PartPlacement(COMMAND, edgePivot, VehicleFacing.UP, 0),
                new VehicleBlueprint.PartPlacement(TANK, new BlueprintPosition(-64, 0, 0), VehicleFacing.EAST, 0)
        ));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.mirrorGroup(
                edge, List.of(edgePivot, new BlueprintPosition(-64, 0, 0)), edgePivot, "x"));
    }

    @Test
    void replacesEntireBlueprintSnapshotAndPreservesBlueprintIdentity() {
        final VehicleBlueprint original = sample();
        final List<VehicleBlueprint.PartPlacement> replacement = List.of(
                new VehicleBlueprint.PartPlacement(COMMAND, new BlueprintPosition(2, 5, 0), VehicleFacing.UP, 0, 90),
                new VehicleBlueprint.PartPlacement(ENGINE, new BlueprintPosition(2, 4, 0), VehicleFacing.DOWN, 1, 180)
        );
        final VehicleBlueprint updated = VehicleBlueprintEditor.replaceAll(original, replacement);

        assertEquals(original.id(), updated.id());
        assertEquals(original.name(), updated.name());
        assertEquals(replacement, updated.parts());
        assertEquals(3, original.parts().size());
    }

    @Test
    void replaceAllRejectsDuplicatePositionsOutOfBoundsAndInvalidStages() {
        final VehicleBlueprint original = sample();
        final BlueprintPosition same = new BlueprintPosition(0, 0, 0);
        final VehicleBlueprint.PartPlacement first =
                new VehicleBlueprint.PartPlacement(COMMAND, same, VehicleFacing.UP, 0);
        final VehicleBlueprint.PartPlacement duplicate =
                new VehicleBlueprint.PartPlacement(ENGINE, same, VehicleFacing.DOWN, 1);
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.replaceAll(original, List.of(first, duplicate)));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.replaceAll(original, List.of(
                        new VehicleBlueprint.PartPlacement(COMMAND, new BlueprintPosition(65, 0, 0), VehicleFacing.UP, 0))));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.replaceAll(original, List.of(
                        new VehicleBlueprint.PartPlacement(COMMAND, same, VehicleFacing.UP, 8))));
    }

    @Test
    void duplicatesGroupAndPreservesOrientationAndStage() {
        final BlueprintPosition commandPosition = new BlueprintPosition(0, 4, 0);
        final BlueprintPosition tankPosition = new BlueprintPosition(0, 2, 0);
        final VehicleBlueprint withRoll = VehicleBlueprintEditor.setRoll(sample(), commandPosition, 180);
        final VehicleBlueprint withStage = VehicleBlueprintEditor.setStage(withRoll, tankPosition, 2);
        final VehicleBlueprint duplicated = VehicleBlueprintEditor.duplicateGroup(withStage,
                List.of(commandPosition, tankPosition), 2, 0, 0);
        assertEquals(5, duplicated.parts().size());
        assertEquals(new BlueprintPosition(2, 4, 0), duplicated.parts().get(3).localPosition());
        assertEquals(new BlueprintPosition(2, 2, 0), duplicated.parts().get(4).localPosition());
        assertEquals(180, duplicated.parts().get(3).rollDegrees());
        assertEquals(VehicleFacing.UP, duplicated.parts().get(4).facing());
        assertEquals(2, duplicated.parts().get(4).stageIndex());
        assertEquals(3, withStage.parts().size());
    }

    @Test
    void groupDuplicationRejectsZeroOffsetOccupiedCellsAndInvalidSources() {
        final VehicleBlueprint original = sample();
        final BlueprintPosition present = new BlueprintPosition(0, 4, 0);
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.duplicateGroup(original, List.of(present), 0, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.duplicateGroup(original, List.of(present), 0, -2, 0));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.duplicateGroup(original, List.of(present), 0, 61, 0));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.duplicateGroup(original, List.of(new BlueprintPosition(9, 9, 9)), 1, 0, 0));
    }

    @Test
    void translatesGroupAtomicallyThroughItsOwnOldCells() {
        final VehicleBlueprint original = sample();
        final VehicleBlueprint moved = VehicleBlueprintEditor.translateGroup(original,
                List.of(new BlueprintPosition(0, 4, 0), new BlueprintPosition(0, 2, 0)), 0, -1, 0);
        assertTrue(moved.parts().stream().anyMatch(p -> p.localPosition().equals(new BlueprintPosition(0, 3, 0))));
        assertTrue(moved.parts().stream().anyMatch(p -> p.localPosition().equals(new BlueprintPosition(0, 1, 0))));
        assertEquals(new BlueprintPosition(0, 0, 0), moved.parts().get(2).localPosition());
        assertEquals(new BlueprintPosition(0, 4, 0), original.parts().get(0).localPosition());
    }

    @Test
    void groupTranslationRejectsCollisionWithUnselectedPartAndOutOfBounds() {
        final VehicleBlueprint original = sample();
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.translateGroup(original,
                List.of(new BlueprintPosition(0, 4, 0)), 0, -4, 0));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.translateGroup(original,
                List.of(new BlueprintPosition(0, 4, 0)), 0, 61, 0));
    }
    @Test
    void assignsStageToGroupAtomicallyAndPreservesOtherProperties() {
        final VehicleBlueprint original = sample();
        final BlueprintPosition commandPosition = new BlueprintPosition(0, 4, 0);
        final BlueprintPosition enginePosition = new BlueprintPosition(0, 0, 0);
        final VehicleBlueprint rolled = VehicleBlueprintEditor.setRoll(original, enginePosition, 90);
        final VehicleBlueprint updated = VehicleBlueprintEditor.setStageGroup(rolled,
                List.of(commandPosition, enginePosition), 3);
        assertEquals(3, updated.parts().get(0).stageIndex());
        assertEquals(3, updated.parts().get(2).stageIndex());
        assertEquals(90, updated.parts().get(2).rollDegrees());
        assertEquals(0, updated.parts().get(1).stageIndex());
        assertEquals(0, original.parts().get(0).stageIndex());
    }

    @Test
    void groupStageRejectsMissingDuplicateAndInvalidStage() {
        final VehicleBlueprint original = sample();
        final BlueprintPosition present = new BlueprintPosition(0, 4, 0);
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.setStageGroup(
                original, List.of(present, present), 2));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.setStageGroup(
                original, List.of(new BlueprintPosition(9, 9, 9)), 2));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.setStageGroup(
                original, List.of(present), 8));
    }

    @Test
    void rotatesGroupAroundSelectedPivotAndPreservesOrientation() {
        final BlueprintPosition pivot = new BlueprintPosition(0, 0, 0);
        final VehicleBlueprint original = new VehicleBlueprint(UUID.randomUUID(), "Rotation test", List.of(
                new VehicleBlueprint.PartPlacement(COMMAND, pivot, VehicleFacing.UP, 0),
                new VehicleBlueprint.PartPlacement(TANK, new BlueprintPosition(1, 0, 0), VehicleFacing.NORTH, 1),
                new VehicleBlueprint.PartPlacement(ENGINE, new BlueprintPosition(0, 0, 1), VehicleFacing.DOWN, 2)
        ));
        final VehicleBlueprint rotated = VehicleBlueprintEditor.rotateGroupAroundY(original,
                List.of(pivot, new BlueprintPosition(1, 0, 0), new BlueprintPosition(0, 0, 1)), pivot, 1);

        assertEquals(pivot, rotated.parts().get(0).localPosition());
        assertEquals(270, rotated.parts().get(0).rollDegrees());
        assertEquals(new BlueprintPosition(0, 0, 1), rotated.parts().get(1).localPosition());
        assertEquals(VehicleFacing.EAST, rotated.parts().get(1).facing());
        assertEquals(new BlueprintPosition(-1, 0, 0), rotated.parts().get(2).localPosition());
        assertEquals(VehicleFacing.DOWN, rotated.parts().get(2).facing());
        assertEquals(90, rotated.parts().get(2).rollDegrees());
        assertEquals(new BlueprintPosition(1, 0, 0), original.parts().get(1).localPosition());
    }

    @Test
    void groupRotationRejectsInvalidPivotCollisionsAndOutOfBounds() {
        final BlueprintPosition pivot = new BlueprintPosition(0, 0, 0);
        final VehicleBlueprint collision = new VehicleBlueprint(UUID.randomUUID(), "Collision test", List.of(
                new VehicleBlueprint.PartPlacement(COMMAND, pivot, VehicleFacing.UP, 0),
                new VehicleBlueprint.PartPlacement(TANK, new BlueprintPosition(1, 0, 0), VehicleFacing.NORTH, 0),
                new VehicleBlueprint.PartPlacement(ENGINE, new BlueprintPosition(0, 0, 1), VehicleFacing.DOWN, 0)
        ));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.rotateGroupAroundY(
                collision, List.of(pivot, new BlueprintPosition(1, 0, 0)), pivot, 1));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.rotateGroupAroundY(
                collision, List.of(new BlueprintPosition(1, 0, 0)), pivot, 1));

        final BlueprintPosition edgePivot = new BlueprintPosition(64, 0, 64);
        final VehicleBlueprint edge = new VehicleBlueprint(UUID.randomUUID(), "Edge test", List.of(
                new VehicleBlueprint.PartPlacement(COMMAND, edgePivot, VehicleFacing.UP, 0),
                new VehicleBlueprint.PartPlacement(TANK, new BlueprintPosition(64, 0, 63), VehicleFacing.NORTH, 0)
        ));
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.rotateGroupAroundY(
                edge, List.of(edgePivot, new BlueprintPosition(64, 0, 63)), edgePivot, 1));
    }

    @Test
    void changesFacingAndStage() {
        final VehicleBlueprint rotated = VehicleBlueprintEditor.setFacing(
                sample(), new BlueprintPosition(0, 0, 0), VehicleFacing.NORTH
        );
        assertEquals(VehicleFacing.NORTH, rotated.parts().get(2).facing());

        final VehicleBlueprint staged = VehicleBlueprintEditor.setStage(
                rotated, new BlueprintPosition(0, 0, 0), 2
        );
        assertEquals(2, staged.parts().get(2).stageIndex());
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.setStage(
                staged, new BlueprintPosition(0, 0, 0), 8
        ));
    }

    @Test
    void changesRollAndPreservesItAcrossOtherEdits() {
        final VehicleBlueprint original = sample();
        final BlueprintPosition enginePosition = new BlueprintPosition(0, 0, 0);
        final VehicleBlueprint rolled = VehicleBlueprintEditor.setRoll(original, enginePosition, 90);
        assertEquals(90, rolled.parts().get(2).rollDegrees());
        assertEquals(0, original.parts().get(2).rollDegrees());

        final VehicleBlueprint moved = VehicleBlueprintEditor.move(
                rolled, enginePosition, new BlueprintPosition(1, 0, 0));
        assertEquals(90, moved.parts().get(2).rollDegrees());

        final VehicleBlueprint reoriented = VehicleBlueprintEditor.setFacing(
                moved, new BlueprintPosition(1, 0, 0), VehicleFacing.NORTH);
        assertEquals(90, reoriented.parts().get(2).rollDegrees());

        final VehicleBlueprint restaged = VehicleBlueprintEditor.setStage(
                reoriented, new BlueprintPosition(1, 0, 0), 1);
        assertEquals(90, restaged.parts().get(2).rollDegrees());
    }

    @Test
    void normalizesAndValidatesRollInQuarterTurns() {
        final BlueprintPosition position = new BlueprintPosition(0, 0, 0);
        final VehicleBlueprint wrapped = VehicleBlueprintEditor.setRoll(sample(), position, 360);
        assertEquals(0, wrapped.parts().get(2).rollDegrees());
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.setRoll(sample(), position, 45));
    }

    @Test
    void clearRemovesAllPartsButPreservesBlueprintIdentity() {
        final VehicleBlueprint original = sample();
        final VehicleBlueprint cleared = VehicleBlueprintEditor.clear(original);
        assertTrue(cleared.parts().isEmpty());
        assertEquals(original.id(), cleared.id());
        assertEquals(original.name(), cleared.name());
    }

    @Test
    void componentSettingsAreValidatedAndPreservedAcrossBlueprintEdits() {
        final VehicleBlueprint base = sample();
        final BlueprintPosition engine = new BlueprintPosition(0, 0, 0);
        final BlueprintPosition tank = new BlueprintPosition(0, 2, 0);
        final BlueprintPosition decoupler = new BlueprintPosition(1, 1, 0);
        VehicleBlueprint configured = VehicleBlueprintEditor.add(base,
                new VehicleBlueprint.PartPlacement(VehiclePartCatalog.DECOUPLER,
                        decoupler, VehicleFacing.DOWN, 1));
        configured = VehicleBlueprintEditor.setThrustLimit(configured, engine, 65);
        configured = VehicleBlueprintEditor.setFuelFill(configured, tank, 40);
        configured = VehicleBlueprintEditor.setSeparationDelay(configured, decoupler, 25);

        VehicleBlueprint moved = VehicleBlueprintEditor.move(configured, engine,
                new BlueprintPosition(1, 0, 0));
        assertEquals(65, moved.parts().stream()
                .filter(p -> p.localPosition().equals(new BlueprintPosition(1, 0, 0)))
                .findFirst().orElseThrow().thrustLimitPercent());

        VehicleBlueprint duplicated = VehicleBlueprintEditor.duplicateGroup(moved,
                List.of(new BlueprintPosition(1, 0, 0), tank, decoupler), 3, 0, 0);
        assertEquals(65, duplicated.parts().stream()
                .filter(p -> p.localPosition().equals(new BlueprintPosition(4, 0, 0)))
                .findFirst().orElseThrow().thrustLimitPercent());
        assertEquals(40, duplicated.parts().stream()
                .filter(p -> p.localPosition().equals(new BlueprintPosition(3, 2, 0)))
                .findFirst().orElseThrow().fuelFillPercent());
        assertEquals(25, duplicated.parts().stream()
                .filter(p -> p.localPosition().equals(new BlueprintPosition(4, 1, 0)))
                .findFirst().orElseThrow().separationDelayTicks());

        VehicleBlueprint movedGroup = VehicleBlueprintEditor.translateGroup(duplicated,
                List.of(new BlueprintPosition(4, 0, 0), new BlueprintPosition(3, 2, 0),
                        new BlueprintPosition(4, 1, 0)), 0, 2, 0);
        assertEquals(65, movedGroup.parts().stream()
                .filter(p -> p.localPosition().equals(new BlueprintPosition(4, 2, 0)))
                .findFirst().orElseThrow().thrustLimitPercent());
        assertEquals(40, movedGroup.parts().stream()
                .filter(p -> p.localPosition().equals(new BlueprintPosition(3, 4, 0)))
                .findFirst().orElseThrow().fuelFillPercent());
        assertEquals(25, movedGroup.parts().stream()
                .filter(p -> p.localPosition().equals(new BlueprintPosition(4, 3, 0)))
                .findFirst().orElseThrow().separationDelayTicks());
    }

    @Test
    void componentSettingsRejectUnsupportedPartsAndOutOfRangeValues() {
        final VehicleBlueprint blueprint = sample();
        final BlueprintPosition command = new BlueprintPosition(0, 4, 0);
        final BlueprintPosition engine = new BlueprintPosition(0, 0, 0);
        final BlueprintPosition tank = new BlueprintPosition(0, 2, 0);
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.setThrustLimit(blueprint, command, 50));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.setFuelFill(blueprint, command, 50));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.setSeparationDelay(blueprint, engine, 5));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.setThrustLimit(blueprint, engine, 101));
        assertThrows(IllegalArgumentException.class,
                () -> VehicleBlueprintEditor.setFuelFill(blueprint, tank, -1));
    }

    @Test
    void rejectsCoordinatesOutsideBuildVolume() {
        assertThrows(IllegalArgumentException.class, () -> VehicleBlueprintEditor.add(
                sample(),
                new VehicleBlueprint.PartPlacement(
                        TANK, new BlueprintPosition(65, 0, 0), VehicleFacing.UP, 0
                )
        ));
    }
}
