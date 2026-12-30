package dev.tigykalash.createorbital.vehicle;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;

/**
 * Checks whether touching blueprint components have opposing compatible ports.
 * Connectivity is based only on structural ports; propellant ports are reported
 * separately as a design-time routing hint.
 */
public final class VehicleBlueprintConnectionAnalyzer {
    private static final Offset[] OFFSETS = {
            new Offset(1, 0, 0, VehicleFacing.EAST),
            new Offset(-1, 0, 0, VehicleFacing.WEST),
            new Offset(0, 1, 0, VehicleFacing.UP),
            new Offset(0, -1, 0, VehicleFacing.DOWN),
            new Offset(0, 0, 1, VehicleFacing.SOUTH),
            new Offset(0, 0, -1, VehicleFacing.NORTH)
    };

    private VehicleBlueprintConnectionAnalyzer() {
    }

    public static Report analyze(final VehicleBlueprint blueprint) {
        Objects.requireNonNull(blueprint, "blueprint");
        return analyze(blueprint.parts());
    }

    public static Report analyze(final List<VehicleBlueprint.PartPlacement> parts) {
        Objects.requireNonNull(parts, "parts");
        final Map<BlueprintPosition, List<Integer>> indicesByPosition = new HashMap<>();
        final List<Set<VehiclePartConnectionCatalog.ConnectionPort>> ports = new ArrayList<>(parts.size());
        final List<Set<Integer>> structuralGraph = new ArrayList<>(parts.size());

        for (int index = 0; index < parts.size(); index++) {
            final VehicleBlueprint.PartPlacement placement = Objects.requireNonNull(parts.get(index), "part");
            indicesByPosition.computeIfAbsent(placement.localPosition(), ignored -> new ArrayList<>()).add(index);
            ports.add(Set.copyOf(VehiclePartConnectionCatalog.portsFor(placement)));
            structuralGraph.add(new HashSet<>());
        }

        final int duplicatePositionCount = (int) indicesByPosition.values().stream()
                .filter(indices -> indices.size() > 1).count();
        final List<Connection> connections = new ArrayList<>();
        final List<UnmatchedContact> unmatchedContacts = new ArrayList<>();

        for (int firstIndex = 0; firstIndex < parts.size(); firstIndex++) {
            final BlueprintPosition firstPosition = parts.get(firstIndex).localPosition();
            for (final Offset offset : OFFSETS) {
                final BlueprintPosition neighborPosition = new BlueprintPosition(
                        firstPosition.x() + offset.dx(),
                        firstPosition.y() + offset.dy(),
                        firstPosition.z() + offset.dz()
                );
                final List<Integer> neighbors = indicesByPosition.get(neighborPosition);
                if (neighbors == null) continue;

                for (final int secondIndex : neighbors) {
                    if (secondIndex <= firstIndex) continue;
                    final VehicleFacing opposite = opposite(offset.direction());
                    final boolean firstStructural = hasPort(
                            ports.get(firstIndex), offset.direction(),
                            VehiclePartConnectionCatalog.ConnectorType.STRUCTURAL);
                    final boolean secondStructural = hasPort(
                            ports.get(secondIndex), opposite,
                            VehiclePartConnectionCatalog.ConnectorType.STRUCTURAL);
                    final boolean structural = firstStructural && secondStructural;
                    final boolean propellant = hasPort(
                            ports.get(firstIndex), offset.direction(),
                            VehiclePartConnectionCatalog.ConnectorType.PROPELLANT)
                            && hasPort(ports.get(secondIndex), opposite,
                            VehiclePartConnectionCatalog.ConnectorType.PROPELLANT);

                    if (structural || propellant) {
                        connections.add(new Connection(firstIndex, secondIndex, offset.direction(),
                                structural, propellant));
                    }
                    if (structural) {
                        structuralGraph.get(firstIndex).add(secondIndex);
                        structuralGraph.get(secondIndex).add(firstIndex);
                    } else {
                        // A fuel-only contact does not physically retain the two components.
                        unmatchedContacts.add(new UnmatchedContact(
                                firstIndex, secondIndex, offset.direction(),
                                firstStructural, secondStructural));
                    }
                }
            }
        }

        final Set<Integer> visited = new HashSet<>();
        final List<GroupSummary> groups = new ArrayList<>();
        for (int start = 0; start < parts.size(); start++) {
            if (!visited.add(start)) continue;
            final Queue<Integer> queue = new ArrayDeque<>();
            queue.add(start);
            int partCount = 0;
            while (!queue.isEmpty()) {
                final int current = queue.remove();
                partCount++;
                for (final int neighbor : structuralGraph.get(current)) {
                    if (visited.add(neighbor)) queue.add(neighbor);
                }
            }
            groups.add(new GroupSummary(groups.size() + 1, partCount,
                    parts.get(start).localPosition()));
        }

        groups.sort((first, second) -> {
            final int bySize = Integer.compare(second.partCount(), first.partCount());
            return bySize != 0 ? bySize : first.examplePosition().toString()
                    .compareTo(second.examplePosition().toString());
        });
        final List<GroupSummary> indexedGroups = new ArrayList<>(groups.size());
        for (int index = 0; index < groups.size(); index++) {
            final GroupSummary group = groups.get(index);
            indexedGroups.add(new GroupSummary(index + 1, group.partCount(), group.examplePosition()));
        }

        final int largestGroup = indexedGroups.isEmpty() ? 0 : indexedGroups.get(0).partCount();
        final int structuralCount = (int) connections.stream().filter(Connection::structural).count();
        final int propellantCount = (int) connections.stream().filter(Connection::propellant).count();
        return new Report(
                List.copyOf(connections),
                List.copyOf(unmatchedContacts),
                List.copyOf(indexedGroups),
                indexedGroups.size(),
                Math.max(0, parts.size() - largestGroup),
                parts.size(),
                duplicatePositionCount,
                structuralCount,
                propellantCount
        );
    }

    private static boolean hasPort(
            final Set<VehiclePartConnectionCatalog.ConnectionPort> ports,
            final VehicleFacing direction,
            final VehiclePartConnectionCatalog.ConnectorType type
    ) {
        return ports.contains(new VehiclePartConnectionCatalog.ConnectionPort(direction, type));
    }

    private static VehicleFacing opposite(final VehicleFacing direction) {
        return switch (direction) {
            case NORTH -> VehicleFacing.SOUTH;
            case SOUTH -> VehicleFacing.NORTH;
            case EAST -> VehicleFacing.WEST;
            case WEST -> VehicleFacing.EAST;
            case UP -> VehicleFacing.DOWN;
            case DOWN -> VehicleFacing.UP;
        };
    }

    private record Offset(int dx, int dy, int dz, VehicleFacing direction) {
    }

    public record Connection(
            int firstPartIndex,
            int secondPartIndex,
            VehicleFacing directionFromFirst,
            boolean structural,
            boolean propellant
    ) {
    }

    public record UnmatchedContact(
            int firstPartIndex,
            int secondPartIndex,
            VehicleFacing directionFromFirst,
            boolean firstHasStructuralPort,
            boolean secondHasStructuralPort
    ) {
    }

    public record GroupSummary(int groupIndex, int partCount, BlueprintPosition examplePosition) {
    }

    public record Report(
            List<Connection> connections,
            List<UnmatchedContact> unmatchedContacts,
            List<GroupSummary> groups,
            int connectedGroupCount,
            int detachedPartCount,
            int totalPartCount,
            int duplicatePositionCount,
            int structuralConnectionCount,
            int propellantConnectionCount
    ) {
        public Report {
            connections = List.copyOf(connections);
            unmatchedContacts = List.copyOf(unmatchedContacts);
            groups = List.copyOf(groups);
        }
    }
}
