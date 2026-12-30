package dev.tigykalash.createorbital.vehicle;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BlueprintJsonCodecTest {

    @Test
    void roundTripsBlueprintPartsAndOrientation() {
        final List<BlueprintJsonCodec.Part> parts = List.of(
                new BlueprintJsonCodec.Part("create_orbital:command_module", 0, 5, 0, "up", 0, 90),
                new BlueprintJsonCodec.Part("create_orbital:structural_fuselage", 0, 4, 0, "north", 1, 180),
                new BlueprintJsonCodec.Part("create_orbital:decoupler", 0, 3, 0, "down", 1, 270)
        );
        final String json = BlueprintJsonCodec.encode("Orbital test rocket", parts);
        final BlueprintJsonCodec.Document decoded = BlueprintJsonCodec.decode(json);
        assertEquals("Orbital test rocket", decoded.name());
        assertEquals(parts, decoded.parts());
    }

    @Test
    void rejectsWrongFormatAndUnsupportedVersion() {
        final String valid = BlueprintJsonCodec.encode("Valid", List.of());
        assertThrows(IllegalArgumentException.class,
                () -> BlueprintJsonCodec.decode(valid.replace(BlueprintJsonCodec.FORMAT, "other_format")));
        assertThrows(IllegalArgumentException.class,
                () -> BlueprintJsonCodec.decode(valid.replace("\"version\":1", "\"version\":2")));
    }

    @Test
    void rejectsUnknownComponentsDuplicatePositionsAndOutOfBounds() {
        final BlueprintJsonCodec.Part command =
                new BlueprintJsonCodec.Part("create_orbital:command_module", 0, 0, 0, "up", 0, 0);
        assertThrows(IllegalArgumentException.class,
                () -> BlueprintJsonCodec.encode("Unknown", List.of(
                        new BlueprintJsonCodec.Part("not_a_mod:unknown", 0, 1, 0, "up", 0, 0))));
        assertThrows(IllegalArgumentException.class,
                () -> BlueprintJsonCodec.encode("Duplicate", List.of(command,
                        new BlueprintJsonCodec.Part("create_orbital:decoupler", 0, 0, 0, "up", 1, 0))));
        assertThrows(IllegalArgumentException.class,
                () -> BlueprintJsonCodec.encode("Out of bounds", List.of(
                        new BlueprintJsonCodec.Part("create_orbital:command_module", 65, 0, 0, "up", 0, 0))));
    }

    @Test
    void rejectsInvalidStageFacingRollAndOversizedNames() {
        assertThrows(IllegalArgumentException.class, () -> BlueprintJsonCodec.encode("Bad stage", List.of(
                new BlueprintJsonCodec.Part("create_orbital:command_module", 0, 0, 0, "up", 8, 0))));
        assertThrows(IllegalArgumentException.class, () -> BlueprintJsonCodec.encode("Bad facing", List.of(
                new BlueprintJsonCodec.Part("create_orbital:command_module", 0, 0, 0, "diagonal", 0, 0))));
        assertThrows(IllegalArgumentException.class, () -> BlueprintJsonCodec.encode("Bad roll", List.of(
                new BlueprintJsonCodec.Part("create_orbital:command_module", 0, 0, 0, "up", 0, 45))));
        assertThrows(IllegalArgumentException.class,
                () -> BlueprintJsonCodec.encode("x".repeat(65), List.of()));
    }
}
