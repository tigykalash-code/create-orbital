package dev.tigykalash.createorbital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Shared 3x3x3 local-coordinate layout; the controller is the bottom-centre block. */
public final class CommandCapsuleLayout {
    public static final int CORE_PART = 4;

    private CommandCapsuleLayout() { }

    public static BlockPos partPosition(BlockPos corePos, int part, Direction facing) {
        CommandCapsuleCoordinates.Offset target = CommandCapsuleCoordinates.forPart(part, fromDirection(facing));
        CommandCapsuleCoordinates.Offset core = CommandCapsuleCoordinates.forPart(CORE_PART, fromDirection(facing));
        return corePos.offset(target.x() - core.x(), target.y() - core.y(), target.z() - core.z());
    }

    public static BlockPos corePosition(BlockPos partPos, int part, Direction facing) {
        CommandCapsuleCoordinates.Offset target = CommandCapsuleCoordinates.forPart(part, fromDirection(facing));
        CommandCapsuleCoordinates.Offset core = CommandCapsuleCoordinates.forPart(CORE_PART, fromDirection(facing));
        return partPos.offset(core.x() - target.x(), core.y() - target.y(), core.z() - target.z());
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
