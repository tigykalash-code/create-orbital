package dev.tigykalash.createorbital.vehicle;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Design-time connector metadata for blueprint validation.
 *
 * Each placement occupies one editor grid cell. Ports describe logical
 * attachment interfaces, not the collision shapes or block capabilities of
 * Create, Aeronautics, Sable, or other mods.
 */
public final class VehiclePartConnectionCatalog {
    public enum ConnectorType {
        STRUCTURAL,
        PROPELLANT
    }

    public record ConnectionPort(VehicleFacing direction, ConnectorType type) {
        public ConnectionPort {
            Objects.requireNonNull(direction, "direction");
            Objects.requireNonNull(type, "type");
        }
    }

    private enum LocalDirection {
        FORWARD, BACKWARD, UP, DOWN, RIGHT, LEFT
    }

    private record LocalPort(LocalDirection direction, ConnectorType type) {
    }

    private record Vector(int x, int y, int z) {
        private Vector opposite() {
            return new Vector(-x, -y, -z);
        }
    }

    private record Basis(Vector forward, Vector up, Vector right) {
    }

    private VehiclePartConnectionCatalog() {
    }

    /**
     * Returns the world-facing ports after applying both facing and roll.
     * Unknown component IDs deliberately receive no inferred connectors.
     */
    public static List<ConnectionPort> portsFor(final VehicleBlueprint.PartPlacement placement) {
        Objects.requireNonNull(placement, "placement");
        final VehiclePartDefinition definition =
                VehiclePartCatalog.find(placement.componentId()).orElse(null);
        if (definition == null) {
            return List.of();
        }

        final Basis basis = basisFor(placement.facing(), placement.rollDegrees());
        final List<ConnectionPort> result = new ArrayList<>();
        for (final LocalPort localPort : localPorts(definition.category())) {
            final Vector direction = switch (localPort.direction()) {
                case FORWARD -> basis.forward();
                case BACKWARD -> basis.forward().opposite();
                case UP -> basis.up();
                case DOWN -> basis.up().opposite();
                case RIGHT -> basis.right();
                case LEFT -> basis.right().opposite();
            };
            result.add(new ConnectionPort(toFacing(direction), localPort.type()));
        }
        return List.copyOf(result);
    }

    private static List<LocalPort> localPorts(final VehiclePartCategory category) {
        final LocalPort structuralForward = port(LocalDirection.FORWARD, ConnectorType.STRUCTURAL);
        final LocalPort structuralBack = port(LocalDirection.BACKWARD, ConnectorType.STRUCTURAL);
        final LocalPort structuralUp = port(LocalDirection.UP, ConnectorType.STRUCTURAL);
        final LocalPort structuralDown = port(LocalDirection.DOWN, ConnectorType.STRUCTURAL);
        final LocalPort structuralRight = port(LocalDirection.RIGHT, ConnectorType.STRUCTURAL);
        final LocalPort structuralLeft = port(LocalDirection.LEFT, ConnectorType.STRUCTURAL);

        return switch (category) {
            case COMMAND_MODULE, ENGINE, ATTITUDE_CONTROL, LANDING_GEAR -> {
                final List<LocalPort> ports = new ArrayList<>();
                ports.add(structuralBack);
                if (category == VehiclePartCategory.ENGINE
                        || category == VehiclePartCategory.ATTITUDE_CONTROL) {
                    ports.add(port(LocalDirection.BACKWARD, ConnectorType.PROPELLANT));
                }
                yield List.copyOf(ports);
            }
            case STRUCTURE -> List.of(structuralForward, structuralBack, structuralUp,
                    structuralDown, structuralRight, structuralLeft);
            case FUEL_TANK -> List.of(
                    structuralForward, structuralBack, structuralUp, structuralDown,
                    structuralRight, structuralLeft,
                    port(LocalDirection.FORWARD, ConnectorType.PROPELLANT),
                    port(LocalDirection.BACKWARD, ConnectorType.PROPELLANT),
                    // An asymmetric service port makes the tank's roll meaningful.
                    port(LocalDirection.UP, ConnectorType.PROPELLANT)
            );
            case DECOUPLER, PAYLOAD -> List.of(structuralForward, structuralBack);
        };
    }

    private static LocalPort port(final LocalDirection direction, final ConnectorType type) {
        return new LocalPort(direction, type);
    }

    private static Basis basisFor(final VehicleFacing facing, final int rollDegrees) {
        final Vector forward = vectorFor(facing);
        final Vector baseUp = (facing == VehicleFacing.UP || facing == VehicleFacing.DOWN)
                ? new Vector(0, 0, -1)
                : new Vector(0, 1, 0);
        final Vector baseRight = cross(forward, baseUp);
        final int roll = Math.floorMod(rollDegrees, 360);
        final Vector up;
        final Vector right;
        switch (roll) {
            case 0 -> {
                up = baseUp;
                right = baseRight;
            }
            case 90 -> {
                up = baseRight;
                right = baseUp.opposite();
            }
            case 180 -> {
                up = baseUp.opposite();
                right = baseRight.opposite();
            }
            case 270 -> {
                up = baseRight.opposite();
                right = baseUp;
            }
            default -> throw new IllegalArgumentException("Roll must be a multiple of 90 degrees.");
        }
        return new Basis(forward, up, right);
    }

    private static Vector vectorFor(final VehicleFacing facing) {
        return switch (facing) {
            case NORTH -> new Vector(0, 0, -1);
            case SOUTH -> new Vector(0, 0, 1);
            case EAST -> new Vector(1, 0, 0);
            case WEST -> new Vector(-1, 0, 0);
            case UP -> new Vector(0, 1, 0);
            case DOWN -> new Vector(0, -1, 0);
        };
    }

    private static Vector cross(final Vector first, final Vector second) {
        return new Vector(
                first.y() * second.z() - first.z() * second.y(),
                first.z() * second.x() - first.x() * second.z(),
                first.x() * second.y() - first.y() * second.x()
        );
    }

    private static VehicleFacing toFacing(final Vector vector) {
        if (vector.equals(new Vector(0, 0, -1))) return VehicleFacing.NORTH;
        if (vector.equals(new Vector(0, 0, 1))) return VehicleFacing.SOUTH;
        if (vector.equals(new Vector(1, 0, 0))) return VehicleFacing.EAST;
        if (vector.equals(new Vector(-1, 0, 0))) return VehicleFacing.WEST;
        if (vector.equals(new Vector(0, 1, 0))) return VehicleFacing.UP;
        if (vector.equals(new Vector(0, -1, 0))) return VehicleFacing.DOWN;
        throw new IllegalStateException("Connector direction is not axis-aligned: " + vector);
    }
}
