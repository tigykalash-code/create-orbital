package dev.tigykalash.createorbital.space;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * World-wide physical placement index for the generated solar system.
 *
 * A single epoch snapshot is shared by every spacecraft in the save. This
 * keeps generated planetary surfaces stable across visits, multiplayer
 * launches, and server restarts while the navigation model may keep advancing
 * its orbital positions for display and route planning.
 */
public final class SolarSystemSavedData extends SavedData {
    private static final String DATA_NAME = "create_orbital_solar_system";
    private static final int DATA_VERSION = 2;

    private static final Factory<SolarSystemSavedData> FACTORY =
            new Factory<>(SolarSystemSavedData::new, SolarSystemSavedData::load);

    private boolean initialized;
    private long epochGameTime;
    private double originX;
    private double originZ;
    private final Map<String, CelestialSystem.Position> bodyPositions = new HashMap<>();

    public static SolarSystemSavedData get(ServerLevel level) {
        Objects.requireNonNull(level, "level");
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public synchronized void initializeIfAbsent(
            String anchorBodyId, double worldX, double worldZ, long gameTime) {
        if (initialized || !Double.isFinite(worldX) || !Double.isFinite(worldZ)) return;
        String anchorId = CelestialSystem.findBody(anchorBodyId).isPresent() ? anchorBodyId : "terra";
        CelestialSystem.Position anchor = CelestialSystem.positionAt(anchorId, gameTime);
        epochGameTime = gameTime;
        originX = worldX - anchor.x();
        originZ = worldZ - anchor.z();

        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            bodyPositions.put(body.id(), CelestialSystem.positionAt(body.id(), epochGameTime));
        }
        initialized = true;
        setDirty();
    }

    public synchronized boolean isInitialized() {
        return initialized;
    }

    public synchronized double originX() {
        return originX;
    }

    public synchronized long epochGameTime() {
        return epochGameTime;
    }

    public synchronized double originZ() {
        return originZ;
    }

    public synchronized CelestialSystem.Position bodyPosition(String bodyId, long gameTime) {
        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null) return new CelestialSystem.Position(0.0D, 0.0D, 0.0D);
        CelestialSystem.Position position = bodyPositions.get(bodyId);
        if (position != null) return position;
        long epoch = initialized ? epochGameTime : gameTime;
        position = CelestialSystem.positionAt(bodyId, epoch);
        if (position.isFinite()) {
            bodyPositions.put(bodyId, position);
            setDirty();
        }
        return position;
    }

    public synchronized CelestialSystem.Position worldPosition(String bodyId, long gameTime) {
        CelestialSystem.Position local = bodyPosition(bodyId, gameTime);
        return new CelestialSystem.Position(originX + local.x(), local.y(), originZ + local.z());
    }

    /** Finds a player standing just above a generated solid planetary surface. */
    public synchronized Optional<PlanetSurfaceLocator.SurfaceLocation> locateSurface(
            double playerX, double playerY, double playerZ, long gameTime) {
        return locateSurface(playerX, playerY, playerZ, gameTime, 4.5D);
    }

    /** Allows tools to scan from a nearby lander without widening EVA exposure checks. */
    public synchronized Optional<PlanetSurfaceLocator.SurfaceLocation> locateSurface(
            double playerX, double playerY, double playerZ, long gameTime, double maximumAltitude) {
        if (!initialized) return Optional.empty();
        List<PlanetSurfaceLocator.Anchor> anchors = new ArrayList<>();
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            if (!body.isLandable() || body.id().equals("terra")) continue;
            CelestialSystem.Position position = worldPosition(body.id(), gameTime);
            anchors.add(new PlanetSurfaceLocator.Anchor(body.id(), position.x(), position.z()));
        }
        return PlanetSurfaceLocator.locate(
                anchors, playerX, playerY, playerZ,
                PlanetSurfaceGenerator.PLANET_CENTER_Y, maximumAltitude);
    }

    @Override
    public synchronized CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putInt("data_version", DATA_VERSION);
        root.putBoolean("initialized", initialized);
        root.putLong("epoch_game_time", epochGameTime);
        root.putDouble("origin_x", originX);
        root.putDouble("origin_z", originZ);

        ListTag bodies = new ListTag();
        for (Map.Entry<String, CelestialSystem.Position> entry : bodyPositions.entrySet()) {
            CelestialSystem.Position position = entry.getValue();
            if (position == null || !position.isFinite()) continue;
            CompoundTag body = new CompoundTag();
            body.putString("id", entry.getKey());
            body.putDouble("x", position.x());
            body.putDouble("y", position.y());
            body.putDouble("z", position.z());
            bodies.add(body);
        }
        root.put("bodies", bodies);
        return root;
    }

    private static SolarSystemSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        SolarSystemSavedData data = new SolarSystemSavedData();
        if (root.getInt("data_version") > DATA_VERSION) return data;

        double x = root.getDouble("origin_x");
        double z = root.getDouble("origin_z");
        data.initialized = root.getBoolean("initialized") && Double.isFinite(x) && Double.isFinite(z);
        data.epochGameTime = root.contains("epoch_game_time") ? root.getLong("epoch_game_time") : 0L;
        data.originX = Double.isFinite(x) ? x : 0.0D;
        data.originZ = Double.isFinite(z) ? z : 0.0D;

        ListTag bodies = root.getList("bodies", Tag.TAG_COMPOUND);
        for (int i = 0; i < bodies.size(); i++) {
            CompoundTag tag = bodies.getCompound(i);
            String id = tag.getString("id");
            if (CelestialSystem.findBody(id).isEmpty()) continue;
            CelestialSystem.Position position = new CelestialSystem.Position(
                    tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
            if (position.isFinite()) data.bodyPositions.put(id, position);
        }
        return data;
    }
}
