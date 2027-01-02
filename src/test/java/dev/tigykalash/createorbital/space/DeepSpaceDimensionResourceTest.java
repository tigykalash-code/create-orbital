package dev.tigykalash.createorbital.space;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class DeepSpaceDimensionResourceTest {
    @Test
    void dimensionTypeUsesMinecraft1211UniformIntProviderCodec() throws Exception {
        try (InputStream stream = resource("data/create_orbital/dimension_type/deep_space.json")) {
            JsonObject root = JsonParser.parseReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();

            JsonObject lightLevel = root.getAsJsonObject("monster_spawn_light_level");
            assertNotNull(lightLevel);
            assertEquals("minecraft:uniform", lightLevel.get("type").getAsString());
            assertFalse(lightLevel.has("value"),
                    "Minecraft 1.21.1 UniformIntProvider stores its bounds beside type, not under value.");
            assertEquals(0, lightLevel.get("min_inclusive").getAsInt());
            assertEquals(0, lightLevel.get("max_inclusive").getAsInt());
            assertTrue(lightLevel.get("min_inclusive").getAsInt()
                    <= lightLevel.get("max_inclusive").getAsInt());
        }
    }

    @Test
    void deepSpaceDimensionReferencesItsDimensionTypeAndVoidGenerator() throws Exception {
        try (InputStream stream = resource("data/create_orbital/dimension/deep_space.json")) {
            JsonObject root = JsonParser.parseReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();

            assertEquals("create_orbital:deep_space", root.get("type").getAsString());
            JsonObject generator = root.getAsJsonObject("generator");
            assertEquals("minecraft:flat", generator.get("type").getAsString());
            JsonObject settings = generator.getAsJsonObject("settings");
            assertEquals("minecraft:the_void", settings.get("biome").getAsString());
            assertTrue(settings.get("layers").getAsJsonArray().isEmpty());
        }
    }

    private static InputStream resource(String path) {
        InputStream stream = DeepSpaceDimensionResourceTest.class.getClassLoader()
                .getResourceAsStream(path);
        assertNotNull(stream, "Missing resource: " + path);
        return stream;
    }
}
