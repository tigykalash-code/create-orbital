package dev.tigykalash.createorbital.vehicle;

import dev.tigykalash.createorbital.block.CommandCapsuleLayout;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommandCapsuleLayoutTest {
    private static final Direction[] HORIZONTAL = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };

    @Test
    void everyFacingProducesTwentySevenUniqueCells() {
        BlockPos core = new BlockPos(120, 70, -35);

        for (Direction facing : HORIZONTAL) {
            Set<BlockPos> positions = new HashSet<>();
            for (int part = 0; part < 27; part++) {
                positions.add(CommandCapsuleLayout.partPosition(core, part, facing));
            }

            assertEquals(27, positions.size(), "duplicate cells for facing " + facing);
            assertTrue(positions.contains(core), "core cell missing for facing " + facing);
        }
    }

    @Test
    void eachShellCellCanResolveBackToItsCore() {
        BlockPos core = new BlockPos(-21, 95, 44);

        for (Direction facing : HORIZONTAL) {
            for (int part = 0; part < 27; part++) {
                BlockPos partPos = CommandCapsuleLayout.partPosition(core, part, facing);
                assertEquals(core, CommandCapsuleLayout.corePosition(partPos, part, facing),
                        "core lookup failed for part " + part + " facing " + facing);
            }
        }
    }
}
