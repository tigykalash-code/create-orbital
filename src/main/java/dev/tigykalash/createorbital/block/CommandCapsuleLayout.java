package dev.tigykalash.createorbital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Shared 3x3x3 local-coordinate layout for the capsule's core and 26 shell blocks. */
public final class CommandCapsuleLayout {
    public static final int CORE_PART = 13;

    private CommandCapsuleLayout() {
    }

    public static BlockPos partPosition(BlockPos corePos, int part, Direction facing) {
        CommandCapsuleCoordinates.Offset offset = CommandCapsuleCoordinates.forPart(part, fromDirection(facing));
        return corePos.offset(offset.x(), offset.y(), offset.z());
    }

    public static BlockPos corePosition(BlockPos partPos, int part, Direction facing) {
        CommandCapsuleCoordinates.Offset offset = CommandCapsuleCoordinates.forPart(part, fromDirection(facing));
        return partPos.offset(-offset.x(), -offset.y(), -offset.z());
    }

    private static CommandCapsuleCoordinates.Facing fromDirection(Direction direction) {
        return switch (direction) {
            case EAST -> CommandCapsuleCoordinates.Facing.EAST;
            case SOUTH -> CommandCapsuleCoordinates.Facing.SOUTH;
            case WEST -> CommandCapsuleCoordinates.Facing.WEST;
            default -> CommandCapsuleCoordinates.Facing.NORTH;
        };
    }
}
