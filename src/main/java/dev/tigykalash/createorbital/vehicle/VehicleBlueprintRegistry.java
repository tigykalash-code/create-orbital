package dev.tigykalash.createorbital.vehicle;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Pure-Java rules for storing vehicle blueprints.
 *
 * Kept independent from Minecraft classes so ownership, limits, and design
 * management can be tested with ordinary unit tests.
 */
public final class VehicleBlueprintRegistry {
    static final int MAX_BLUEPRINTS_PER_WORLD = 256;
    static final int MAX_PARTS_PER_BLUEPRINT = 4096;

    private final Map<UUID, BlueprintRecord> blueprints = new LinkedHashMap<>();

    public Optional<BlueprintRecord> find(final UUID blueprintId) {
        Objects.requireNonNull(blueprintId, "blueprintId");
        return Optional.ofNullable(blueprints.get(blueprintId));
    }

    public List<BlueprintRecord> listOwnedBy(final UUID ownerId) {
        Objects.requireNonNull(ownerId, "ownerId");
        return blueprints.values().stream()
                .filter(record -> record.ownerId().equals(ownerId))
                .sorted(Comparator.comparingLong(BlueprintRecord::updatedAtEpochMillis).reversed())
                .toList();
    }

    public SaveResult saveBlueprint(final VehicleBlueprint blueprint, final UUID ownerId) {
        Objects.requireNonNull(blueprint, "blueprint");
        Objects.requireNonNull(ownerId, "ownerId");

        if (blueprint.parts().size() > MAX_PARTS_PER_BLUEPRINT) {
            return SaveResult.TOO_MANY_PARTS;
        }

        final BlueprintRecord previous = blueprints.get(blueprint.id());
        if (previous != null && !previous.ownerId().equals(ownerId)) {
            return SaveResult.NOT_OWNER;
        }
        if (previous == null && blueprints.size() >= MAX_BLUEPRINTS_PER_WORLD) {
            return SaveResult.WORLD_LIMIT_REACHED;
        }

        final long now = System.currentTimeMillis();
        final long createdAt = previous == null ? now : previous.createdAtEpochMillis();
        blueprints.put(blueprint.id(), new BlueprintRecord(blueprint, ownerId, createdAt, now));
        return previous == null ? SaveResult.CREATED : SaveResult.UPDATED;
    }

    public SaveResult duplicateBlueprint(final UUID sourceId, final UUID requesterId, final String copyName) {
        Objects.requireNonNull(sourceId, "sourceId");
        Objects.requireNonNull(requesterId, "requesterId");
        Objects.requireNonNull(copyName, "copyName");
        final BlueprintRecord source = blueprints.get(sourceId);
        if (source == null || !source.ownerId().equals(requesterId)) {
            return SaveResult.NOT_OWNER;
        }
        final VehicleBlueprint copy = new VehicleBlueprint(
                UUID.randomUUID(), copyName, source.blueprint().parts());
        return saveBlueprint(copy, requesterId);
    }

    public boolean deleteBlueprint(final UUID blueprintId, final UUID requesterId) {
        Objects.requireNonNull(blueprintId, "blueprintId");
        Objects.requireNonNull(requesterId, "requesterId");

        final BlueprintRecord existing = blueprints.get(blueprintId);
        if (existing == null || !existing.ownerId().equals(requesterId)) {
            return false;
        }

        blueprints.remove(blueprintId);
        return true;
    }

    List<BlueprintRecord> allRecords() {
        return List.copyOf(blueprints.values());
    }

    boolean restore(final BlueprintRecord record) {
        Objects.requireNonNull(record, "record");
        if (blueprints.containsKey(record.blueprint().id())
                || blueprints.size() >= MAX_BLUEPRINTS_PER_WORLD
                || record.blueprint().parts().size() > MAX_PARTS_PER_BLUEPRINT) {
            return false;
        }
        blueprints.put(record.blueprint().id(), record);
        return true;
    }

    public record BlueprintRecord(
            VehicleBlueprint blueprint,
            UUID ownerId,
            long createdAtEpochMillis,
            long updatedAtEpochMillis
    ) {
        public BlueprintRecord {
            Objects.requireNonNull(blueprint, "blueprint");
            Objects.requireNonNull(ownerId, "ownerId");
            if (createdAtEpochMillis < 0L || updatedAtEpochMillis < 0L) {
                throw new IllegalArgumentException("Blueprint timestamps cannot be negative.");
            }
        }
    }

    public enum SaveResult {
        CREATED,
        UPDATED,
        NOT_OWNER,
        WORLD_LIMIT_REACHED,
        TOO_MANY_PARTS
    }
}
