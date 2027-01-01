package dev.tigykalash.createorbital.space;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Persistent multiplayer registry for deployed orbital satellites. */
public final class OrbitalSatelliteSavedData extends SavedData {
    private static final String DATA_NAME = "create_orbital_satellites";
    private static final int DATA_VERSION = 1;
    public static final int MAX_SATELLITES = 128;

    public record Satellite(
            String id,
            String bodyId,
            String owner,
            long deployedAt,
            double x,
            double y,
            double z,
            double orbitRadius,
            double phaseRadians
    ) {
        public boolean isFinite() {
            return Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                    && Double.isFinite(orbitRadius) && Double.isFinite(phaseRadians)
                    && orbitRadius > 0.0D;
        }
    }

    private static final Factory<OrbitalSatelliteSavedData> FACTORY =
            new Factory<>(OrbitalSatelliteSavedData::new, OrbitalSatelliteSavedData::load);

    private final List<Satellite> satellites = new ArrayList<>();
    private int nextId = 1;

    public static OrbitalSatelliteSavedData get(ServerLevel level) {
        Objects.requireNonNull(level, "level");
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public synchronized java.util.Optional<Satellite> deploy(
            String bodyId,
            String owner,
            long gameTime,
            CelestialSystem.Position position,
            double orbitRadius,
            double phaseRadians
    ) {
        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null || body.isStar() || satellites.size() >= MAX_SATELLITES
                || position == null || !position.isFinite()
                || !Double.isFinite(orbitRadius) || orbitRadius <= 0.0D
                || !Double.isFinite(phaseRadians)) {
            return java.util.Optional.empty();
        }

        String id = String.format(java.util.Locale.ROOT, "SAT-%03d", nextId++);
        Satellite satellite = new Satellite(
                id,
                bodyId,
                owner == null || owner.isBlank() ? "unknown" : owner,
                gameTime,
                position.x(),
                position.y(),
                position.z(),
                orbitRadius,
                phaseRadians);
        satellites.add(satellite);
        setDirty();
        return java.util.Optional.of(satellite);
    }

    public synchronized List<Satellite> all() {
        return Collections.unmodifiableList(new ArrayList<>(satellites));
    }

    public synchronized List<Satellite> forBody(String bodyId) {
        return satellites.stream().filter(satellite -> satellite.bodyId().equals(bodyId)).toList();
    }

    public synchronized int count() {
        return satellites.size();
    }

    /** Removes a satellite record and returns the removed immutable deployment record. */
    public synchronized java.util.Optional<Satellite> remove(String satelliteId) {
        if (satelliteId == null || satelliteId.isBlank()) return java.util.Optional.empty();
        for (int i = 0; i < satellites.size(); i++) {
            Satellite satellite = satellites.get(i);
            if (satellite.id().equalsIgnoreCase(satelliteId)) {
                satellites.remove(i);
                setDirty();
                return java.util.Optional.of(satellite);
            }
        }
        return java.util.Optional.empty();
    }

    @Override
    public synchronized CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putInt("data_version", DATA_VERSION);
        root.putInt("next_id", nextId);
        ListTag entries = new ListTag();
        for (Satellite satellite : satellites) {
            CompoundTag entry = new CompoundTag();
            entry.putString("id", satellite.id());
            entry.putString("body", satellite.bodyId());
            entry.putString("owner", satellite.owner());
            entry.putLong("deployed_at", satellite.deployedAt());
            entry.putDouble("x", satellite.x());
            entry.putDouble("y", satellite.y());
            entry.putDouble("z", satellite.z());
            entry.putDouble("orbit_radius", satellite.orbitRadius());
            entry.putDouble("phase", satellite.phaseRadians());
            entries.add(entry);
        }
        root.put("satellites", entries);
        return root;
    }

    private static OrbitalSatelliteSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        OrbitalSatelliteSavedData data = new OrbitalSatelliteSavedData();
        if (root.getInt("data_version") > DATA_VERSION) return data;
        data.nextId = Math.max(1, root.getInt("next_id"));
        ListTag entries = root.getList("satellites", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size() && data.satellites.size() < MAX_SATELLITES; i++) {
            CompoundTag tag = entries.getCompound(i);
            Satellite satellite = new Satellite(
                    tag.getString("id"),
                    tag.getString("body"),
                    tag.getString("owner"),
                    tag.getLong("deployed_at"),
                    tag.getDouble("x"),
                    tag.getDouble("y"),
                    tag.getDouble("z"),
                    tag.getDouble("orbit_radius"),
                    tag.getDouble("phase"));
            if (satellite.id().isBlank() || CelestialSystem.findBody(satellite.bodyId())
                    .filter(body -> !body.isStar()).isEmpty() || !satellite.isFinite()) {
                continue;
            }
            data.satellites.add(satellite);
        }
        data.nextId = Math.max(data.nextId, data.satellites.size() + 1);
        return data;
    }
}
