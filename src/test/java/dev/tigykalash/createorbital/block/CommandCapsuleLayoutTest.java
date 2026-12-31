package dev.tigykalash.createorbital.block;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandCapsuleLayoutTest {
    private record Position(int x, int y, int z) {
    }

    @Test
    void everyFacingProducesTwentySevenUniqueCells() {
        Position core = new Position(120, 70, -35);

        for (CommandCapsuleCoordinates.Facing facing : CommandCapsuleCoordinates.Facing.values()) {
            Set<Position> positions = new HashSet<>();
            for (int part = 0; part < 27; part++) {
                CommandCapsuleCoordinates.Offset offset = CommandCapsuleCoordinates.forPart(part, facing);
                positions.add(new Position(core.x() + offset.x(), core.y() + offset.y(), core.z() + offset.z()));
            }

            assertEquals(27, positions.size(), "duplicate cells for facing " + facing);
            assertTrue(positions.contains(core), "core cell missing for facing " + facing);
        }
    }

    @Test
    void eachShellCellCanResolveBackToItsCore() {
        Position core = new Position(-21, 95, 44);

        for (CommandCapsuleCoordinates.Facing facing : CommandCapsuleCoordinates.Facing.values()) {
            for (int part = 0; part < 27; part++) {
                CommandCapsuleCoordinates.Offset offset = CommandCapsuleCoordinates.forPart(part, facing);
                Position partPos = new Position(core.x() + offset.x(), core.y() + offset.y(), core.z() + offset.z());
                Position resolved = new Position(
                        partPos.x() - offset.x(), partPos.y() - offset.y(), partPos.z() - offset.z());
                assertEquals(core, resolved, "core lookup failed for part " + part + " facing " + facing);
            }
        }
    }

    @Test
    void rejectsInvalidPartIndexes() {
        assertThrows(IllegalArgumentException.class,
                () -> CommandCapsuleCoordinates.forPart(-1, CommandCapsuleCoordinates.Facing.NORTH));
        assertThrows(IllegalArgumentException.class,
                () -> CommandCapsuleCoordinates.forPart(27, CommandCapsuleCoordinates.Facing.NORTH));
    }
}
