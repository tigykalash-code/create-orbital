package dev.tigykalash.createorbital.block;

/**
 * Pure coordinate transforms for the 3x3x3 capsule mesh.
 * This class deliberately has no Minecraft dependencies so its layout can be unit-tested.
 */
public final class CommandCapsuleCoordinates {
    public enum Facing { NORTH, EAST, SOUTH, WEST }

    public record Offset(int x, int y, int z) {
    }

    private CommandCapsuleCoordinates() {
    }

    public static Offset forPart(int part, Facing facing) {
        if (part < 0 || part >= 27) {
            throw new IllegalArgumentException("Capsule part index must be in [0, 26].");
        }
        if (facing == null) {
            throw new NullPointerException("facing");
        }
        int x = part % 3 - 1;
        int z = (part / 3) % 3 - 1;
        int y = part / 9 - 1;
        return switch (facing) {
            case EAST -> new Offset(-z, y, x);
            case SOUTH -> new Offset(-x, y, -z);
            case WEST -> new Offset(z, y, -x);
            default -> new Offset(x, y, z);
        };
    }
}
