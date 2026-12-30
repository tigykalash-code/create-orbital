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
 * Finds face-adjacent groups in the integer placement grid.
 *
 * This is a conservative design-time hint only: component dimensions,
 * connection ports and actual modded block shapes are not modeled here.
 */
public final class VehicleBlueprintStructureAnalyzer {
    private static final int[][] FACE_OFFSETS = {
            {1, 0, 0}, {-1, 0, 0},
            {0, 1, 0}, {0, -1, 0},
            {0, 0, 1}, {0, 0, -1}
    };

    private VehicleBlueprintStructureAnalyzer() {
    }

    public static Report analyze(final VehicleBlueprint blueprint) {
        Objects.requireNonNull(blueprint, "blueprint");

        final Map<BlueprintPosition, Integer> partsAtPosition = new HashMap<>();
        for (final VehicleBlueprint.PartPlacement placement : blueprint.parts()) {
            partsAtPosition.merge(placement.localPosition(), 1, Integer::sum);
        }

        final Set<BlueprintPosition> visited = new HashSet<>();
        final List<GroupSummary> groups = new ArrayList<>();
        int groupIndex = 0;

        for (final Map.Entry<BlueprintPosition, Integer> entry : partsAtPosition.entrySet()) {
            final BlueprintPosition start = entry.getKey();
            if (!visited.add(start)) {
                continue;
            }

            final Queue<BlueprintPosition> queue = new ArrayDeque<>();
            queue.add(start);
            int partCount = 0;
            while (!queue.isEmpty()) {
                final BlueprintPosition current = queue.remove();
                partCount += partsAtPosition.getOrDefault(current, 0);

                for (final int[] offset : FACE_OFFSETS) {
                    final BlueprintPosition neighbor = new BlueprintPosition(
                            current.x() + offset[0],
                            current.y() + offset[1],
                            current.z() + offset[2]
                    );
                    if (partsAtPosition.containsKey(neighbor) && visited.add(neighbor)) {
                        queue.add(neighbor);
                    }
                }
            }

            groups.add(new GroupSummary(groupIndex++, partCount, start));
        }

        groups.sort((first, second) -> Integer.compare(second.partCount(), first.partCount()));
        final List<GroupSummary> indexedGroups = new ArrayList<>(groups.size());
        for (int index = 0; index < groups.size(); index++) {
            final GroupSummary group = groups.get(index);
            indexedGroups.add(new GroupSummary(index + 1, group.partCount(), group.examplePosition()));
        }

        final int totalParts = blueprint.parts().size();
        final int mainGroupParts = indexedGroups.isEmpty() ? 0 : indexedGroups.get(0).partCount();
        return new Report(
                List.copyOf(indexedGroups),
                indexedGroups.size(),
                Math.max(0, totalParts - mainGroupParts),
                totalParts
        );
    }

    public record GroupSummary(int groupIndex, int partCount, BlueprintPosition examplePosition) {
    }

    public record Report(
            List<GroupSummary> groups,
            int connectedGroupCount,
            int detachedPartCount,
            int totalPartCount
    ) {
        public Report {
            groups = List.copyOf(groups);
        }
    }
}
