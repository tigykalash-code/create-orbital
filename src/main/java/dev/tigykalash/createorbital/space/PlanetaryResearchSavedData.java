package dev.tigykalash.createorbital.space;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Shared multiplayer science log, persistent across world restarts. */
public final class PlanetaryResearchSavedData extends SavedData {
    private static final String DATA_NAME = "create_orbital_planetary_research";
    private static final int DATA_VERSION = 2;
    private static final Factory<PlanetaryResearchSavedData> FACTORY =
            new Factory<>(PlanetaryResearchSavedData::new, PlanetaryResearchSavedData::load);

    private final Set<String> surveyedBodies = new TreeSet<>();
    private final Map<String, String> firstSurveyors = new TreeMap<>();
    private final Map<String, String> landmarkSurveyors = new TreeMap<>();

    public static PlanetaryResearchSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    /** @return true only when this body was added to the shared log for the first time. */
    public synchronized boolean recordSurvey(String bodyId, String playerName) {
        if (!PlanetaryResearchSimulation.isSurveyable(bodyId)) return false;
        if (!surveyedBodies.add(bodyId)) return false;
        firstSurveyors.put(bodyId, playerName == null || playerName.isBlank() ? "unknown" : playerName);
        setDirty();
        return true;
    }

    public synchronized boolean isSurveyed(String bodyId) {
        return surveyedBodies.contains(bodyId);
    }

    public synchronized int surveyedCount() {
        return surveyedBodies.size();
    }

    public synchronized Set<String> surveyedBodies() {
        return Collections.unmodifiableSet(new TreeSet<>(surveyedBodies));
    }

    public synchronized Map<String, String> firstSurveyors() {
        return Collections.unmodifiableMap(new TreeMap<>(firstSurveyors));
    }

    public synchronized boolean recordLandmark(String bodyId, String landmarkId, String playerName) {
        int radius = CelestialSystem.findBody(bodyId)
                .map(body -> PlanetVisualScale.radiusFor(body.id(), body.physicalRadius())).orElse(0);
        if (PlanetarySurfaceFeatureSimulation.findLandmark(bodyId, landmarkId, radius).isEmpty()) {
            return false;
        }
        String key = bodyId + "/" + landmarkId;
        if (landmarkSurveyors.containsKey(key)) return false;
        landmarkSurveyors.put(key, playerName == null || playerName.isBlank() ? "unknown" : playerName);
        setDirty();
        return true;
    }

    public synchronized boolean isLandmarkSurveyed(String bodyId, String landmarkId) {
        return landmarkSurveyors.containsKey(bodyId + "/" + landmarkId);
    }

    public synchronized int landmarkSurveyCount() {
        return landmarkSurveyors.size();
    }

    public synchronized Map<String, String> landmarkSurveyors() {
        return Collections.unmodifiableMap(new TreeMap<>(landmarkSurveyors));
    }

    @Override
    public synchronized CompoundTag save(CompoundTag root, HolderLookup.Provider registries) {
        root.putInt("data_version", DATA_VERSION);
        ListTag entries = new ListTag();
        for (String bodyId : surveyedBodies) {
            CompoundTag entry = new CompoundTag();
            entry.putString("body", bodyId);
            entry.putString("surveyor", firstSurveyors.getOrDefault(bodyId, "unknown"));
            entries.add(entry);
        }
        root.put("surveys", entries);
        ListTag landmarks = new ListTag();
        for (Map.Entry<String, String> entry : landmarkSurveyors.entrySet()) {
            int separator = entry.getKey().indexOf('/');
            if (separator <= 0 || separator >= entry.getKey().length() - 1) continue;
            CompoundTag landmark = new CompoundTag();
            landmark.putString("body", entry.getKey().substring(0, separator));
            landmark.putString("id", entry.getKey().substring(separator + 1));
            landmark.putString("surveyor", entry.getValue());
            landmarks.add(landmark);
        }
        root.put("landmark_surveys", landmarks);
        return root;
    }

    private static PlanetaryResearchSavedData load(CompoundTag root, HolderLookup.Provider registries) {
        PlanetaryResearchSavedData data = new PlanetaryResearchSavedData();
        if (root.getInt("data_version") > DATA_VERSION) return data;

        ListTag entries = root.getList("surveys", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag entry = entries.getCompound(i);
            String bodyId = entry.getString("body");
            if (!PlanetaryResearchSimulation.isSurveyable(bodyId)) continue;
            data.surveyedBodies.add(bodyId);
            data.firstSurveyors.put(bodyId, entry.getString("surveyor"));
        }

        ListTag landmarks = root.getList("landmark_surveys", Tag.TAG_COMPOUND);
        for (int i = 0; i < landmarks.size(); i++) {
            CompoundTag entry = landmarks.getCompound(i);
            String bodyId = entry.getString("body");
            String landmarkId = entry.getString("id");
            int radius = CelestialSystem.findBody(bodyId)
                    .map(body -> PlanetVisualScale.radiusFor(body.id(), body.physicalRadius())).orElse(0);
            if (PlanetarySurfaceFeatureSimulation.findLandmark(bodyId, landmarkId, radius).isEmpty()) continue;
            data.landmarkSurveyors.put(bodyId + "/" + landmarkId, entry.getString("surveyor"));
        }
        return data;
    }
}
