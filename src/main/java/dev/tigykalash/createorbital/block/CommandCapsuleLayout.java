package dev.tigykalash.createorbital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Shared 3x3x3 local-coordinate layout for the capsule's core and 26 shell blocks. */
public final class CommandCapsuleLayout {
    public static final int CORE_PART = 13;

    private CommandCapsuleLayout() {
    }

    public static BlockPos partPosition(BlockPos corePos, int part, Direction facing) {
        int x = part % 3 - 1;
        int z = (part / 3) % 3 - 1;
        int y = part / 9 - 1;
        BlockPos offset = switch (facing) {
            case EAST -> new BlockPos(-z, y, x);
            case SOUTH -> new BlockPos(-x, y, -z);
            case WEST -> new BlockPos(z, y, -x);
            default -> new BlockPos(x, y, z);
        };
        return corePos.offset(offset);
    }

    public static BlockPos corePosition(BlockPos partPos, int part, Direction facing) {
        int x = part % 3 - 1;
        int z = (part / 3) % 3 - 1;
        int y = part / 9 - 1;
        BlockPos offset = switch (facing) {
            case EAST -> new BlockPos(-z, y, x);
            case SOUTH -> new BlockPos(-x, y, -z);
            case WEST -> new BlockPos(z, y, -x);
            default -> new BlockPos(x, y, z);
        };
        return partPos.subtract(offset);
    }
}
