package dev.tigykalash.createorbital.vehicle;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Versioned shareable JSON format for VAB designs. UUID and owner are intentionally omitted. */
public final class BlueprintJsonCodec {
    public static final String FORMAT = "create_orbital_blueprint";
    public static final int FORMAT_VERSION = 2;
    public static final int MAX_JSON_LENGTH = 512_000;

    private BlueprintJsonCodec() {
    }

    public static String encode(final String name, final List<Part> parts) {
        validateName(name);
        validateParts(parts);
        final JsonObject root = new JsonObject();
        root.addProperty("format", FORMAT);
        root.addProperty("version", FORMAT_VERSION);
        root.addProperty("name", name.trim());
        final JsonArray array = new JsonArray();
        for (Part part : parts) {
            final JsonObject element = new JsonObject();
            element.addProperty("component", part.component());
            element.addProperty("x", part.x());
            element.addProperty("y", part.y());
            element.addProperty("z", part.z());
            element.addProperty("facing", part.facing().toLowerCase(Locale.ROOT));
            element.addProperty("stage", part.stage());
            element.addProperty("roll", part.rollDegrees());
            element.addProperty("thrust_limit_percent", part.thrustLimitPercent());
            element.addProperty("fuel_fill_percent", part.fuelFillPercent());
            element.addProperty("separation_delay_ticks", part.separationDelayTicks());
            array.add(element);
        }
        root.add("parts", array);
        return root.toString();
    }

    public static Document decode(final String json) {
        if (json == null || json.isBlank() || json.length() > MAX_JSON_LENGTH) {
            throw new IllegalArgumentException("JSON пустой или превышает допустимый размер.");
        }
        try {
            final JsonElement parsed = JsonParser.parseString(json);
            if (!parsed.isJsonObject()) {
                throw new IllegalArgumentException("Корень JSON должен быть объектом.");
            }
            final JsonObject root = parsed.getAsJsonObject();
            if (!FORMAT.equals(requiredString(root, "format"))) {
                throw new IllegalArgumentException("Это не файл чертежа Create: Orbital.");
            }
            final int version = requiredInt(root, "version");
            if (version != 1 && version != FORMAT_VERSION) {
                throw new IllegalArgumentException("Неподдерживаемая версия формата чертежа: " + version);
            }
            final String name = requiredString(root, "name").trim();
            validateName(name);
            final JsonElement partsElement = root.get("parts");
            if (partsElement == null || !partsElement.isJsonArray()) {
                throw new IllegalArgumentException("В JSON отсутствует массив parts.");
            }
            final JsonArray array = partsElement.getAsJsonArray();
            if (array.size() > VehicleBlueprintEditor.MAX_PARTS) {
                throw new IllegalArgumentException("В чертеже слишком много деталей.");
            }
            final List<Part> parts = new ArrayList<>(array.size());
            for (JsonElement element : array) {
                if (!element.isJsonObject()) {
                    throw new IllegalArgumentException("Каждая деталь должна быть JSON-объектом.");
                }
                final JsonObject part = element.getAsJsonObject();
                parts.add(new Part(
                        requiredString(part, "component"),
                        requiredInt(part, "x"),
                        requiredInt(part, "y"),
                        requiredInt(part, "z"),
                        requiredString(part, "facing"),
                        requiredInt(part, "stage"),
                        requiredInt(part, "roll"),
                        version >= 2 ? requiredInt(part, "thrust_limit_percent") : 100,
                        version >= 2 ? requiredInt(part, "fuel_fill_percent") : 100,
                        version >= 2 ? requiredInt(part, "separation_delay_ticks") : 0));
            }
            validateParts(parts);
            return new Document(name, parts);
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new IllegalArgumentException("Не удалось разобрать JSON чертежа: " + exception.getMessage(), exception);
        }
    }

    private static void validateName(final String name) {
        if (name == null || name.isBlank() || name.trim().length() > 64
                || name.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Имя чертежа должно содержать от 1 до 64 печатных символов.");
        }
    }

    private static void validateParts(final List<Part> parts) {
        if (parts == null || parts.size() > VehicleBlueprintEditor.MAX_PARTS) {
            throw new IllegalArgumentException("Недопустимое количество деталей в чертеже.");
        }
        final Set<BlueprintPosition> positions = new HashSet<>();
        for (Part part : parts) {
            if (part == null || part.component() == null || part.component().isBlank()) {
                throw new IllegalArgumentException("У детали отсутствует ID компонента.");
            }
            final ComponentId componentId = ComponentId.parse(part.component());
            if (VehiclePartCatalog.find(componentId).isEmpty()) {
                throw new IllegalArgumentException("Неизвестный компонент: " + part.component());
            }
            final BlueprintPosition position = new BlueprintPosition(part.x(), part.y(), part.z());
            if (part.x() < -64 || part.x() > 64 || part.y() < -64 || part.y() > 64
                    || part.z() < -64 || part.z() > 64) {
                throw new IllegalArgumentException("Координаты детали выходят за пределы -64…64.");
            }
            if (!positions.add(position)) {
                throw new IllegalArgumentException("В JSON есть две детали с одинаковыми координатами.");
            }
            if (part.stage() < 0 || part.stage() > VehicleBlueprintEditor.MAX_STAGE) {
                throw new IllegalArgumentException("Ступень должна быть от 0 до 7.");
            }
            try {
                VehicleFacing.valueOf(part.facing().toUpperCase(Locale.ROOT));
            } catch (RuntimeException exception) {
                throw new IllegalArgumentException("Недопустимое направление детали: " + part.facing());
            }
            if (Math.floorMod(part.rollDegrees(), 90) != 0) {
                throw new IllegalArgumentException("Крен должен быть кратен 90°.");
            }
            if (part.thrustLimitPercent() < 0 || part.thrustLimitPercent() > 100
                    || part.fuelFillPercent() < 0 || part.fuelFillPercent() > 100
                    || part.separationDelayTicks() < 0 || part.separationDelayTicks() > 200) {
                throw new IllegalArgumentException("Параметры компонента выходят за допустимые пределы.");
            }
            final VehiclePartCategory category = VehiclePartCatalog.find(componentId).orElseThrow().category();
            if (part.thrustLimitPercent() != 100
                    && category != VehiclePartCategory.ENGINE && category != VehiclePartCategory.ATTITUDE_CONTROL) {
                throw new IllegalArgumentException("Ограничение тяги доступно только двигателям и RCS.");
            }
            if (part.fuelFillPercent() != 100 && category != VehiclePartCategory.FUEL_TANK) {
                throw new IllegalArgumentException("Заполнение доступно только топливным бакам.");
            }
            if (part.separationDelayTicks() != 0 && category != VehiclePartCategory.DECOUPLER) {
                throw new IllegalArgumentException("Задержка доступна только разделителям.");
            }
        }
    }

    private static String requiredString(final JsonObject object, final String key) {
        final JsonElement element = object.get(key);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Поле '" + key + "' должно быть строкой.");
        }
        return element.getAsString();
    }

    private static int requiredInt(final JsonObject object, final String key) {
        final JsonElement element = object.get(key);
        if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Поле '" + key + "' должно быть целым числом.");
        }
        final double value = element.getAsDouble();
        if (!Double.isFinite(value) || value != Math.rint(value)
                || value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Поле '" + key + "' должно быть целым числом.");
        }
        return (int) value;
    }

    public record Part(String component, int x, int y, int z,
                       String facing, int stage, int rollDegrees,
                       int thrustLimitPercent, int fuelFillPercent, int separationDelayTicks) {
        public Part(String component, int x, int y, int z, String facing, int stage, int rollDegrees) {
            this(component, x, y, z, facing, stage, rollDegrees, 100, 100, 0);
        }
    }

    public record Document(String name, List<Part> parts) {
        public Document {
            parts = List.copyOf(parts);
        }
    }
}
