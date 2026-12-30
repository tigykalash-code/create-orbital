package dev.tigykalash.createorbital.vehicle;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import dev.tigykalash.createorbital.CreateOrbital;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * World-level, server-authoritative storage for player vehicle blueprints.
 *
 * The storage is anchored in the overworld so a blueprint remains available
 * when its owner changes dimensions. Only the owner can update or delete a
 * stored blueprint; future sharing features can build on this boundary.
 */
public final class VehicleBlueprintSavedData extends SavedData {
    private static final String DATA_NAME = "create_orbital_vehicle_blueprints";
    private static final int DATA_VERSION = 1;
    private static final int MAX_BLUEPRINTS_PER_WORLD = 256;
    private static final int MAX_PARTS_PER_BLUEPRINT = 4096;

    private static final Factory<VehicleBlueprintSavedData> FACTORY =
            new Factory<>(VehicleBlueprintSavedData::new, VehicleBlueprintSavedData::load);

    private final Map<UUID, BlueprintRecord> blueprints = new LinkedHashMap<>();

    public static VehicleBlueprintSavedData get(final ServerLevel level) {
        Objects.requireNonNull(level, "level");
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    /**
     * Returns the stored design with the given identifier, if it exists.
     */
    public Optional<BlueprintRecord> find(final UUID blueprintId) {
        Objects.requireNonNull(blueprintId, "blueprintId");
        return Optional.ofNullable(blueprints.get(blueprintId));
    }

    /**
     * Lists only designs owned by the requesting player.
     */
    public List<BlueprintRecord> listOwnedBy(final UUID ownerId) {
        Objects.requireNonNull(ownerId, "ownerId");
        return blueprints.values().stream()
                .filter(record -> record.ownerId().equals(ownerId))
                .sorted(Comparator.comparingLong(BlueprintRecord::updatedAtEpochMillis).reversed())
                .toList();
    }

    /**
     * Creates or updates a design. An existing design cannot be overwritten
     * by a different player, even if that player knows its UUID.
     */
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
        blueprints.put(
                blueprint.id(),
                new BlueprintRecord(blueprint, ownerId, createdAt, now)
        );
        setDirty();
        return previous == null ? SaveResult.CREATED : SaveResult.UPDATED;
    }

    /**
     * Deletes a design only when the requester owns it.
     */
    public boolean deleteBlueprint(final UUID blueprintId, final UUID requesterId) {
        Objects.requireNonNull(blueprintId, "blueprintId");
        Objects.requireNonNull(requesterId, "requesterId");

        final BlueprintRecord existing = blueprints.get(blueprintId);
        if (existing == null || !existing.ownerId().equals(requesterId)) {
            return false;
        }

        blueprints.remove(blueprintId);
        setDirty();
        return true;
    }

    @Override
    public CompoundTag save(final CompoundTag root, final HolderLookup.Provider registries) {
        root.putInt("data_version", DATA_VERSION);

        final ListTag entries = new ListTag();
        for (final BlueprintRecord record : blueprints.values()) {
            final VehicleBlueprint blueprint = record.blueprint();
            final CompoundTag entry = new CompoundTag();

            entry.putUUID("id", blueprint.id());
            entry.putString("name", blueprint.name());
            entry.putUUID("owner", record.ownerId());
            entry.putLong("created_at", record.createdAtEpochMillis());
            entry.putLong("updated_at", record.updatedAtEpochMillis());

            final ListTag parts = new ListTag();
            for (final VehicleBlueprint.PartPlacement placement : blueprint.parts()) {
                final CompoundTag part = new CompoundTag();
                part.putString("component", placement.componentId().toString());
                part.putInt("x", placement.localPosition().x());
                part.putInt("y", placement.localPosition().y());
                part.putInt("z", placement.localPosition().z());
                part.putString("facing", placement.facing().name());
                part.putInt("stage", placement.stageIndex());
                parts.add(part);
            }

            entry.put("parts", parts);
            entries.add(entry);
        }

        root.put("blueprints", entries);
        return root;
    }

    static VehicleBlueprintSavedData load(
            final CompoundTag root,
            final HolderLookup.Provider registries
    ) {
        final VehicleBlueprintSavedData data = new VehicleBlueprintSavedData();
        final int version = root.getInt("data_version");
        if (version > DATA_VERSION) {
            return data;
        }

        final ListTag entries = root.getList("blueprints", Tag.TAG_COMPOUND);
        final int entryLimit = Math.min(entries.size(), MAX_BLUEPRINTS_PER_WORLD);

        for (int i = 0; i < entryLimit; i++) {
            final CompoundTag entry = entries.getCompound(i);
            try {
                if (!entry.hasUUID("id") || !entry.hasUUID("owner")) {
                    continue;
                }

                final ListTag partTags = entry.getList("parts", Tag.TAG_COMPOUND);
                if (partTags.size() > MAX_PARTS_PER_BLUEPRINT) {
                    continue;
                }

                final List<VehicleBlueprint.PartPlacement> parts = new ArrayList<>(partTags.size());
                for (int partIndex = 0; partIndex < partTags.size(); partIndex++) {
                    final CompoundTag part = partTags.getCompound(partIndex);
                    parts.add(new VehicleBlueprint.PartPlacement(
                            ComponentId.parse(part.getString("component")),
                            new BlueprintPosition(
                                    part.getInt("x"),
                                    part.getInt("y"),
                                    part.getInt("z")
                            ),
                            VehicleFacing.valueOf(part.getString("facing")),
                            part.getInt("stage")
                    ));
                }

                final VehicleBlueprint blueprint = new VehicleBlueprint(
                        entry.getUUID("id"),
                        entry.getString("name"),
                        parts
                );
                final BlueprintRecord record = new BlueprintRecord(
                        blueprint,
                        entry.getUUID("owner"),
                        Math.max(0L, entry.getLong("created_at")),
                        Math.max(0L, entry.getLong("updated_at"))
                );
                data.blueprints.put(blueprint.id(), record);
            } catch (RuntimeException exception) {
                CreateOrbital.LOGGER.warn("Skipping invalid saved vehicle blueprint entry {}.", i, exception);
            }
        }

        return data;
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
