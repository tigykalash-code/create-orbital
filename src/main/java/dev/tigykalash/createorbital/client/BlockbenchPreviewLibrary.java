package dev.tigykalash.createorbital.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads the approved Blockbench cuboid geometry for the VAB preview.
 * The original .bbmodel files are kept as source assets and loaded client-side.
 */
final class BlockbenchPreviewLibrary {
    private static final Map<String, List<Cuboid>> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, String> MODEL_PATHS = Map.of(
            "command_module", "command_capsule",
            "stage_separator", "stage_separator",
            "payload_fairing", "payload_fairing"
    );

    private BlockbenchPreviewLibrary() {
    }

    static List<Cuboid> modelFor(String componentId) {
        String model = MODEL_PATHS.get(componentId);
        if (model == null) return List.of();
        return CACHE.computeIfAbsent(model, BlockbenchPreviewLibrary::load);
    }

    private static List<Cuboid> load(String modelName) {
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath(
                "create_orbital", "blockbench/" + modelName + ".bbmodel");
        try (var resource = Minecraft.getInstance().getResourceManager().getResource(location).orElse(null)) {
            if (resource == null) return List.of();
            try (var reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonArray elements = root.getAsJsonArray("elements");
                if (elements == null) return List.of();
                List<Cuboid> result = new ArrayList<>();
                for (JsonElement element : elements) {
                    if (!element.isJsonObject()) continue;
                    JsonObject object = element.getAsJsonObject();
                    JsonArray from = object.getAsJsonArray("from");
                    JsonArray to = object.getAsJsonArray("to");
                    if (from == null || to == null || from.size() != 3 || to.size() != 3) continue;
                    result.add(new Cuboid(from.get(0).getAsFloat(), from.get(1).getAsFloat(),
                            from.get(2).getAsFloat(), to.get(0).getAsFloat(),
                            to.get(1).getAsFloat(), to.get(2).getAsFloat()));
                }
                return List.copyOf(result);
            }
        } catch (Exception exception) {
            return List.of();
        }
    }

    record Cuboid(float minX, float minY, float minZ, float maxX, float maxY, float maxZ) {
    }
}
