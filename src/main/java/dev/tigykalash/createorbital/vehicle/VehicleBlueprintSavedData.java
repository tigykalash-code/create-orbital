package dev.tigykalash.createorbital.vehicle;

import dev.tigykalash.createorbital.CreateOrbital;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Minecraft SavedData adapter for the pure-Java vehicle blueprint registry.
 *
 * Data is anchored in the overworld so player designs remain available when
 * their owners travel between dimensions.
 */
public final class VehicleBlueprintSavedData extends SavedData {
    private static final String DATA_NAME = "create_orbital_vehicle_blueprints";
    private static final int DATA_VERSION = 2;

    private static final Factory<VehicleBlueprintSavedData> FACTORY =
            new Factory<>(VehicleBlueprintSavedData::new, VehicleBlueprintSavedData::load);

    private final VehicleBlueprintRegistry registry = new VehicleBlueprintRegistry();

    public static VehicleBlueprintSavedData get(final ServerLevel level) {
        Objects.requireNonNull(level, "level");
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public Optional<VehicleBlueprintRegistry.BlueprintRecord> find(final UUID blueprintId) {
        return registry.find(blueprintId);
    }

    public List<VehicleBlueprintRegistry.BlueprintRecord> listOwnedBy(final UUID ownerId) {
        return registry.listOwnedBy(ownerId);
    }

    public VehicleBlueprintRegistry.SaveResult saveBlueprint(
            final VehicleBlueprint blueprint,
            final UUID ownerId
    ) {
        final VehicleBlueprintRegistry.SaveResult result = registry.saveBlueprint(blueprint, ownerId);
        if (result == VehicleBlueprintRegistry.SaveResult.CREATED
                || result == VehicleBlueprintRegistry.SaveResult.UPDATED) {
            setDirty();
        }
        return result;
    }

    public VehicleBlueprintRegistry.SaveResult duplicateBlueprint(
            final UUID sourceId, final UUID requesterId, final String copyName) {
        final VehicleBlueprintRegistry.SaveResult result =
                registry.duplicateBlueprint(sourceId, requesterId, copyName);
        if (result == VehicleBlueprintRegistry.SaveResult.CREATED) {
            setDirty();
        }
        return result;
    }

    public boolean deleteBlueprint(final UUID blueprintId, final UUID requesterId) {
        final boolean deleted = registry.deleteBlueprint(blueprintId, requesterId);
        if (deleted) {
            setDirty();
        }
        return deleted;
    }

    @Override
    public CompoundTag save(final CompoundTag root, final HolderLookup.Provider registries) {
        root.putInt("data_version", DATA_VERSION);

        final ListTag entries = new ListTag();
        for (final VehicleBlueprintRegistry.BlueprintRecord record : registry.allRecords()) {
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
                part.putInt("roll", placement.rollDegrees());
                part.putInt("thrust_limit_percent", placement.thrustLimitPercent());
                part.putInt("fuel_fill_percent", placement.fuelFillPercent());
                part.putInt("separation_delay_ticks", placement.separationDelayTicks());
                parts.add(part);
            }

            entry.put("parts", parts);
            entries.add(entry);
        }

        root.put("blueprints", entries);
        return root;
    }

    private static VehicleBlueprintSavedData load(
            final CompoundTag root,
            final HolderLookup.Provider registries
    ) {
        final VehicleBlueprintSavedData data = new VehicleBlueprintSavedData();
        final int version = root.getInt("data_version");
        if (version > DATA_VERSION) {
            CreateOrbital.LOGGER.warn(
                    "Vehicle blueprint data version {} is newer than supported version {}; loading an empty registry.",
                    version,
                    DATA_VERSION
            );
            return data;
        }

        final ListTag entries = root.getList("blueprints", Tag.TAG_COMPOUND);
        final int entryLimit = Math.min(entries.size(), VehicleBlueprintRegistry.MAX_BLUEPRINTS_PER_WORLD);

        for (int i = 0; i < entryLimit; i++) {
            final CompoundTag entry = entries.getCompound(i);
            try {
                if (!entry.hasUUID("id") || !entry.hasUUID("owner")) {
                    continue;
                }

                final ListTag partTags = entry.getList("parts", Tag.TAG_COMPOUND);
                if (partTags.size() > VehicleBlueprintRegistry.MAX_PARTS_PER_BLUEPRINT) {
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
                            part.getInt("stage"),
                            part.getInt("roll"),
                            part.contains("thrust_limit_percent", Tag.TAG_INT)
                                    ? part.getInt("thrust_limit_percent") : 100,
                            part.contains("fuel_fill_percent", Tag.TAG_INT)
                                    ? part.getInt("fuel_fill_percent") : 100,
                            part.contains("separation_delay_ticks", Tag.TAG_INT)
                                    ? part.getInt("separation_delay_ticks") : 0
                    ));
                }

                final VehicleBlueprint blueprint = new VehicleBlueprint(
                        entry.getUUID("id"),
                        entry.getString("name"),
                        parts
                );
                data.registry.restore(new VehicleBlueprintRegistry.BlueprintRecord(
                        blueprint,
                        entry.getUUID("owner"),
                        Math.max(0L, entry.getLong("created_at")),
                        Math.max(0L, entry.getLong("updated_at"))
                ));
            } catch (RuntimeException exception) {
                CreateOrbital.LOGGER.warn("Skipping invalid saved vehicle blueprint entry {}.", i, exception);
            }
        }

        return data;
    }
}
