package dev.tigykalash.createorbital.client;

import net.minecraft.client.Minecraft;
import dev.tigykalash.createorbital.network.BlueprintSyncPayload;
import dev.tigykalash.createorbital.vehicle.BlueprintJsonCodec;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintConnectionAnalyzer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Interactive isometric VAB viewport. The server remains authoritative;
 * this client-side viewport previews edits made in this session.
 */
public final class VehicleAssemblyScreen extends Screen {
    private static final int BG = 0xFF0D141C;
    private static final int PANEL = 0xFF18232E;
    private static final int PANEL_2 = 0xFF202D39;
    private static final int ACCENT = 0xFF58C6E5;
    private static final int MUTED = 0xFF9BAFBE;
    private static final int GRID = 0xFF344653;
    private static final int[][] CUBOID_FACES = {
            {0,1,2,3}, {4,7,6,5}, {0,4,5,1},
            {3,2,6,7}, {0,3,7,4}, {1,5,6,2}
    };
    private static final CatalogEntry[] COMPONENT_CATALOG = {
            new CatalogEntry("command_module", "Командный модуль"),
            new CatalogEntry("structural_fuselage", "Фюзеляж"),
            new CatalogEntry("fuel_tank", "Топливный бак Orbital"),
            new CatalogEntry("engine", "Базовый двигатель Orbital"),
            new CatalogEntry("engine_liquid_small", "Жидкостный двигатель малый"),
            new CatalogEntry("engine_liquid_heavy", "Жидкостный двигатель тяжёлый"),
            new CatalogEntry("engine_vacuum", "Вакуумный двигатель"),
            new CatalogEntry("engine_solid_booster", "Твердотопливный ускоритель"),
            new CatalogEntry("engine_ion", "Ионный двигатель"),
            new CatalogEntry("engine_rcs", "Маневровый двигатель RCS"),
            new CatalogEntry("decoupler", "Разделитель ступеней"),
            new CatalogEntry("payload_bay", "Отсек нагрузки"),
            new CatalogEntry("landing_gear", "Посадочные опоры"),
            new CatalogEntry("create_fluid_tank", "Бак Create"),
            new CatalogEntry("propulsion_fluid_tank", "Бак Propulsion"),
            new CatalogEntry("propulsion_fluid_vessel", "Ёмкость Propulsion"),
            new CatalogEntry("propulsion_thruster", "Тяговый двигатель"),
            new CatalogEntry("propulsion_vector_thruster", "Векторный двигатель"),
            new CatalogEntry("propulsion_liquid_vector_thruster", "Жидкостный векторный"),
            new CatalogEntry("propulsion_ion_thruster", "Ионный двигатель"),
            new CatalogEntry("propulsion_solid_fuel_thruster", "Твердотопливный двигатель"),
            new CatalogEntry("propulsion_rcs_thruster", "RCS-двигатель"),
            new CatalogEntry("propulsion_single_rcs_thruster", "Малый RCS")
    };

    private final List<PreviewPart> preview = new ArrayList<>();
    private final java.util.Deque<List<PreviewPart>> undoHistory = new java.util.ArrayDeque<>();
    private final java.util.Deque<List<PreviewPart>> redoHistory = new java.util.ArrayDeque<>();
    private boolean restoringHistory;
    private int newPartRollDegrees;
    private int gridStepIndex;
    private static final int[] GRID_STEPS = {1, 2, 5, 10};
    private final List<String> validationMessages = new ArrayList<>();
    private List<BlueprintSyncPayload.BlueprintEntry> savedBlueprints = List.of();
    private int savedBlueprintPage;
    private String savedBlueprintSearchQuery = "";
    private static final int SAVED_BLUEPRINT_PAGE_SIZE = 10;
    private boolean showValidation;
    private boolean validationHasErrors;
    private boolean catalogOpen;
    private boolean listOpen;
    private boolean componentListOpen;
    private int componentListPage;
    private String componentSearchQuery = "";
    private final Set<Integer> collapsedComponentStages = new HashSet<>();
    private static final int COMPONENT_LIST_PAGE_SIZE = 12;
    private EditBox blueprintId, blueprintName, component, px, py, pz, facing, stage;
    private float cameraYaw = 0.65f;
    private float cameraPitch = 0.28f;
    private float zoom = 15f;
    private boolean dragging;
    private boolean moveMode;
    private boolean draggingPart;
    private boolean draggingPartGroup;
    private final List<Integer> draggingPartGroupIndices = new ArrayList<>();
    private final List<GridPosition> draggingPartGroupStartPositions = new ArrayList<>();
    private int draggingPartCurrentDx, draggingPartCurrentDz;
    private boolean draggingGizmo;
    private int gizmoAxis = -1;
    private double gizmoPointerStartX, gizmoPointerStartY;
    private double gizmoAxisScreenX, gizmoAxisScreenY;
    private final List<Integer> gizmoGroupIndices = new ArrayList<>();
    private final List<GridPosition> gizmoGroupStartPositions = new ArrayList<>();
    private int gizmoGroupCurrentOffset;
    private Button moveModeButton;
    private Button layerButton;
    private Button settingsButton;
    private boolean settingsOpen;
    private boolean cleanView;
    private int visibleStage = -1;
    private double lastMouseX, lastMouseY;
    private double dragAccumX, dragAccumZ;
    private int dragStartX, dragStartZ;
    private int selected = -1;
    private final Set<Integer> multiSelection = new HashSet<>();
    private boolean marqueeDragging;
    private boolean marqueeAdditive;
    private double marqueeStartX, marqueeStartY, marqueeCurrentX, marqueeCurrentY;
    private int viewLeft, viewTop, viewRight, viewBottom;
    private String syncMessage = "Чертёж ещё не загружен";

    public VehicleAssemblyScreen() {
        super(Component.literal("Create: Orbital — Vehicle Assembly Building"));
    }

    @Override
    protected void init() {
        clearWidgets();
        int left = Math.max(8, (width - 860) / 2);
        int top = Math.max(8, (height - 500) / 2);
        updateViewportBounds();

        blueprintName = field(left + 12, top + 54, 160, "Имя ракеты");
        blueprintName.setValue("My first rocket");
        blueprintId = field(left + 12, top + 98, 160, "UUID чертежа");
        component = field(left + 666, top + 82, 180, "ID детали");
        component.setValue("command_module");
        px = field(left + 666, top + 126, 54, "X");
        py = field(left + 729, top + 126, 54, "Y");
        pz = field(left + 792, top + 126, 54, "Z");
        px.setValue("0"); py.setValue("5"); pz.setValue("0");
        facing = field(left + 666, top + 182, 110, "Направление");
        facing.setValue("up");
        stage = field(left + 790, top + 182, 56, "Ступень");
        stage.setValue("0");

        // Keep the exit control in the left column: the viewport may be clipped
        // on small GUI-scaled resolutions, but this button stays within the visible sidebar.
        addRenderableWidget(Button.builder(Component.literal("Выйти из редактора"), b -> closeVab())
                .bounds(left + 12, top + 260, 160, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Шаблон"), b -> createBlueprint("starter"))
                .bounds(left + 12, top + 132, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Пустой"), b -> createBlueprint("empty"))
                .bounds(left + 94, top + 132, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Список"), b -> requestBlueprintList())
                .bounds(left + 12, top + 160, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Каталог"), b -> {
            catalogOpen = !catalogOpen;
            syncMessage = catalogOpen ? "Выбери деталь в открывшемся каталоге." : "Каталог закрыт.";
        }).bounds(left + 94, top + 160, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Сохранить имя"), b -> renameBlueprint())
                .bounds(left + 12, top + 182, 160, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Экспорт JSON"), b -> exportBlueprintJson())
                .bounds(left + 12, top + 210, 160, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Импорт JSON"), b -> importBlueprintJson())
                .bounds(left + 12, top + 234, 160, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Отразить X"), b -> mirrorSelectedGroup("x"))
                .bounds(left + 12, top + 440, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Отразить Z"), b -> mirrorSelectedGroup("z"))
                .bounds(left + 94, top + 440, 78, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Группа -90°"), b -> rotateGroupY(-1))
                .bounds(left + 12, top + 468, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Группа +90°"), b -> rotateGroupY(1))
                .bounds(left + 94, top + 468, 78, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Добавить"), b -> addPart())
                .bounds(left + 666, top + 222, 86, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Удалить группу"), b -> removeSelected())
                .bounds(left + 758, top + 222, 88, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Крен -90°"), b -> rotateRoll(-90))
                .bounds(left + 666, top + 202, 86, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Крен +90°"), b -> rotateRoll(90))
                .bounds(left + 758, top + 202, 88, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Повернуть ось"), b -> setFacing())
                .bounds(left + 666, top + 254, 86, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Ступень"), b -> setStage())
                .bounds(left + 758, top + 254, 88, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Состав"), b -> openComponentList())
                .bounds(left + 666, top + 294, 86, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Проверка"), b -> {
            if (requireBlueprint()) {
                runPreviewValidation();
                send("orbital blueprint validate " + id());
            }
        }).bounds(left + 758, top + 294, 88, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Очистить"), b -> {
            if (!requireBlueprint()) return;
            pushUndo();
            preview.clear(); selected = -1; multiSelection.clear(); showValidation = false;
            send("orbital blueprint clear " + id());
            syncMessage = "Чертёж очищен.";
        }).bounds(left + 666, top + 326, 86, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Загрузить последний / UUID"), b -> requestBlueprint())
                .bounds(left + 666, top + 358, 180, 20).build());
        settingsButton = Button.builder(Component.literal("Настройки выбранной детали"), b -> {
            if (selected < 0 || selected >= preview.size()) {
                syncMessage = "Сначала выбери компонент в 3D-сборке.";
                return;
            }
            settingsOpen = true;
            catalogOpen = false;
            componentListOpen = false;
            listOpen = false;
        }).bounds(left + 666, top + 274, 180, 18).build();
        addRenderableWidget(settingsButton);
        addRenderableWidget(Button.builder(Component.literal("Сброс камеры"), b -> {
            cameraYaw = 0.65f; cameraPitch = 0.28f; zoom = 15f;
        }).bounds(left + 758, top + 326, 88, 20).build());
        moveModeButton = Button.builder(Component.literal("Режим перемещения: выкл"), b -> {
            moveMode = !moveMode;
            moveModeButton.setMessage(Component.literal("Режим перемещения: " + (moveMode ? "вкл" : "выкл")));
        }).bounds(left + 666, top + 446, 180, 20).build();
        addRenderableWidget(moveModeButton);
        addRenderableWidget(Button.builder(Component.literal("Переместить выбранную"), b -> moveSelected())
                .bounds(left + 666, top + 418, 180, 20).build());
        layerButton = Button.builder(Component.literal("Слои: все"), b -> {
            visibleStage = visibleStage < 7 ? visibleStage + 1 : -1;
            layerButton.setMessage(Component.literal(visibleStage < 0 ? "Слои: все" : "Слой: ступень " + visibleStage));
            if (selected >= 0 && selected < preview.size() && visibleStage >= 0 && preview.get(selected).stage != visibleStage) selected = -1;
            multiSelection.removeIf(index -> index < 0 || index >= preview.size()
                    || (visibleStage >= 0 && preview.get(index).stage != visibleStage));
        }).bounds(left + 666, top + 474, 180, 20).build();
        addRenderableWidget(layerButton);
        addRenderableWidget(Button.builder(Component.literal("Шаг сетки: 1"), b -> cycleGridStep())
                .bounds(left + 758, top + 474, 88, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Отменить"), b -> undoEdit())
                .bounds(left + 666, top + 390, 86, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Повторить"), b -> redoEdit())
                .bounds(left + 758, top + 390, 88, 20).build());
    }

    private EditBox field(int x, int y, int w, String hint) {
        EditBox box = new EditBox(font, x, y, w, 20, Component.literal(hint));
        box.setHint(Component.literal(hint));
        addRenderableWidget(box);
        return box;
    }

    private String safeName() {
        String value = blueprintName.getValue().trim();
        if (value.length() > 64) value = value.substring(0, 64);
        return value.isBlank() ? "Rocket" : value;
    }
    private String id() {
        try { return UUID.fromString(blueprintId.getValue().trim()).toString(); }
        catch (IllegalArgumentException ignored) { return "00000000-0000-0000-0000-000000000000"; }
    }
    private boolean hasBlueprint() {
        try {
            UUID parsed = UUID.fromString(blueprintId.getValue().trim());
            return !parsed.equals(new UUID(0L, 0L));
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }
    private boolean requireBlueprint() {
        if (hasBlueprint()) return true;
        syncMessage = "Сначала создай чертёж кнопкой «Шаблон» или «Пустой».";
        return false;
    }
    private void renameBlueprint() {
        if (!requireBlueprint()) return;
        String name = safeName().replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        if (name.isBlank()) {
            syncMessage = "Введи название из букв или цифр.";
            return;
        }
        send("orbital blueprint rename " + id() + " " + name);
        syncMessage = "Сохраняю название чертежа…";
    }

    private void exportBlueprintJson() {
        if (!requireBlueprint()) return;
        try {
            final List<BlueprintJsonCodec.Part> parts = preview.stream()
                    .map(part -> new BlueprintJsonCodec.Part(
                            componentIdFor(part.name), part.x, part.y, part.z,
                            part.facing, part.stage, part.rollDegrees,
                            part.thrustLimitPercent, part.fuelFillPercent, part.separationDelayTicks))
                    .toList();
            final String json = BlueprintJsonCodec.encode(safeName(), parts);
            Minecraft.getInstance().keyboardHandler.setClipboard(json);
            syncMessage = "JSON чертежа скопирован в буфер обмена (" + parts.size() + " деталей).";
        } catch (IllegalArgumentException exception) {
            syncMessage = "Экспорт не выполнен: " + exception.getMessage();
        }
    }

    private void importBlueprintJson() {
        final String clipboard = Minecraft.getInstance().keyboardHandler.getClipboard();
        try {
            final BlueprintJsonCodec.Document document = BlueprintJsonCodec.decode(clipboard);
            final List<BlueprintSyncPayload.PartData> parts = document.parts().stream()
                    .map(part -> new BlueprintSyncPayload.PartData(
                            part.component(), part.x(), part.y(), part.z(),
                            part.facing(), part.stage(), part.rollDegrees(),
                            part.thrustLimitPercent(), part.fuelFillPercent(), part.separationDelayTicks()))
                    .toList();
            PacketDistributor.sendToServer(new BlueprintSyncPayload.ImportRequest(document.name(), parts));
            blueprintName.setValue(document.name());
            syncMessage = "Отправлен импорт чертежа «" + document.name() + "» (" + parts.size() + " деталей)…";
        } catch (IllegalArgumentException exception) {
            syncMessage = "Импорт не выполнен: " + exception.getMessage();
        }
    }

    private void createBlueprint(String mode) {
        preview.clear();
        undoHistory.clear();
        redoHistory.clear();
        selected = -1;
        showValidation = false;
        catalogOpen = false;
        blueprintId.setValue("");
        syncMessage = mode.equals("starter")
                ? "Создаю стартовый шаблон на сервере…"
                : "Создаю пустой чертёж на сервере…";
        PacketDistributor.sendToServer(new BlueprintSyncPayload.Request("", mode, safeName()));
    }
    private static String clean(EditBox b) { return b.getValue().trim().replaceAll("[^a-zA-Z0-9:_-]", ""); }
    private static int integer(EditBox b) {
        try { return Integer.parseInt(b.getValue().trim()); } catch (NumberFormatException ignored) { return 0; }
    }
    private void send(String command) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.connection.sendCommand(command);
    }
    private List<PreviewPart> copyPreview() {
        return preview.stream().map(PreviewPart::copy).toList();
    }

    private void pushUndo() {
        if (restoringHistory) return;
        undoHistory.addLast(copyPreview());
        while (undoHistory.size() > 50) undoHistory.removeFirst();
        redoHistory.clear();
    }

    private void undoEdit() {
        if (undoHistory.isEmpty()) {
            syncMessage = "Нет действий для отмены.";
            return;
        }
        redoHistory.addLast(copyPreview());
        restorePreview(undoHistory.removeLast(), "Действие отменено.");
    }

    private void redoEdit() {
        if (redoHistory.isEmpty()) {
            syncMessage = "Нет действий для повтора.";
            return;
        }
        undoHistory.addLast(copyPreview());
        restorePreview(redoHistory.removeLast(), "Действие повторено.");
    }

    private void restorePreview(List<PreviewPart> target, String message) {
        if (!requireBlueprint()) return;
        restoringHistory = true;
        try {
            final List<BlueprintSyncPayload.PartData> parts = target.stream()
                    .map(part -> new BlueprintSyncPayload.PartData(
                            componentIdFor(part.name), part.x, part.y, part.z,
                            part.facing, part.stage, part.rollDegrees,
                            part.thrustLimitPercent, part.fuelFillPercent, part.separationDelayTicks))
                    .toList();
            PacketDistributor.sendToServer(new BlueprintSyncPayload.ReplaceRequest(id(), parts));
            preview.clear();
            target.stream().map(PreviewPart::copy).forEach(preview::add);
            multiSelection.clear();
            selected = preview.isEmpty() ? -1 : Math.min(Math.max(0, selected), preview.size() - 1);
            if (selected >= 0) multiSelection.add(selected);
            showValidation = false;
            syncMessage = message + " Отправлен один атомарный запрос восстановления (" + parts.size() + " деталей).";
            refreshSelectedFields();
        } finally {
            restoringHistory = false;
        }
    }

    private static String componentIdFor(String component) {
        return switch (component) {
            case "command_module" -> "create_orbital:command_module";
            case "structural_fuselage" -> "create_orbital:structural_fuselage";
            case "fuel_tank" -> "create_orbital:fuel_tank";
            case "engine" -> "create_orbital:engine";
            case "engine_liquid_small" -> "create_orbital:engine_liquid_small";
            case "engine_liquid_heavy" -> "create_orbital:engine_liquid_heavy";
            case "engine_vacuum" -> "create_orbital:engine_vacuum";
            case "engine_solid_booster" -> "create_orbital:engine_solid_booster";
            case "engine_ion" -> "create_orbital:engine_ion";
            case "engine_rcs" -> "create_orbital:engine_rcs";
            case "decoupler" -> "create_orbital:decoupler";
            case "payload_bay" -> "create_orbital:payload_bay";
            case "landing_gear" -> "create_orbital:landing_gear";
            case "create_fluid_tank" -> "create:fluid_tank";
            case "propulsion_fluid_tank" -> "createpropulsion:platinum_fluid_tank";
            case "propulsion_fluid_vessel" -> "createpropulsion:platinum_fluid_vessel";
            case "propulsion_thruster" -> "createpropulsion:thruster";
            case "propulsion_vector_thruster" -> "createpropulsion:vector_thruster";
            case "propulsion_liquid_vector_thruster" -> "createpropulsion:liquid_vector_thruster";
            case "propulsion_ion_thruster" -> "createpropulsion:ion_thruster";
            case "propulsion_solid_fuel_thruster" -> "createpropulsion:solid_fuel_thruster";
            case "propulsion_rcs_thruster" -> "createpropulsion:rcs_thruster";
            case "propulsion_single_rcs_thruster" -> "createpropulsion:single_rcs_thruster";
            default -> component;
        };
    }

    private void refreshSelectedFields() {
        if (selected < 0 || selected >= preview.size()) return;
        PreviewPart part = preview.get(selected);
        component.setValue(part.name);
        px.setValue(Integer.toString(part.x));
        py.setValue(Integer.toString(part.y));
        pz.setValue(Integer.toString(part.z));
        facing.setValue(part.facing);
        stage.setValue(Integer.toString(part.stage));
    }

    private void addPart() {
        if (!requireBlueprint()) return;
        int x = integer(px), y = integer(py), z = integer(pz), st = Math.max(0, Math.min(7, integer(stage)));
        String part = componentAlias(component.getValue()), dir = clean(facing);
        if (part.isBlank()) return;
        pushUndo();
        preview.add(new PreviewPart(part, x, y, z, st, dir, newPartRollDegrees));
        selected = preview.size() - 1;
        showValidation = false;
        send("orbital blueprint add " + id() + " " + part + " " + x + " " + y + " " + z + " " + dir + " " + st);
        if (newPartRollDegrees != 0) {
            send("orbital blueprint roll " + id() + " " + x + " " + y + " " + z + " " + newPartRollDegrees);
        }
        newPartRollDegrees = 0;
    }
    private void removeSelected() {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) return;
        final List<Integer> indices = multiSelection.size() > 1 && multiSelection.contains(selected)
                ? multiSelection.stream().filter(i -> i >= 0 && i < preview.size()).sorted().toList()
                : List.of(selected);
        final String positions = indices.stream().map(preview::get)
                .map(part -> part.x + "," + part.y + "," + part.z)
                .collect(java.util.stream.Collectors.joining(";"));
        pushUndo();
        if (indices.size() == 1) {
            PreviewPart part = preview.get(indices.get(0));
            send("orbital blueprint remove " + id() + " " + part.x + " " + part.y + " " + part.z);
        } else {
            send("orbital blueprint remove-group " + id() + " " + positions);
        }
        indices.stream().sorted(java.util.Comparator.reverseOrder()).forEach(index -> preview.remove((int) index));
        selected = -1;
        multiSelection.clear();
        showValidation = false;
        syncMessage = indices.size() == 1 ? "Деталь удалена." : "Удалена группа из " + indices.size() + " деталей.";
    }
    private void setFacing() {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) return;
        PreviewPart p = preview.get(selected);
        String direction = clean(facing);
        if (!p.facing.equals(direction)) pushUndo();
        send("orbital blueprint facing " + id() + " " + p.x + " " + p.y + " " + p.z + " " + direction);
        p.facing = direction;
        showValidation = false;
    }

    private void moveSelected() {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) return;
        PreviewPart p = preview.get(selected);
        int x = Math.max(-64, Math.min(64, integer(px)));
        int y = Math.max(-64, Math.min(64, integer(py)));
        int z = Math.max(-64, Math.min(64, integer(pz)));
        movePartTo(p, x, y, z);
    }
    private void setStage() {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) return;
        int targetStage = Math.max(0, Math.min(7, integer(stage)));
        List<Integer> indices = multiSelection.size() > 1 && multiSelection.contains(selected)
                ? multiSelection.stream().filter(i -> i >= 0 && i < preview.size()).sorted().toList()
                : List.of(selected);
        if (indices.stream().allMatch(i -> preview.get(i).stage == targetStage)) return;
        pushUndo();
        if (indices.size() == 1) {
            PreviewPart part = preview.get(indices.get(0));
            send("orbital blueprint stage " + id() + " " + part.x + " " + part.y + " " + part.z + " " + targetStage);
            part.stage = targetStage;
            syncMessage = "Ступень детали изменена на S" + targetStage + ".";
        } else {
            String positions = indices.stream().map(i -> preview.get(i))
                    .map(p -> p.x + "," + p.y + "," + p.z)
                    .collect(java.util.stream.Collectors.joining(";"));
            send("orbital blueprint stage-group " + id() + " " + targetStage + " " + positions);
            for (int index : indices) preview.get(index).stage = targetStage;
            syncMessage = "Ступень S" + targetStage + " назначена группе из " + indices.size() + " деталей.";
        }
        showValidation = false;
    }

    private void selectStageGroup(int stageIndex, boolean additive) {
        if (stageIndex < 0 || stageIndex > 7) return;
        if (!additive) {
            multiSelection.clear();
            selected = -1;
            visibleStage = stageIndex;
            if (layerButton != null) layerButton.setMessage(Component.literal("Слой: ступень " + stageIndex));
        } else {
            visibleStage = -1;
            if (layerButton != null) layerButton.setMessage(Component.literal("Слои: все"));
        }
        int added = 0;
        for (int i = 0; i < preview.size(); i++) {
            if (preview.get(i).stage == stageIndex) {
                if (multiSelection.add(i)) added++;
                if (selected < 0) selected = i;
            }
        }
        if (!additive && selected >= 0) {
            multiSelection.clear();
            for (int i = 0; i < preview.size(); i++) {
                if (preview.get(i).stage == stageIndex) multiSelection.add(i);
            }
        }
        if (selected >= 0 && selected < preview.size()) refreshSelectedFields();
        componentListOpen = false;
        catalogOpen = false;
        listOpen = false;
        showValidation = false;
        syncMessage = "Ступень S" + stageIndex + ": выбрано " + multiSelection.size()
                + " деталей" + (additive ? " · добавлено " + added + " к группе." : ".");
    }

    private void cycleGridStep() {
        gridStepIndex = (gridStepIndex + 1) % GRID_STEPS.length;
        syncMessage = "Шаг перемещения: " + GRID_STEPS[gridStepIndex] + " блок.";
        for (var widget : renderables) {
            if (widget instanceof Button button && button.getMessage().getString().startsWith("Шаг сетки:")) {
                button.setMessage(Component.literal("Шаг сетки: " + GRID_STEPS[gridStepIndex]));
            }
        }
    }

    private void moveSelectedBy(int dx, int dy, int dz) {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) {
            syncMessage = "Выбери деталь, чтобы переместить её.";
            return;
        }
        if (multiSelection.size() > 1 && multiSelection.contains(selected)) {
            translateSelection(dx, dy, dz);
            return;
        }
        PreviewPart part = preview.get(selected);
        movePartTo(part,
                Math.max(-64, Math.min(64, part.x + dx)),
                Math.max(-64, Math.min(64, part.y + dy)),
                Math.max(-64, Math.min(64, part.z + dz)));
    }

    private void translateSelection(int dx, int dy, int dz) {
        if (!requireBlueprint()) return;
        List<Integer> indices = multiSelection.stream().filter(i -> i >= 0 && i < preview.size()).sorted().toList();
        if (indices.isEmpty()) return;
        Set<GridPosition> selectedPositions = new HashSet<>();
        for (int index : indices) {
            PreviewPart part = preview.get(index);
            if (part.x + dx < -64 || part.x + dx > 64 || part.y + dy < -64 || part.y + dy > 64
                    || part.z + dz < -64 || part.z + dz > 64) {
                syncMessage = "Группа не перемещена: часть выйдет за границы -64…64."; return;
            }
            selectedPositions.add(new GridPosition(part.x, part.y, part.z));
        }
        Set<GridPosition> targets = new HashSet<>();
        for (int index : indices) {
            PreviewPart part = preview.get(index);
            GridPosition target = new GridPosition(part.x + dx, part.y + dy, part.z + dz);
            if (!targets.add(target) || preview.stream().anyMatch(other ->
                    !selectedPositions.contains(new GridPosition(other.x, other.y, other.z))
                            && other.x == target.x() && other.y == target.y() && other.z == target.z())) {
                syncMessage = "Группа не перемещена: целевая клетка занята."; return;
            }
        }
        if (dx == 0 && dy == 0 && dz == 0) return;
        pushUndo();
        String positions = indices.stream().map(i -> preview.get(i))
                .map(p -> p.x + "," + p.y + "," + p.z)
                .collect(java.util.stream.Collectors.joining(";"));
        send("orbital blueprint translate " + id() + " " + dx + " " + dy + " " + dz + " " + positions);
        for (int index : indices) {
            PreviewPart part = preview.get(index); part.x += dx; part.y += dy; part.z += dz; part.commitDragOrigin();
        }
        refreshSelectedFields(); showValidation = false;
        syncMessage = "Группа из " + indices.size() + " деталей отправлена на сервер одним переносом.";
    }
    private void movePartTo(PreviewPart part, int x, int y, int z) {
        if (part.x == x && part.y == y && part.z == z) return;
        pushUndo();
        int fromX = part.x, fromY = part.y, fromZ = part.z;
        send("orbital blueprint move " + id() + " " + fromX + " " + fromY + " " + fromZ
                + " " + x + " " + y + " " + z);
        part.x = x;
        part.y = y;
        part.z = z;
        part.commitDragOrigin();
        px.setValue(Integer.toString(x));
        py.setValue(Integer.toString(y));
        pz.setValue(Integer.toString(z));
        showValidation = false;
        syncMessage = "Перемещение отправлено на сервер.";
    }

    private void duplicateGroupSelection() {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) return;
        final List<Integer> indices = multiSelection.stream()
                .filter(i -> i >= 0 && i < preview.size()).sorted().toList();
        if (indices.isEmpty()) {
            syncMessage = "Выбери группу для копирования.";
            return;
        }
        if (preview.size() + indices.size() > 4096) {
            syncMessage = "Нельзя скопировать группу: превышен лимит деталей чертежа.";
            return;
        }
        final int step = GRID_STEPS[gridStepIndex];
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int index : indices) {
            PreviewPart part = preview.get(index);
            minX = Math.min(minX, part.x); minY = Math.min(minY, part.y); minZ = Math.min(minZ, part.z);
            maxX = Math.max(maxX, part.x); maxY = Math.max(maxY, part.y); maxZ = Math.max(maxZ, part.z);
        }
        final int spanX = maxX - minX + step;
        final int spanY = maxY - minY + step;
        final int spanZ = maxZ - minZ + step;
        final List<int[]> offsets = new ArrayList<>();
        if (spanX <= 128) { offsets.add(new int[]{spanX,0,0}); offsets.add(new int[]{-spanX,0,0}); }
        if (spanZ <= 128) { offsets.add(new int[]{0,0,spanZ}); offsets.add(new int[]{0,0,-spanZ}); }
        if (spanY <= 128) { offsets.add(new int[]{0,spanY,0}); offsets.add(new int[]{0,-spanY,0}); }
        final Set<String> occupied = new HashSet<>();
        for (PreviewPart part : preview) occupied.add(positionKey(part.x, part.y, part.z));
        for (int[] offset : offsets) {
            final int dx = offset[0], dy = offset[1], dz = offset[2];
            final Set<String> destinations = new HashSet<>();
            boolean valid = true;
            for (int index : indices) {
                PreviewPart part = preview.get(index);
                int x = part.x + dx, y = part.y + dy, z = part.z + dz;
                String key = positionKey(x, y, z);
                if (x < -64 || x > 64 || y < -64 || y > 64 || z < -64 || z > 64
                        || occupied.contains(key) || !destinations.add(key)) {
                    valid = false;
                    break;
                }
            }
            if (!valid) continue;

            pushUndo();
            String positions = indices.stream().map(preview::get)
                    .map(part -> part.x + "," + part.y + "," + part.z)
                    .collect(java.util.stream.Collectors.joining(";"));
            send("orbital blueprint duplicate-group " + id() + " " + dx + " " + dy + " " + dz + " " + positions);
            final List<Integer> created = new ArrayList<>();
            int newSelected = -1;
            for (int index : indices) {
                PreviewPart source = preview.get(index);
                PreviewPart copy = new PreviewPart(source.name, source.x + dx, source.y + dy, source.z + dz,
                        source.stage, source.facing, source.rollDegrees, source.thrustLimitPercent,
                        source.fuelFillPercent, source.separationDelayTicks);
                int newIndex = preview.size();
                preview.add(copy);
                created.add(newIndex);
                if (index == selected) newSelected = newIndex;
            }
            multiSelection.clear();
            multiSelection.addAll(created);
            selected = newSelected >= 0 ? newSelected : created.get(0);
            refreshSelectedFields();
            showValidation = false;
            syncMessage = "Создана копия группы: " + created.size() + " деталей. Смещение: "
                    + dx + ", " + dy + ", " + dz + ".";
            return;
        }
        syncMessage = "Рядом нет свободного направления для копирования группы.";
    }

    private void duplicateSelected() {
        if (multiSelection.size() > 1 && multiSelection.contains(selected)) {
            duplicateGroupSelection();
            return;
        }
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) {
            syncMessage = "Выбери деталь для копирования.";
            return;
        }
        PreviewPart source = preview.get(selected);
        int[][] offsets = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for (int[] offset : offsets) {
            int x = source.x + offset[0];
            int y = source.y + offset[1];
            int z = source.z + offset[2];
            if (x < -64 || x > 64 || y < -64 || y > 64 || z < -64 || z > 64) continue;
            boolean occupied = preview.stream().anyMatch(part ->
                    part.x == x && part.y == y && part.z == z);
            if (occupied) continue;
            component.setValue(componentAlias(source.name));
            px.setValue(Integer.toString(x));
            py.setValue(Integer.toString(y));
            pz.setValue(Integer.toString(z));
            facing.setValue(source.facing);
            stage.setValue(Integer.toString(source.stage));
            newPartRollDegrees = source.rollDegrees;
            addPart();
            syncMessage = "Копия детали добавлена рядом с оригиналом.";
            return;
        }
        syncMessage = "Рядом нет свободной клетки для копии.";
    }

    private void rotateRoll(int direction) {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) {
            syncMessage = "Выбери деталь для поворота крена.";
            return;
        }
        PreviewPart part = preview.get(selected);
        int next = Math.floorMod(part.rollDegrees + direction, 360);
        if (next == part.rollDegrees) return;
        pushUndo();
        part.rollDegrees = next;
        send("orbital blueprint roll " + id() + " " + part.x + " " + part.y + " " + part.z + " " + next);
        showValidation = false;
        syncMessage = "Крен компонента: " + next + "°.";
    }

    private void mirrorSelectedGroup(String axis) {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) {
            syncMessage = "Выбери опорную деталь для отражения группы.";
            return;
        }
        final List<Integer> indices = multiSelection.size() > 1 && multiSelection.contains(selected)
                ? multiSelection.stream().filter(i -> i >= 0 && i < preview.size()).sorted().toList()
                : List.of(selected);
        final PreviewPart pivot = preview.get(selected);
        final Set<Integer> selectedIndices = new HashSet<>(indices);
        final Set<String> destinations = new HashSet<>();
        final List<PreviewMirror> mirrors = new ArrayList<>();
        for (int index : indices) {
            PreviewPart part = preview.get(index);
            int x = axis.equals("x") ? 2 * pivot.x - part.x : part.x;
            int z = axis.equals("z") ? 2 * pivot.z - part.z : part.z;
            if (x < -64 || x > 64 || part.y < -64 || part.y > 64 || z < -64 || z > 64) {
                syncMessage = "Отражение отменено: группа выходит за границы чертежа.";
                return;
            }
            String key = positionKey(x, part.y, z);
            if (!destinations.add(key)) {
                syncMessage = "Отражение отменено: детали совпадут по координатам.";
                return;
            }
            for (int otherIndex = 0; otherIndex < preview.size(); otherIndex++) {
                if (selectedIndices.contains(otherIndex)) continue;
                PreviewPart other = preview.get(otherIndex);
                if (other.x == x && other.y == part.y && other.z == z) {
                    syncMessage = "Отражение отменено: целевая клетка занята невыбранной деталью.";
                    return;
                }
            }
            String facing = part.facing;
            if (axis.equals("x")) {
                if ("east".equals(facing)) facing = "west";
                else if ("west".equals(facing)) facing = "east";
            } else {
                if ("north".equals(facing)) facing = "south";
                else if ("south".equals(facing)) facing = "north";
            }
            mirrors.add(new PreviewMirror(index, x, z, facing, Math.floorMod(-part.rollDegrees, 360)));
        }

        pushUndo();
        String positions = indices.stream().map(preview::get)
                .map(part -> part.x + "," + part.y + "," + part.z)
                .collect(java.util.stream.Collectors.joining(";"));
        send("orbital blueprint mirror-group " + id() + " " + axis + " "
                + pivot.x + " " + pivot.y + " " + pivot.z + " " + positions);
        for (PreviewMirror mirror : mirrors) {
            PreviewPart part = preview.get(mirror.index());
            part.x = mirror.x();
            part.z = mirror.z();
            part.facing = mirror.facing();
            part.rollDegrees = mirror.rollDegrees();
            part.commitDragOrigin();
        }
        refreshSelectedFields();
        showValidation = false;
        syncMessage = "Группа из " + mirrors.size() + " деталей отражена по оси " + axis.toUpperCase(java.util.Locale.ROOT) + ".";
    }

    private void rotateGroupY(int quarterTurns) {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) {
            syncMessage = "Выбери опорную деталь для поворота группы.";
            return;
        }
        final List<Integer> indices = multiSelection.size() > 1 && multiSelection.contains(selected)
                ? multiSelection.stream().filter(i -> i >= 0 && i < preview.size()).sorted().toList()
                : List.of(selected);
        final PreviewPart pivot = preview.get(selected);
        final int turns = Math.floorMod(quarterTurns, 4);
        if (turns == 0) return;

        final Set<Integer> selectedIndices = new HashSet<>(indices);
        final Set<String> destinationCells = new HashSet<>();
        final List<PreviewRotation> rotations = new ArrayList<>();
        for (int index : indices) {
            PreviewPart part = preview.get(index);
            int relativeX = part.x - pivot.x;
            int relativeZ = part.z - pivot.z;
            String nextFacing = part.facing;
            int nextRoll = part.rollDegrees;
            for (int turn = 0; turn < turns; turn++) {
                int nextX = -relativeZ;
                relativeZ = relativeX;
                relativeX = nextX;
                nextFacing = rotateFacingClockwise(nextFacing);
                if ("up".equals(nextFacing)) nextRoll = Math.floorMod(nextRoll - 90, 360);
                else if ("down".equals(nextFacing)) nextRoll = Math.floorMod(nextRoll + 90, 360);
            }
            int x = pivot.x + relativeX;
            int y = part.y;
            int z = pivot.z + relativeZ;
            if (x < -64 || x > 64 || y < -64 || y > 64 || z < -64 || z > 64) {
                syncMessage = "Поворот отменён: группа выходит за границы чертежа.";
                return;
            }
            String targetKey = positionKey(x, y, z);
            if (!destinationCells.add(targetKey)) {
                syncMessage = "Поворот отменён: детали совпадут по координатам.";
                return;
            }
            boolean blocked = false;
            for (int otherIndex = 0; otherIndex < preview.size(); otherIndex++) {
                if (selectedIndices.contains(otherIndex)) continue;
                PreviewPart other = preview.get(otherIndex);
                if (positionKey(other.x, other.y, other.z).equals(targetKey)) {
                    blocked = true;
                    break;
                }
            }
            if (blocked) {
                syncMessage = "Поворот отменён: целевая клетка занята невыбранной деталью.";
                return;
            }
            rotations.add(new PreviewRotation(index, x, y, z, nextFacing, nextRoll));
        }

        pushUndo();
        String positions = indices.stream().map(preview::get)
                .map(part -> part.x + "," + part.y + "," + part.z)
                .collect(java.util.stream.Collectors.joining(";"));
        send("orbital blueprint rotate-group " + id() + " " + quarterTurns + " "
                + pivot.x + " " + pivot.y + " " + pivot.z + " " + positions);
        for (PreviewRotation rotation : rotations) {
            PreviewPart part = preview.get(rotation.index());
            part.x = rotation.x();
            part.y = rotation.y();
            part.z = rotation.z();
            part.facing = rotation.facing();
            part.rollDegrees = rotation.rollDegrees();
            part.commitDragOrigin();
        }
        refreshSelectedFields();
        showValidation = false;
        syncMessage = "Группа из " + rotations.size() + " деталей повёрнута на "
                + (quarterTurns > 0 ? "+" : "") + (quarterTurns * 90) + "° вокруг выбранной опоры.";
    }

    private static String positionKey(int x, int y, int z) {
        return x + ":" + y + ":" + z;
    }

    private static String rotateFacingClockwise(String facing) {
        return switch (facing) {
            case "north" -> "east";
            case "east" -> "south";
            case "south" -> "west";
            case "west" -> "north";
            default -> facing;
        };
    }

    private void rotateSelected(int direction) {
        if (!requireBlueprint() || selected < 0 || selected >= preview.size()) {
            syncMessage = "Выбери деталь для поворота.";
            return;
        }
        PreviewPart part = preview.get(selected);
        String[] directions = {"north", "east", "south", "west", "up", "down"};
        int current = java.util.Arrays.asList(directions).indexOf(part.facing);
        if (current < 0) current = 0;
        String next = directions[Math.floorMod(current + direction, directions.length)];
        facing.setValue(next);
        setFacing();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            cleanView = !cleanView;
            if (cleanView) {
                settingsOpen = false;
                componentListOpen = false;
                catalogOpen = false;
                listOpen = false;
                showValidation = false;
                setFocused(null);
            }
            updateViewportBounds();
            return true;
        }
        // Escape is handled before focused widgets so EditBox/search controls
        // cannot trap the user inside the non-pausing VAB screen.
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            if (settingsOpen) {
                settingsOpen = false;
            } else if (componentListOpen) {
                componentListOpen = false;
            } else if (listOpen) {
                listOpen = false;
            } else if (catalogOpen) {
                catalogOpen = false;
            } else {
                closeVab();
            }
            return true;
        }
        if (settingsOpen) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) settingsOpen = false;
            return true;
        }
        if (listOpen) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                listOpen = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!savedBlueprintSearchQuery.isEmpty()) {
                    savedBlueprintSearchQuery = savedBlueprintSearchQuery.substring(0,
                            savedBlueprintSearchQuery.length() - 1);
                    savedBlueprintPage = 0;
                }
                return true;
            }
            if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && keyCode == GLFW.GLFW_KEY_A) {
                savedBlueprintSearchQuery = "";
                savedBlueprintPage = 0;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_PAGE_UP || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
                int pages = savedBlueprintPageCount();
                savedBlueprintPage = Math.max(0, Math.min(pages - 1,
                        savedBlueprintPage + (keyCode == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1)));
                return true;
            }
            return true;
        }
        if (componentListOpen) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                componentListOpen = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (!componentSearchQuery.isEmpty()) {
                    componentSearchQuery = componentSearchQuery.substring(0, componentSearchQuery.length() - 1);
                    componentListPage = 0;
                }
                return true;
            }
            if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && keyCode == GLFW.GLFW_KEY_A) {
                componentSearchQuery = "";
                componentListPage = 0;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_PAGE_UP || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
                int pages = componentListPageCount();
                componentListPage = Math.max(0, Math.min(pages - 1,
                        componentListPage + (keyCode == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1)));
                return true;
            }
            return true;
        }
        if (getFocused() instanceof EditBox || catalogOpen || listOpen) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0) {
            if (keyCode == GLFW.GLFW_KEY_Z) { undoEdit(); return true; }
            if (keyCode == GLFW.GLFW_KEY_Y) { redoEdit(); return true; }
        }
        int step = GRID_STEPS[gridStepIndex] * ((modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 5 : 1);
        switch (keyCode) {
            case GLFW.GLFW_KEY_LEFT -> moveSelectedBy(-step, 0, 0);
            case GLFW.GLFW_KEY_RIGHT -> moveSelectedBy(step, 0, 0);
            case GLFW.GLFW_KEY_UP -> moveSelectedBy(0, 0, -step);
            case GLFW.GLFW_KEY_DOWN -> moveSelectedBy(0, 0, step);
            case GLFW.GLFW_KEY_PAGE_UP -> moveSelectedBy(0, step, 0);
            case GLFW.GLFW_KEY_PAGE_DOWN -> moveSelectedBy(0, -step, 0);
            case GLFW.GLFW_KEY_DELETE, GLFW.GLFW_KEY_BACKSPACE -> removeSelected();
            case GLFW.GLFW_KEY_D -> duplicateSelected();
            case GLFW.GLFW_KEY_Q -> rotateSelected(-1);
            case GLFW.GLFW_KEY_E -> rotateSelected(1);
            case GLFW.GLFW_KEY_Z -> rotateGroupY(-1);
            case GLFW.GLFW_KEY_X -> rotateGroupY(1);
            case GLFW.GLFW_KEY_F -> rotateRoll(-90);
            case GLFW.GLFW_KEY_R -> rotateRoll(90);
            default -> {
                if (keyCode >= GLFW.GLFW_KEY_0 && keyCode <= GLFW.GLFW_KEY_7
                        && selected >= 0 && selected < preview.size()) {
                    stage.setValue(Integer.toString(keyCode - GLFW.GLFW_KEY_0));
                    setStage();
                } else {
                    return super.keyPressed(keyCode, scanCode, modifiers);
                }
            }
        }
        return true;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (cleanView) return true;
        if (listOpen) {
            if (!Character.isISOControl(codePoint) && savedBlueprintSearchQuery.length() < 48
                    && (Character.isLetterOrDigit(codePoint) || Character.isWhitespace(codePoint)
                    || codePoint == '_' || codePoint == '-' || codePoint == ':' || codePoint == ',' || codePoint == '.')) {
                savedBlueprintSearchQuery += Character.toLowerCase(codePoint);
                savedBlueprintPage = 0;
            }
            return true;
        }
        if (componentListOpen) {
            if (!Character.isISOControl(codePoint) && componentSearchQuery.length() < 40
                    && (Character.isLetterOrDigit(codePoint) || Character.isWhitespace(codePoint)
                    || codePoint == '_' || codePoint == '-' || codePoint == ':' || codePoint == ',' || codePoint == '.')) {
                componentSearchQuery += Character.toLowerCase(codePoint);
                componentListPage = 0;
            }
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    private List<dev.tigykalash.createorbital.vehicle.VehicleBlueprintStageAnalyzer.StageSummary>
            analyzePreviewStages() {
        final List<dev.tigykalash.createorbital.vehicle.VehicleBlueprint.PartPlacement> placements =
                preview.stream().map(part -> new dev.tigykalash.createorbital.vehicle.VehicleBlueprint.PartPlacement(
                        dev.tigykalash.createorbital.vehicle.ComponentId.parse(componentIdFor(part.name)),
                        new dev.tigykalash.createorbital.vehicle.BlueprintPosition(part.x, part.y, part.z),
                        dev.tigykalash.createorbital.vehicle.VehicleFacing.valueOf(
                                part.facing.toUpperCase(java.util.Locale.ROOT)),
                        part.stage, part.rollDegrees, part.thrustLimitPercent,
                        part.fuelFillPercent, part.separationDelayTicks)).toList();
        return dev.tigykalash.createorbital.vehicle.VehicleBlueprintStageAnalyzer.analyze(
                placements, dev.tigykalash.createorbital.vehicle.VehiclePartCatalog.definitions());
    }

    private String stageSummaryLabel(int stageIndex, long parts, long engines, long separators,
            dev.tigykalash.createorbital.vehicle.VehicleBlueprintStageAnalyzer.StageSummary summary) {
        if (summary == null || parts == 0) return "S" + stageIndex + " —";
        final String thrust = summary.profiledEngineCount() == 0
                ? (summary.enginesWithoutProfileCount() > 0 ? "?" : "0")
                : formatStageValue(summary.configuredThrustUnits())
                        + (summary.enginesWithoutProfileCount() > 0 ? "+?" : "");
        final String fuel = summary.plannedFuelUnits() == 0 && summary.dynamicTankCount() > 0
                ? "?"
                : Long.toString(summary.plannedFuelUnits())
                        + (summary.dynamicTankCount() > 0 ? "+?" : "");
        return "S" + stageIndex + " " + parts + "д " + engines + "дв "
                + thrust + "T " + fuel + "F"
                + (separators > 0 ? " " + separators + "р" : "");
    }

    private void updateViewportBounds() {
        if (cleanView) {
            viewLeft = 8;
            viewTop = 26;
            viewRight = Math.max(viewLeft + 1, width - 8);
            viewBottom = Math.max(viewTop + 1, height - 8);
            return;
        }
        final int left = Math.max(8, (width - 860) / 2);
        final int top = Math.max(8, (height - 500) / 2);
        viewLeft = left + 190;
        viewTop = top + 58;
        viewRight = left + 650;
        viewBottom = top + 430;
    }

    private static String formatStageValue(double value) {
        if (!Double.isFinite(value) || value < 0.0d) return "?";
        return Long.toString(Math.round(value));
    }

    /**
     * The VAB draws an opaque background itself. The default Screen background
     * applies a blur pass; calling the superclass render after drawing the VAB
     * used to blur all custom labels and the 3D viewport before widgets appeared.
     */
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Intentionally empty. render() owns the complete VAB background.
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick) {
        if (cleanView) {
            g.fill(0, 0, width, height, BG);
            g.fill(viewLeft, viewTop, viewRight, viewBottom, 0xFF101820);
            drawGrid(g);
            drawRocket(g);
            drawMoveGizmo(g);
            if (marqueeDragging) drawSelectionMarquee(g);
            g.drawString(font, "TAB — вернуть интерфейс · F10 — закрыть", 10, 10,
                    0xFFEAF4FA, true);
            return;
        }
        g.fill(0, 0, width, height, BG);
        int left = Math.max(8, (width - 860) / 2), top = Math.max(8, (height - 500) / 2);
        g.fill(left, top, left + 860, top + 500, PANEL);
        g.fill(left, top, left + 860, top + 38, 0xFF101820);
        g.fill(left, top + 38, left + 860, top + 40, ACCENT);
        g.drawString(font, "CREATE: ORBITAL  //  VEHICLE ASSEMBLY BUILDING", left + 14, top + 14, 0xFFEAF4FA, false);

        g.fill(left + 8, top + 46, left + 180, top + 496, PANEL_2);
        g.drawString(font, "ЧЕРТЁЖ", left + 14, top + 48, ACCENT, false);
        g.drawString(font, "Создать или выбрать", left + 14, top + 82, MUTED, false);
        g.drawString(font, "3D СБОРКА", left + 200, top + 46, ACCENT, false);
        g.fill(viewLeft, viewTop, viewRight, viewBottom, 0xFF101820);
        drawGrid(g);
        drawRocket(g);
        drawMoveGizmo(g);
        if (marqueeDragging) drawSelectionMarquee(g);
        if (componentListOpen) drawComponentListOverlay(g, mx, my);
        if (catalogOpen) drawCatalogOverlay(g, mx, my);
        if (settingsOpen) drawComponentSettingsOverlay(g);
        if (listOpen) drawBlueprintListOverlay(g, mx, my);
        if (!componentListOpen && !catalogOpen && !listOpen) {
            g.drawString(font, fitOverlayText("ЛКМ выбрать · Ctrl+ЛКМ: группа · Shift+рамка · в режиме перемещения тащи группу",
                    viewRight - viewLeft - 16), viewLeft + 8, viewBottom - 30, MUTED, false);
            g.drawString(font, fitOverlayText("←→ X · ↑↓ Z · PgUp/PgDn Y · D копия · Del удалить · Z/X поворот · Отразить X/Z",
                    viewRight - viewLeft - 16), viewLeft + 8, viewBottom - 16, MUTED, false);
        }

        g.fill(left + 658, top + 46, left + 852, top + 474, PANEL_2);
        g.drawString(font, "ДЕТАЛИ / СВОЙСТВА", left + 666, top + 50, ACCENT, false);
        g.drawString(font, "Компонент", left + 666, top + 68, MUTED, false);
        g.drawString(font, "Координаты", left + 666, top + 112, MUTED, false);
        g.drawString(font, "Ориентация / ступень", left + 666, top + 168, MUTED, false);
        g.drawString(font, "Параметры выбранной детали", left + 666, top + 274, MUTED, false);
        g.drawString(font, "Группа: " + multiSelection.size() + " деталей", left + 666, top + 286, ACCENT, false);
        if (selected >= 0 && selected < preview.size()) {
            PreviewPart part = preview.get(selected);
            Bounds size = boundsFor(part);
            g.drawString(font, "Габарит: " + formatExtent(size.maxX() - size.minX()) + " × "
                    + formatExtent(size.maxY() - size.minY()) + " × "
                    + formatExtent(size.maxZ() - size.minZ()), left + 666, top + 292, MUTED, false);
            g.drawString(font, "Направление: " + part.facing.toUpperCase(java.util.Locale.ROOT),
                    left + 666, top + 308, MUTED, false);
            g.drawString(font, "Ступень: S" + part.stage + " · крен: " + part.rollDegrees + "°",
                    left + 666, top + 324, MUTED, false);
            g.drawString(font, "Геометрия: " + (BlockbenchPreviewLibrary.modelFor(part.name).isEmpty()
                    ? "схематичная" : "Blockbench"), left + 666, top + 340, MUTED, false);
        }
        int visibleCount = visibleStage < 0 ? preview.size() : (int) preview.stream().filter(p -> p.stage == visibleStage).count();
        g.drawString(font, "В предпросмотре: " + preview.size() + " деталей", left + 666, top + 354, MUTED, false);
        g.drawString(font, "Видимых: " + visibleCount + " · ступень: " + (visibleStage < 0 ? "все" : visibleStage), left + 666, top + 370, MUTED, false);
        g.drawString(font, "ОБМЕН ЧЕРТЕЖАМИ", left + 14, top + 202, ACCENT, false);
        g.drawString(font, "Экспорт копирует JSON в буфер,", left + 14, top + 264, MUTED, false);
        g.drawString(font, "импорт создаёт новый чертёж.", left + 14, top + 280, MUTED, false);
        g.drawString(font, "Геометрия: модели Blockbench из файлов,", left + 14, top + 298, MUTED, false);
        g.drawString(font, "если для компонента есть модель.", left + 14, top + 314, MUTED, false);
        g.drawString(font, "Красный контур = геометрия пересекается.", left + 14, top + 330, MUTED, false);
        if (showValidation) {
            g.drawString(font, "РЕЗУЛЬТАТ ПРОВЕРКИ", left + 14, top + 340, ACCENT, false);
            for (int i = 0; i < Math.min(6, validationMessages.size()); i++) {
                String message = validationMessages.get(i);
                int color = message.startsWith("ОШИБКА") ? 0xFFFF7777
                        : message.startsWith("ВНИМАНИЕ") ? 0xFFFFD36A : 0xFF8FD6A0;
                g.drawString(font, fitLeftPanelText(message), left + 14, top + 358 + i * 14, color, false);
            }
            if (validationMessages.size() > 6) {
                g.drawString(font, "И ещё " + (validationMessages.size() - 6) + " замеч.",
                        left + 14, top + 444, MUTED, false);
            }
        } else {
            g.drawString(font, "СТУПЕНИ · детали / двигатели / тяга / топливо", left + 14, top + 340, ACCENT, false);
            final List<dev.tigykalash.createorbital.vehicle.VehicleBlueprintStageAnalyzer.StageSummary>
                    stageSummaries = analyzePreviewStages();
            for (int st = 0; st < 8; st++) {
                final int stageIndex = st;
                long parts = preview.stream().filter(p -> p.stage == stageIndex).count();
                long engines = preview.stream().filter(p -> p.stage == stageIndex && isEngine(p.name)).count();
                long separators = preview.stream().filter(p -> p.stage == stageIndex && isSeparator(p.name)).count();
                int rowY = top + 358 + st * 13;
                boolean hasSelectedPart = multiSelection.stream()
                        .anyMatch(index -> index >= 0 && index < preview.size() && preview.get(index).stage == stageIndex);
                if (visibleStage == st || hasSelectedPart) {
                    g.fill(left + 10, rowY - 2, left + 174, rowY + 11, 0xFF304A59);
                }
                int rowColor = parts == 0 ? MUTED : stageColor(st);
                final var summary = stageSummaries.stream()
                        .filter(value -> value.stageIndex() == stageIndex)
                        .findFirst().orElse(null);
                g.drawString(font, fitLeftPanelText(stageSummaryLabel(st, parts, engines, separators, summary)),
                        left + 14, rowY, rowColor, false);
            }
        }
        g.drawString(font, syncMessage, left + 14, top + 474, MUTED, false);
        g.drawString(font, "Dev 37 · group stage assignment", left + 14, top + 490, MUTED, false);
        super.render(g, mx, my, partialTick);
    }

    private void drawGrid(GuiGraphics g) {
        int cx = (viewLeft + viewRight) / 2, cy = (viewTop + viewBottom) / 2 + 55;
        for (int i = -8; i <= 8; i++) {
            line(g, cx - 170 + i * 20, cy + 100, cx + i * 20, cy - 100, GRID);
            line(g, cx - 170 + i * 20, cy + 100, cx + 170 + i * 20, cy + 100, GRID);
        }
        g.drawString(font, "X", viewRight - 18, cy + 86, 0xFFE3A65A, false);
        g.drawString(font, "Y", cx + 8, viewTop + 10, 0xFF7CCB8B, false);
        g.drawString(font, "Z", viewLeft + 12, cy - 8, 0xFF6FAFE8, false);
    }

    private void drawRocket(GuiGraphics g) {
        for (int i = 0; i < preview.size(); i++) {
            PreviewPart part = preview.get(i);
            if (visibleStage >= 0 && part.stage != visibleStage) continue;
            int color = collides(part, i) ? 0xFFFF5B62
                    : multiSelection.contains(i) ? 0xFF75D8FF
                    : i == selected ? 0xFFFFD36A : stageColor(part.stage);
            List<BlockbenchPreviewLibrary.Cuboid> mesh = BlockbenchPreviewLibrary.modelFor(part.name);
            if (mesh.isEmpty()) {
                double[] center = project(part.x, part.y, part.z);
                int half = part.name.contains("tank") ? 10 : part.name.contains("thruster") ? 8 : 9;
                int height = part.name.contains("command") ? 17 : part.name.contains("fairing") ? 15 : 12;
                drawBox(g, (int) center[0], (int) center[1], half, height, color);
            } else {
                for (BlockbenchPreviewLibrary.Cuboid cuboid : mesh) {
                    drawModelCuboid(g, part, cuboid, color);
                }
            }
            double[] label = project(part.x, part.y + 1.2, part.z);
            if (i == selected) {
                g.drawString(font, part.name, (int) label[0] + 10, (int) label[1], 0xFFFFFFFF, false);
            }
        }
    }

    /**
     * Draws a screen-space 3D translation gizmo for the selected part.
     * Each handle follows the same camera projection as the rocket preview.
     */
    private void drawMoveGizmo(GuiGraphics g) {
        if (!moveMode || selected < 0 || selected >= preview.size() || catalogOpen || listOpen) return;
        PreviewPart part = preview.get(selected);
        double[] origin = project(part.x, part.y, part.z);
        int[] colors = {0xFFFFA45B, 0xFF7ED28D, 0xFF72B9F4};
        String[] labels = {"X", "Y", "Z"};
        for (int axis = 0; axis < 3; axis++) {
            double[] vector = projectedAxisVector(part, axis);
            double endX = origin[0] + vector[0] * 2.4;
            double endY = origin[1] + vector[1] * 2.4;
            int color = colors[axis];
            line(g, (int) origin[0], (int) origin[1], (int) endX, (int) endY, color);
            g.fill((int) endX - 3, (int) endY - 3, (int) endX + 4, (int) endY + 4, color);
            g.drawString(font, labels[axis], (int) endX + 5, (int) endY - 4, color, true);
        }
        g.fill((int) origin[0] - 3, (int) origin[1] - 3,
                (int) origin[0] + 4, (int) origin[1] + 4, 0xFFFFFFFF);
    }

    private double[] projectedAxisVector(PreviewPart part, int axis) {
        double[] origin = project(part.x, part.y, part.z);
        double x = part.x + (axis == 0 ? 1 : 0);
        double y = part.y + (axis == 1 ? 1 : 0);
        double z = part.z + (axis == 2 ? 1 : 0);
        double[] end = project(x, y, z);
        return new double[]{end[0] - origin[0], end[1] - origin[1]};
    }

    private void beginMarquee(double mouseX, double mouseY) {
        marqueeDragging = true;
        marqueeAdditive = hasControlDown();
        marqueeStartX = clampToViewportX(mouseX);
        marqueeStartY = clampToViewportY(mouseY);
        marqueeCurrentX = marqueeStartX;
        marqueeCurrentY = marqueeStartY;
        dragging = false;
        draggingPart = false;
        showValidation = false;
        syncMessage = marqueeAdditive
                ? "Рамочное выделение: новые детали добавятся к текущей группе."
                : "Рамочное выделение деталей…";
    }

    private double clampToViewportX(double x) {
        return Math.max(viewLeft, Math.min(viewRight, x));
    }

    private double clampToViewportY(double y) {
        return Math.max(viewTop, Math.min(viewBottom, y));
    }

    private void finishMarqueeSelection() {
        double left = Math.min(marqueeStartX, marqueeCurrentX);
        double right = Math.max(marqueeStartX, marqueeCurrentX);
        double top = Math.min(marqueeStartY, marqueeCurrentY);
        double bottom = Math.max(marqueeStartY, marqueeCurrentY);
        marqueeDragging = false;

        if (right - left < 3.0 || bottom - top < 3.0) {
            syncMessage = "Рамочное выделение отменено: слишком маленькая область.";
            return;
        }

        if (!marqueeAdditive) {
            multiSelection.clear();
            selected = -1;
        }
        int added = 0;
        for (int i = 0; i < preview.size(); i++) {
            PreviewPart part = preview.get(i);
            if (visibleStage >= 0 && part.stage != visibleStage) continue;
            if (intersectsProjectedPartBounds(part, left, top, right, bottom)) {
                if (multiSelection.add(i)) added++;
                selected = i;
            }
        }
        if (selected >= 0 && selected < preview.size()) {
            refreshSelectedFields();
        }
        syncMessage = "Рамкой выделено деталей: " + multiSelection.size()
                + " · добавлено: " + added + (marqueeAdditive ? " · режим добавления" : "");
    }

    private boolean intersectsProjectedPartBounds(PreviewPart part,
                                                    double left, double top,
                                                    double right, double bottom) {
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        List<BlockbenchPreviewLibrary.Cuboid> mesh = BlockbenchPreviewLibrary.modelFor(part.name);
        if (mesh.isEmpty()) {
            double[] anchor = project(part.x, part.y, part.z);
            minX = anchor[0] - 22.0;
            maxX = anchor[0] + 22.0;
            minY = anchor[1] - 22.0;
            maxY = anchor[1] + 22.0;
        } else {
            for (BlockbenchPreviewLibrary.Cuboid cuboid : mesh) {
                for (double[] corner : projectedCuboidCorners(part, cuboid)) {
                    minX = Math.min(minX, corner[0]);
                    minY = Math.min(minY, corner[1]);
                    maxX = Math.max(maxX, corner[0]);
                    maxY = Math.max(maxY, corner[1]);
                }
            }
        }
        return maxX >= left && minX <= right && maxY >= top && minY <= bottom;
    }

    private void drawSelectionMarquee(GuiGraphics g) {
        int left = (int) Math.floor(Math.min(marqueeStartX, marqueeCurrentX));
        int right = (int) Math.ceil(Math.max(marqueeStartX, marqueeCurrentX));
        int top = (int) Math.floor(Math.min(marqueeStartY, marqueeCurrentY));
        int bottom = (int) Math.ceil(Math.max(marqueeStartY, marqueeCurrentY));
        g.fill(left, top, right, bottom, 0x3858C6E5);
        int border = 0xFF58C6E5;
        line(g, left, top, right, top, border);
        line(g, right, top, right, bottom, border);
        line(g, right, bottom, left, bottom, border);
        line(g, left, bottom, left, top, border);
    }

    private int hitTestMoveGizmo(double mouseX, double mouseY) {
        if (!moveMode || selected < 0 || selected >= preview.size()) return -1;
        PreviewPart part = preview.get(selected);
        double[] origin = project(part.x, part.y, part.z);
        int bestAxis = -1;
        double bestDistanceSquared = 11.0 * 11.0;
        for (int axis = 0; axis < 3; axis++) {
            double[] vector = projectedAxisVector(part, axis);
            double lengthSquared = vector[0] * vector[0] + vector[1] * vector[1];
            if (lengthSquared < 4.0) continue;
            double along = ((mouseX - origin[0]) * vector[0]
                    + (mouseY - origin[1]) * vector[1]) / lengthSquared;
            if (along < 0.35 || along > 2.55) continue;
            double closestX = origin[0] + vector[0] * along;
            double closestY = origin[1] + vector[1] * along;
            double dx = mouseX - closestX;
            double dy = mouseY - closestY;
            double distanceSquared = dx * dx + dy * dy;
            if (distanceSquared < bestDistanceSquared) {
                bestDistanceSquared = distanceSquared;
                bestAxis = axis;
            }
        }
        return bestAxis;
    }

    private void beginGizmoDrag(int axis, double mouseX, double mouseY) {
        if (selected < 0 || selected >= preview.size()) return;
        PreviewPart part = preview.get(selected);
        double[] vector = projectedAxisVector(part, axis);
        double lengthSquared = vector[0] * vector[0] + vector[1] * vector[1];
        if (lengthSquared < 4.0) return;
        pushUndo();
        draggingGizmo = true;
        dragging = false;
        draggingPart = false;
        gizmoAxis = axis;
        gizmoPointerStartX = mouseX;
        gizmoPointerStartY = mouseY;
        gizmoAxisScreenX = vector[0];
        gizmoAxisScreenY = vector[1];
        gizmoGroupIndices.clear();
        gizmoGroupStartPositions.clear();
        List<Integer> indices = multiSelection.size() > 1 && multiSelection.contains(selected)
                ? multiSelection.stream().filter(i -> i >= 0 && i < preview.size()).sorted().toList()
                : List.of(selected);
        for (int index : indices) {
            PreviewPart member = preview.get(index);
            gizmoGroupIndices.add(index);
            gizmoGroupStartPositions.add(new GridPosition(member.x, member.y, member.z));
        }
        gizmoGroupCurrentOffset = 0;
        syncMessage = gizmoGroupIndices.size() > 1
                ? "Перемещение группы из " + gizmoGroupIndices.size() + " деталей по оси " + "XYZ".charAt(axis) + "…"
                : "Перемещение по оси " + "XYZ".charAt(axis) + "…";
    }

    private void updateGizmoDrag(double mouseX, double mouseY) {
        if (!draggingGizmo || gizmoAxis < 0 || gizmoGroupIndices.isEmpty()) return;
        double lengthSquared = gizmoAxisScreenX * gizmoAxisScreenX
                + gizmoAxisScreenY * gizmoAxisScreenY;
        if (lengthSquared < 4.0) return;
        double delta = ((mouseX - gizmoPointerStartX) * gizmoAxisScreenX
                + (mouseY - gizmoPointerStartY) * gizmoAxisScreenY) / lengthSquared;
        int rawOffset = (int) Math.round(delta);
        int step = GRID_STEPS[gridStepIndex];
        int offset = (int) Math.round((double) rawOffset / step) * step;

        int minOffset = Integer.MIN_VALUE;
        int maxOffset = Integer.MAX_VALUE;
        for (GridPosition start : gizmoGroupStartPositions) {
            int base = gizmoAxis == 0 ? start.x() : gizmoAxis == 1 ? start.y() : start.z();
            minOffset = Math.max(minOffset, -64 - base);
            maxOffset = Math.min(maxOffset, 64 - base);
        }
        int minGridOffset = (int) Math.ceil(minOffset / (double) step) * step;
        int maxGridOffset = (int) Math.floor(maxOffset / (double) step) * step;
        if (minGridOffset > maxGridOffset) {
            syncMessage = "Группа не помещается в границы чертежа по этой оси.";
            return;
        }
        offset = Math.max(minGridOffset, Math.min(maxGridOffset, offset));

        final Set<Integer> selectedIndices = new HashSet<>(gizmoGroupIndices);
        for (GridPosition start : gizmoGroupStartPositions) {
            int x = start.x() + (gizmoAxis == 0 ? offset : 0);
            int y = start.y() + (gizmoAxis == 1 ? offset : 0);
            int z = start.z() + (gizmoAxis == 2 ? offset : 0);
            for (int otherIndex = 0; otherIndex < preview.size(); otherIndex++) {
                if (selectedIndices.contains(otherIndex)) continue;
                PreviewPart other = preview.get(otherIndex);
                if (other.x == x && other.y == y && other.z == z) {
                    syncMessage = "Перемещение остановлено: целевая клетка занята невыбранной деталью.";
                    return;
                }
            }
        }

        for (int i = 0; i < gizmoGroupIndices.size(); i++) {
            PreviewPart member = preview.get(gizmoGroupIndices.get(i));
            GridPosition start = gizmoGroupStartPositions.get(i);
            member.x = start.x() + (gizmoAxis == 0 ? offset : 0);
            member.y = start.y() + (gizmoAxis == 1 ? offset : 0);
            member.z = start.z() + (gizmoAxis == 2 ? offset : 0);
        }
        gizmoGroupCurrentOffset = offset;
        refreshSelectedFields();
        showValidation = false;
        syncMessage = "Ось " + "XYZ".charAt(gizmoAxis) + ": группа " + gizmoGroupIndices.size()
                + " · смещение " + (offset > 0 ? "+" : "") + offset;
    }

    private void drawModelCuboid(GuiGraphics g, PreviewPart part,
                                 BlockbenchPreviewLibrary.Cuboid cuboid, int color) {
        double[][] worldCorners = new double[8][3];
        double[][] screenCorners = new double[8][2];
        double[][] local = {
                {cuboid.minX(), cuboid.minY(), cuboid.minZ()},
                {cuboid.maxX(), cuboid.minY(), cuboid.minZ()},
                {cuboid.maxX(), cuboid.maxY(), cuboid.minZ()},
                {cuboid.minX(), cuboid.maxY(), cuboid.minZ()},
                {cuboid.minX(), cuboid.minY(), cuboid.maxZ()},
                {cuboid.maxX(), cuboid.minY(), cuboid.maxZ()},
                {cuboid.maxX(), cuboid.maxY(), cuboid.maxZ()},
                {cuboid.minX(), cuboid.maxY(), cuboid.maxZ()}
        };
        int[][] edges = {{0,1},{1,2},{2,3},{3,0},{4,5},{5,6},{6,7},{7,4},{0,4},{1,5},{2,6},{3,7}};
        double[] faceBrightness = {0.62, 0.80, 0.52, 1.00, 0.68, 0.86};

        for (int i = 0; i < local.length; i++) {
            double lx = (local[i][0] - 8.0) / 16.0;
            double ly = local[i][1] / 16.0;
            double lz = (local[i][2] - 8.0) / 16.0;
            worldCorners[i] = transformLocal(part, lx, ly, lz);
            screenCorners[i] = project(worldCorners[i][0], worldCorners[i][1], worldCorners[i][2]);
        }

        List<ProjectedFace> faces = new ArrayList<>();
        for (int faceIndex = 0; faceIndex < CUBOID_FACES.length; faceIndex++) {
            int[] indices = CUBOID_FACES[faceIndex];
            double[][] polygon = new double[indices.length][2];
            double depth = 0.0;
            for (int vertex = 0; vertex < indices.length; vertex++) {
                int index = indices[vertex];
                polygon[vertex] = screenCorners[index];
                depth += worldCorners[index][0] * Math.sin(cameraYaw)
                        + worldCorners[index][2] * Math.cos(cameraYaw);
            }
            depth /= indices.length;
            faces.add(new ProjectedFace(depth, polygon, shadeColor(color, faceBrightness[faceIndex])));
        }
        // Painter's order: farther faces first, nearer faces over them.
        faces.sort((first, second) -> Double.compare(first.depth(), second.depth()));
        for (ProjectedFace face : faces) {
            fillPolygon(g, face.vertices(), face.color());
        }
        // Keep a crisp silhouette and readable component edges over the shaded faces.
        for (int[] edge : edges) {
            line(g, (int) screenCorners[edge[0]][0], (int) screenCorners[edge[0]][1],
                    (int) screenCorners[edge[1]][0], (int) screenCorners[edge[1]][1], color);
        }
    }

    /**
     * Applies the six supported component orientations to normalized Blockbench
     * coordinates. Local +Y is the component's default forward axis.
     */
    private double[] transformLocal(PreviewPart part, double lx, double ly, double lz) {
        double rolledX = lx, rolledZ = lz;
        switch (part.rollDegrees) {
            case 90 -> { rolledX = lz; rolledZ = -lx; }
            case 180 -> { rolledX = -lx; rolledZ = -lz; }
            case 270 -> { rolledX = -lz; rolledZ = lx; }
            default -> { }
        }
        lx = rolledX;
        lz = rolledZ;
        double rx, ry, rz;
        switch (part.facing) {
            case "down" -> { rx = lx; ry = -ly; rz = -lz; }
            case "north" -> { rx = lx; ry = -lz; rz = ly; }
            case "south" -> { rx = lx; ry = lz; rz = -ly; }
            case "east" -> { rx = ly; ry = -lx; rz = lz; }
            case "west" -> { rx = -ly; ry = lx; rz = lz; }
            default -> { rx = lx; ry = ly; rz = lz; }
        }
        return new double[]{part.x + rx, part.y + ry, part.z + rz};
    }

    private String formatExtent(double extent) {
        return String.format(java.util.Locale.ROOT, "%.1f", extent);
    }

    /**
     * Selects the topmost part whose projected mesh contains the mouse point.
     * Components using schematic fallback geometry retain an anchor hit radius.
     */
    private int hitTestPart(double mouseX, double mouseY) {
        for (int i = preview.size() - 1; i >= 0; i--) {
            PreviewPart part = preview.get(i);
            if (visibleStage >= 0 && part.stage != visibleStage) continue;
            if (containsProjectedGeometry(part, mouseX, mouseY)) return i;
        }
        return -1;
    }

    private boolean containsProjectedGeometry(PreviewPart part, double mouseX, double mouseY) {
        List<BlockbenchPreviewLibrary.Cuboid> mesh = BlockbenchPreviewLibrary.modelFor(part.name);
        if (mesh.isEmpty()) {
            double[] anchor = project(part.x, part.y, part.z);
            double dx = anchor[0] - mouseX;
            double dy = anchor[1] - mouseY;
            return dx * dx + dy * dy <= 22.0 * 22.0;
        }
        for (BlockbenchPreviewLibrary.Cuboid cuboid : mesh) {
            double[][] corners = projectedCuboidCorners(part, cuboid);
            for (int[] face : CUBOID_FACES) {
                double[][] polygon = new double[face.length][2];
                for (int vertex = 0; vertex < face.length; vertex++) {
                    polygon[vertex] = corners[face[vertex]];
                }
                if (pointInPolygon(mouseX, mouseY, polygon)) return true;
            }
        }
        return false;
    }

    private double[][] projectedCuboidCorners(PreviewPart part,
                                               BlockbenchPreviewLibrary.Cuboid cuboid) {
        double[][] local = {
                {cuboid.minX(), cuboid.minY(), cuboid.minZ()},
                {cuboid.maxX(), cuboid.minY(), cuboid.minZ()},
                {cuboid.maxX(), cuboid.maxY(), cuboid.minZ()},
                {cuboid.minX(), cuboid.maxY(), cuboid.minZ()},
                {cuboid.minX(), cuboid.minY(), cuboid.maxZ()},
                {cuboid.maxX(), cuboid.minY(), cuboid.maxZ()},
                {cuboid.maxX(), cuboid.maxY(), cuboid.maxZ()},
                {cuboid.minX(), cuboid.maxY(), cuboid.maxZ()}
        };
        double[][] screenCorners = new double[8][2];
        for (int i = 0; i < local.length; i++) {
            double lx = (local[i][0] - 8.0) / 16.0;
            double ly = local[i][1] / 16.0;
            double lz = (local[i][2] - 8.0) / 16.0;
            double[] world = transformLocal(part, lx, ly, lz);
            screenCorners[i] = project(world[0], world[1], world[2]);
        }
        return screenCorners;
    }

    private boolean pointInPolygon(double x, double y, double[][] polygon) {
        boolean inside = false;
        for (int i = 0, j = polygon.length - 1; i < polygon.length; j = i++) {
            double xi = polygon[i][0], yi = polygon[i][1];
            double xj = polygon[j][0], yj = polygon[j][1];
            boolean crosses = (yi > y) != (yj > y);
            if (crosses) {
                double intersectionX = (xj - xi) * (y - yi) / (yj - yi) + xi;
                if (x < intersectionX) inside = !inside;
            }
        }
        return inside;
    }

    private int shadeColor(int color, double brightness) {
        int alpha = (color >>> 24) & 0xFF;
        int red = (int) Math.round(((color >>> 16) & 0xFF) * brightness);
        int green = (int) Math.round(((color >>> 8) & 0xFF) * brightness);
        int blue = (int) Math.round((color & 0xFF) * brightness);
        return (alpha << 24) | (Math.min(255, red) << 16)
                | (Math.min(255, green) << 8) | Math.min(255, blue);
    }

    /**
     * Scan-converts a convex projected face into horizontal GUI spans.
     * This keeps the preview independent of a separate 3D renderer while
     * displaying filled, shaded Blockbench geometry.
     */
    private void fillPolygon(GuiGraphics g, double[][] vertices, int color) {
        double minY = Double.POSITIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        for (double[] vertex : vertices) {
            minY = Math.min(minY, vertex[1]);
            maxY = Math.max(maxY, vertex[1]);
        }
        int firstY = (int) Math.floor(minY);
        int lastY = (int) Math.ceil(maxY);
        double[] intersections = new double[vertices.length];
        for (int y = firstY; y < lastY; y++) {
            double scanY = y + 0.5;
            int count = 0;
            for (int i = 0; i < vertices.length; i++) {
                double[] a = vertices[i];
                double[] b = vertices[(i + 1) % vertices.length];
                if ((a[1] <= scanY && b[1] > scanY) || (b[1] <= scanY && a[1] > scanY)) {
                    double t = (scanY - a[1]) / (b[1] - a[1]);
                    intersections[count++] = a[0] + (b[0] - a[0]) * t;
                }
            }
            if (count < 2) continue;
            java.util.Arrays.sort(intersections, 0, count);
            for (int pair = 0; pair + 1 < count; pair += 2) {
                int left = (int) Math.floor(intersections[pair]);
                int right = (int) Math.ceil(intersections[pair + 1]);
                if (right > left) g.fill(left, y, right, y + 1, color);
            }
        }
    }

    /**
     * Preview-only 3D intersection hint. Bounds are derived from the actual
     * Blockbench cuboids when available, transformed by the part's horizontal
     * facing. Components without a model use a one-block fallback footprint.
     */
    private boolean collides(PreviewPart part, int ownIndex) {
        Bounds bounds = boundsFor(part);
        for (int i = 0; i < preview.size(); i++) {
            if (i == ownIndex) continue;
            if (bounds.intersects(boundsFor(preview.get(i)))) return true;
        }
        return false;
    }

    private Bounds boundsFor(PreviewPart part) {
        List<BlockbenchPreviewLibrary.Cuboid> mesh = BlockbenchPreviewLibrary.modelFor(part.name);
        if (mesh.isEmpty()) {
            return new Bounds(part.x - 0.5, part.y, part.z - 0.5,
                    part.x + 0.5, part.y + 1.0, part.z + 0.5);
        }
        double minX = Double.POSITIVE_INFINITY, minY = Double.POSITIVE_INFINITY, minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY, maxZ = Double.NEGATIVE_INFINITY;
        for (BlockbenchPreviewLibrary.Cuboid cuboid : mesh) {
            for (int mask = 0; mask < 8; mask++) {
                double lx = (((mask & 1) == 0 ? cuboid.minX() : cuboid.maxX()) - 8.0) / 16.0;
                double ly = ((mask & 2) == 0 ? cuboid.minY() : cuboid.maxY()) / 16.0;
                double lz = (((mask & 4) == 0 ? cuboid.minZ() : cuboid.maxZ()) - 8.0) / 16.0;
                double[] world = transformLocal(part, lx, ly, lz);
                double wx = world[0], wy = world[1], wz = world[2];
                minX = Math.min(minX, wx); minY = Math.min(minY, wy); minZ = Math.min(minZ, wz);
                maxX = Math.max(maxX, wx); maxY = Math.max(maxY, wy); maxZ = Math.max(maxZ, wz);
            }
        }
        if (!Double.isFinite(minX)) {
            return new Bounds(part.x - 0.5, part.y, part.z - 0.5,
                    part.x + 0.5, part.y + 1.0, part.z + 0.5);
        }
        return new Bounds(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private record ProjectedFace(double depth, double[][] vertices, int color) {
    }

    private record Bounds(double minX, double minY, double minZ,
                          double maxX, double maxY, double maxZ) {
        private boolean intersects(Bounds other) {
            // Touching faces are valid; only positive-volume intersections warn.
            return minX < other.maxX - 1.0e-4 && maxX > other.minX + 1.0e-4
                    && minY < other.maxY - 1.0e-4 && maxY > other.minY + 1.0e-4
                    && minZ < other.maxZ - 1.0e-4 && maxZ > other.minZ + 1.0e-4;
        }
    }

    private double[] project(double x, double y, double z) {
        double cy = Math.cos(cameraYaw), sy = Math.sin(cameraYaw);
        double cp = Math.cos(cameraPitch), sp = Math.sin(cameraPitch);
        double rx = x * cy - z * sy, rz = x * sy + z * cy;
        double ry = y * cp - rz * sp;
        double sx = (viewLeft + viewRight) / 2.0 + rx * zoom * 1.55;
        double sy2 = (viewTop + viewBottom) / 2.0 + 55 - ry * zoom * 1.55;
        return new double[]{sx, sy2};
    }

    private void drawBox(GuiGraphics g, int x, int y, int w, int h, int color) {
        int dx = Math.max(3, w / 2), dy = Math.max(2, w / 3);
        int[][] p = {{x-w,y},{x-w+dx,y-dy},{x+dx,y-dy},{x+w,y},
                {x+w,y+h},{x+dx,y+h+dy},{x-w+dx,y+h+dy},{x-w,y+h}};
        int[][] edges = {{0,1},{1,2},{2,3},{3,0},{0,7},{1,6},{2,5},{3,4},{4,5},{5,6},{6,7},{7,4}};
        for (int[] e : edges) line(g,p[e[0]][0],p[e[0]][1],p[e[1]][0],p[e[1]][1],color);
    }

    private static void line(GuiGraphics g, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1-x0), sx = x0<x1?1:-1, dy = -Math.abs(y1-y0), sy = y0<y1?1:-1, err = dx+dy;
        while (true) {
            g.fill(x0, y0, x0+1, y0+1, color);
            if (x0==x1 && y0==y1) break;
            int e2=2*err;
            if (e2>=dy) { err+=dy; x0+=sx; }
            if (e2<=dx) { err+=dx; y0+=sy; }
        }
    }

    private static boolean isEngine(String name) {
        String id = name.toLowerCase(java.util.Locale.ROOT);
        return (id.contains("thruster") && !id.contains("rcs"))
                || id.contains("engine") || id.contains("motor");
    }

    private static boolean isSeparator(String name) {
        String id = name.toLowerCase(java.util.Locale.ROOT);
        return id.contains("separator") || id.contains("decoupler");
    }

    private static int stageColor(int stage) {
        int[] colors = {0xFF7FC5D9,0xFF91B7E8,0xFF9EC98C,0xFFE3B46B,
                0xFFCA9BDA,0xFFD58C8C,0xFFB0B7C1,0xFFDBD5B4};
        return colors[Math.max(0, Math.min(colors.length - 1, stage))];
    }

    private int settingsPanelX() {
        return viewLeft + (viewRight - viewLeft - 260) / 2;
    }

    private int settingsPanelY() {
        return viewTop + 76;
    }

    private static boolean supportsThrustLimit(String name) {
        String id = name.toLowerCase(java.util.Locale.ROOT);
        return id.contains("engine") || id.contains("thruster") || id.contains("motor");
    }

    private static boolean supportsFuelFill(String name) {
        String id = name.toLowerCase(java.util.Locale.ROOT);
        return id.contains("tank") || id.contains("vessel");
    }

    private static boolean supportsSeparationDelay(String name) {
        return name.toLowerCase(java.util.Locale.ROOT).contains("decoupler");
    }

    private void drawComponentSettingsOverlay(GuiGraphics g) {
        final int x = settingsPanelX();
        final int y = settingsPanelY();
        g.fill(x, y, x + 260, y + 188, 0xF0202D3A);
        g.fill(x, y, x + 260, y + 26, 0xFF101820);
        g.drawString(font, "НАСТРОЙКИ КОМПОНЕНТА", x + 10, y + 9, ACCENT, false);
        if (selected < 0 || selected >= preview.size()) {
            g.drawString(font, "Нет выбранной детали.", x + 12, y + 48, 0xFFEAF4FA, false);
        } else {
            PreviewPart part = preview.get(selected);
            drawSettingRow(g, x, y + 38, "Предел тяги",
                    supportsThrustLimit(part.name) ? part.thrustLimitPercent + "%" : "—",
                    supportsThrustLimit(part.name));
            drawSettingRow(g, x, y + 78, "Заполнение бака",
                    supportsFuelFill(part.name) ? part.fuelFillPercent + "%" : "—",
                    supportsFuelFill(part.name));
            drawSettingRow(g, x, y + 118, "Задержка отделения",
                    supportsSeparationDelay(part.name) ? part.separationDelayTicks + " т." : "—",
                    supportsSeparationDelay(part.name));
        }
        g.fill(x + 82, y + 158, x + 178, y + 180, 0xFF304A59);
        g.drawString(font, "Закрыть", x + 111, y + 165, 0xFFEAF4FA, false);
        g.drawString(font, "Изменения входят в чертёж и историю отмены.",
                x + 9, y + 184, MUTED, false);
    }

    private void drawSettingRow(GuiGraphics g, int x, int y, String label,
            String value, boolean enabled) {
        g.drawString(font, label, x + 10, y + 8, enabled ? 0xFFEAF4FA : MUTED, false);
        if (!enabled) {
            g.drawString(font, value, x + 208, y + 8, MUTED, false);
            return;
        }
        g.fill(x + 151, y + 1, x + 180, y + 22, 0xFF263B49);
        g.fill(x + 204, y + 1, x + 233, y + 22, 0xFF263B49);
        g.drawString(font, "-", x + 162, y + 7, 0xFFFFFFFF, false);
        g.drawString(font, "+", x + 214, y + 7, 0xFFFFFFFF, false);
        g.drawString(font, value, x + 182, y + 8, ACCENT, false);
    }

    private void adjustSelectedSetting(int row, int direction) {
        if (selected < 0 || selected >= preview.size() || direction == 0) return;
        final PreviewPart part = preview.get(selected);
        final String position = part.x + " " + part.y + " " + part.z;
        if (row == 0 && supportsThrustLimit(part.name)) {
            int next = Math.max(0, Math.min(100, part.thrustLimitPercent + direction * 5));
            if (next == part.thrustLimitPercent) return;
            pushUndo();
            part.thrustLimitPercent = next;
            send("orbital blueprint thrust-limit " + id() + " " + position + " " + next);
            syncMessage = "Предел тяги выбранного двигателя: " + next + "%.";
        } else if (row == 1 && supportsFuelFill(part.name)) {
            int next = Math.max(0, Math.min(100, part.fuelFillPercent + direction * 5));
            if (next == part.fuelFillPercent) return;
            pushUndo();
            part.fuelFillPercent = next;
            send("orbital blueprint fuel-fill " + id() + " " + position + " " + next);
            syncMessage = "Начальное заполнение бака: " + next + "%.";
        } else if (row == 2 && supportsSeparationDelay(part.name)) {
            int next = Math.max(0, Math.min(200, part.separationDelayTicks + direction * 5));
            if (next == part.separationDelayTicks) return;
            pushUndo();
            part.separationDelayTicks = next;
            send("orbital blueprint separation-delay " + id() + " " + position + " " + next);
            syncMessage = "Задержка отделения: " + next + " тиков.";
        }
        showValidation = false;
    }

    private void drawCatalogOverlay(GuiGraphics g, int mouseX, int mouseY) {
        int x = viewLeft + 12;
        int y = viewTop + 12;
        int width = viewRight - viewLeft - 24;
        int rowHeight = 20;
        int columnWidth = (width - 16) / 2;
        g.fill(x, y, x + width, y + 226, 0xF0202D3A);
        g.fill(x, y, x + width, y + 24, 0xFF101820);
        g.drawString(font, "КАТАЛОГ КОМПОНЕНТОВ", x + 8, y + 8, ACCENT, false);
        g.drawString(font, "Нажми на деталь, чтобы выбрать её", x + 8, y + 29, MUTED, false);
        int listTop = y + 48;
        for (int i = 0; i < COMPONENT_CATALOG.length; i++) {
            int column = i / 9;
            int row = i % 9;
            int itemX = x + 8 + column * columnWidth;
            int itemY = listTop + row * rowHeight;
            boolean hovered = mouseX >= itemX && mouseX < itemX + columnWidth - 4
                    && mouseY >= itemY - 2 && mouseY < itemY + rowHeight - 2;
            if (hovered) g.fill(itemX - 3, itemY - 3, itemX + columnWidth - 6, itemY + rowHeight - 3, 0xFF304A59);
            g.drawString(font, (i + 1) + ". " + COMPONENT_CATALOG[i].label(),
                    itemX, itemY + 2, hovered ? 0xFFFFFFFF : 0xFFEAF4FA, false);
        }
    }

    private void selectCatalogEntry(double mouseX, double mouseY) {
        int x = viewLeft + 12;
        int y = viewTop + 12;
        int width = viewRight - viewLeft - 24;
        int columnWidth = (width - 16) / 2;
        int listTop = y + 48;
        int rowHeight = 20;
        int column = mouseX < x + 8 + columnWidth ? 0 : 1;
        int row = (int) ((mouseY - listTop) / rowHeight);
        int index = column * 9 + row;
        if (mouseX >= x + 8 && mouseX < x + width - 8 && row >= 0 && row < 9
                && index >= 0 && index < COMPONENT_CATALOG.length) {
            component.setValue(COMPONENT_CATALOG[index].alias());
            syncMessage = "Выбрано: " + COMPONENT_CATALOG[index].label();
        } else {
            syncMessage = "Каталог закрыт.";
        }
        catalogOpen = false;
    }

    private List<Integer> componentIndicesForStage(int stageIndex) {
        List<Integer> indices = new ArrayList<>();
        String query = componentSearchQuery.trim().toLowerCase(java.util.Locale.ROOT);
        for (int i = 0; i < preview.size(); i++) {
            PreviewPart part = preview.get(i);
            if (part.stage != stageIndex || (visibleStage >= 0 && part.stage != visibleStage)) continue;
            if (!query.isEmpty()) {
                String searchable = (i + 1) + " " + part.name + " " + part.x + " " + part.y + " " + part.z
                        + " " + part.stage + " s" + part.stage + " " + part.facing;
                if (!searchable.toLowerCase(java.util.Locale.ROOT).contains(query)) continue;
            }
            indices.add(i);
        }
        return indices;
    }

    /**
     * Builds a stable stage/component tree for the overlay. Searching temporarily
     * expands matching stages so a collapsed group never hides a search result.
     */
    private List<ComponentListRow> componentListRows() {
        List<ComponentListRow> rows = new ArrayList<>();
        String query = componentSearchQuery.trim();
        for (int stageIndex = 0; stageIndex <= 7; stageIndex++) {
            if (visibleStage >= 0 && stageIndex != visibleStage) continue;
            List<Integer> stageParts = componentIndicesForStage(stageIndex);
            if (stageParts.isEmpty()) continue;
            rows.add(new ComponentListRow(stageIndex, -1, stageParts.size()));
            boolean collapsed = query.isEmpty() && collapsedComponentStages.contains(stageIndex);
            if (!collapsed) {
                for (int partIndex : stageParts) {
                    rows.add(new ComponentListRow(stageIndex, partIndex, 0));
                }
            }
        }
        return rows;
    }

    private int componentListPageCount() {
        return Math.max(1, (componentListRows().size() + COMPONENT_LIST_PAGE_SIZE - 1)
                / COMPONENT_LIST_PAGE_SIZE);
    }

    private void openComponentList() {
        componentListOpen = true;
        catalogOpen = false;
        listOpen = false;
        componentListPage = 0;
        componentSearchQuery = "";
        if (!requireBlueprint()) {
            componentListOpen = false;
            return;
        }
        syncMessage = "Дерево компонентов: ступени можно сворачивать, Ctrl+клик выделяет ступень целиком.";
    }

    private void drawComponentListOverlay(GuiGraphics g, int mouseX, int mouseY) {
        int x = viewLeft + 12;
        int y = viewTop + 12;
        int panelWidth = viewRight - viewLeft - 24;
        int panelHeight = 342;
        int rowHeight = 18;
        List<ComponentListRow> rows = componentListRows();
        int pages = Math.max(1, (rows.size() + COMPONENT_LIST_PAGE_SIZE - 1) / COMPONENT_LIST_PAGE_SIZE);
        int matchingParts = (int) rows.stream().filter(row -> !row.isStageHeader()).count();
        int stageGroups = (int) rows.stream().filter(ComponentListRow::isStageHeader).count();
        componentListPage = Math.max(0, Math.min(componentListPage, pages - 1));
        g.fill(x, y, x + panelWidth, y + panelHeight, 0xF0202D3A);
        g.fill(x, y, x + panelWidth, y + 24, 0xFF101820);
        g.drawString(font, "ДЕРЕВО КОМПОНЕНТОВ", x + 8, y + 8, ACCENT, false);
        String filter = visibleStage < 0 ? "все ступени" : "ступень " + visibleStage;
        g.drawString(font, "Деталей: " + matchingParts + " · ступеней: " + stageGroups
                        + " · выбрано: " + multiSelection.size() + " · " + filter,
                x + 8, y + 30, MUTED, false);
        g.fill(x + 8, y + 48, x + panelWidth - 8, y + 68, 0xFF101820);
        g.drawString(font, componentSearchQuery.isBlank()
                ? "Поиск: название, координаты или S0–S7"
                : "Поиск: " + componentSearchQuery,
                x + 14, y + 54, componentSearchQuery.isBlank() ? MUTED : 0xFFEAF4FA, false);
        if (rows.isEmpty()) {
            g.drawString(font, componentSearchQuery.isBlank()
                    ? "В этом чертеже пока нет компонентов."
                    : "По запросу ничего не найдено. Backspace — исправить.",
                    x + 8, y + 112, 0xFFEAF4FA, false);
        } else {
            int listTop = y + 74;
            int start = componentListPage * COMPONENT_LIST_PAGE_SIZE;
            int end = Math.min(rows.size(), start + COMPONENT_LIST_PAGE_SIZE);
            for (int row = 0; row < end - start; row++) {
                ComponentListRow entry = rows.get(start + row);
                int itemY = listTop + row * rowHeight;
                boolean hovered = mouseX >= x + 6 && mouseX <= x + panelWidth - 6
                        && mouseY >= itemY - 2 && mouseY < itemY + rowHeight - 2;
                if (entry.isStageHeader()) {
                    boolean collapsed = componentSearchQuery.isBlank()
                            && collapsedComponentStages.contains(entry.stageIndex());
                    if (hovered) {
                        g.fill(x + 4, itemY - 2, x + panelWidth - 4, itemY + rowHeight - 2, 0xFF304A59);
                    } else {
                        g.fill(x + 4, itemY - 2, x + panelWidth - 4, itemY + rowHeight - 2, 0xFF263B49);
                    }
                    String marker = collapsed ? "▶" : "▼";
                    String label = marker + "  СТУПЕНЬ S" + entry.stageIndex()
                            + "  ·  " + entry.partCount() + " деталей";
                    g.drawString(font, fitOverlayText(label, panelWidth - 18),
                            x + 8, itemY + 2, ACCENT, false);
                } else {
                    int index = entry.partIndex();
                    PreviewPart part = preview.get(index);
                    boolean inGroup = multiSelection.contains(index);
                    if (index == selected) {
                        g.fill(x + 4, itemY - 2, x + panelWidth - 4, itemY + rowHeight - 2, 0xFF285063);
                    } else if (inGroup) {
                        g.fill(x + 4, itemY - 2, x + panelWidth - 4, itemY + rowHeight - 2, 0xFF243F50);
                    } else if (hovered) {
                        g.fill(x + 4, itemY - 2, x + panelWidth - 4, itemY + rowHeight - 2, 0xFF304A59);
                    }
                    String label = String.format(java.util.Locale.ROOT,
                            "    %s #%03d  %s   [%d, %d, %d]   %s",
                            inGroup ? "✓" : " ", index + 1, part.name, part.x, part.y, part.z,
                            part.facing.toUpperCase(java.util.Locale.ROOT));
                    g.drawString(font, fitOverlayText(label, panelWidth - 18),
                            x + 8, itemY + 2, index == selected ? ACCENT : inGroup ? 0xFF8DDCFF : 0xFFEAF4FA, false);
                }
            }
        }
        int navY = y + 306;
        g.fill(x + 8, navY, x + 112, navY + 20, 0xFF263B49);
        g.fill(x + panelWidth - 112, navY, x + panelWidth - 8, navY + 20, 0xFF263B49);
        g.drawString(font, "‹ Назад", x + 32, navY + 6, 0xFFEAF4FA, false);
        g.drawString(font, "Вперёд ›", x + panelWidth - 84, navY + 6, 0xFFEAF4FA, false);
        g.drawString(font, "Страница " + (componentListPage + 1) + "/" + pages + " · колесо листает",
                x + 122, navY + 6, MUTED, false);
        g.drawString(font, fitOverlayText("Клик по ступени: свернуть/раскрыть · Ctrl+клик: выделить ступень целиком",
                panelWidth - 16), x + 8, y + 329, MUTED, false);
    }

    private void selectComponentListEntry(double mouseX, double mouseY) {
        int x = viewLeft + 12;
        int y = viewTop + 12;
        int panelWidth = viewRight - viewLeft - 24;
        if (mouseX < x || mouseX > x + panelWidth || mouseY < y || mouseY > y + 342) {
            componentListOpen = false;
            return;
        }
        int navY = y + 306;
        if (mouseY >= navY && mouseY <= navY + 20) {
            int pages = componentListPageCount();
            if (mouseX >= x + 8 && mouseX <= x + 112) {
                componentListPage = Math.max(0, componentListPage - 1);
                return;
            }
            if (mouseX >= x + panelWidth - 112 && mouseX <= x + panelWidth - 8) {
                componentListPage = Math.min(pages - 1, componentListPage + 1);
                return;
            }
        }
        List<ComponentListRow> rows = componentListRows();
        int listTop = y + 74;
        int rowHeight = 18;
        boolean insideRowArea = mouseX >= x + 6 && mouseX <= x + panelWidth - 6
                && mouseY >= listTop && mouseY < listTop + COMPONENT_LIST_PAGE_SIZE * rowHeight;
        int row = insideRowArea ? (int) ((mouseY - listTop) / rowHeight) : -1;
        int indexInList = componentListPage * COMPONENT_LIST_PAGE_SIZE + row;
        if (insideRowArea && indexInList >= 0 && indexInList < rows.size()) {
            ComponentListRow entry = rows.get(indexInList);
            if (entry.isStageHeader()) {
                int stageIndex = entry.stageIndex();
                if (hasControlDown()) {
                    List<Integer> stageParts = componentIndicesForStage(stageIndex);
                    if (!stageParts.isEmpty()) {
                        multiSelection.clear();
                        multiSelection.addAll(stageParts);
                        selected = stageParts.get(0);
                        refreshSelectedFields();
                        syncMessage = "Выделена целиком ступень S" + stageIndex
                                + ": " + stageParts.size() + " деталей.";
                    }
                } else if (!collapsedComponentStages.add(stageIndex)) {
                    collapsedComponentStages.remove(stageIndex);
                    syncMessage = "Ступень S" + stageIndex + " раскрыта.";
                } else {
                    syncMessage = "Ступень S" + stageIndex + " свёрнута.";
                }
                componentListPage = Math.min(componentListPage, componentListPageCount() - 1);
                return;
            }

            int clickedIndex = entry.partIndex();
            if (hasControlDown()) {
                if (multiSelection.add(clickedIndex)) {
                    selected = clickedIndex;
                } else {
                    multiSelection.remove(clickedIndex);
                    if (selected == clickedIndex) {
                        selected = multiSelection.stream().mapToInt(Integer::intValue).min().orElse(-1);
                    }
                }
                if (selected >= 0 && selected < preview.size()) refreshSelectedFields();
                syncMessage = "Группа в дереве компонентов: " + multiSelection.size()
                        + " деталей. Ctrl+ЛКМ добавляет или снимает выделение.";
            } else {
                selected = clickedIndex;
                multiSelection.clear();
                multiSelection.add(selected);
                refreshSelectedFields();
                componentListOpen = false;
                syncMessage = "Выбрана деталь #" + (selected + 1) + ": " + preview.get(selected).name + ".";
            }
        }
    }

    private List<BlueprintSyncPayload.BlueprintEntry> filteredSavedBlueprints() {
        String query = savedBlueprintSearchQuery.trim().toLowerCase(java.util.Locale.ROOT);
        if (query.isEmpty()) return savedBlueprints;
        return savedBlueprints.stream().filter(entry -> {
            String searchable = entry.name() + " " + entry.id() + " " + entry.partCount();
            return searchable.toLowerCase(java.util.Locale.ROOT).contains(query);
        }).toList();
    }

    private int savedBlueprintPageCount() {
        int count = filteredSavedBlueprints().size();
        return Math.max(1, (count + SAVED_BLUEPRINT_PAGE_SIZE - 1) / SAVED_BLUEPRINT_PAGE_SIZE);
    }

    private void drawBlueprintListOverlay(GuiGraphics g, int mouseX, int mouseY) {
        int x = viewLeft + 12;
        int y = viewTop + 12;
        int panelWidth = viewRight - viewLeft - 24;
        int panelHeight = 250;
        int rowHeight = 27;
        int columnWidth = (panelWidth - 20) / 2;
        List<BlueprintSyncPayload.BlueprintEntry> entries = filteredSavedBlueprints();
        int pages = Math.max(1, (entries.size() + SAVED_BLUEPRINT_PAGE_SIZE - 1)
                / SAVED_BLUEPRINT_PAGE_SIZE);
        savedBlueprintPage = Math.max(0, Math.min(savedBlueprintPage, pages - 1));
        g.fill(x, y, x + panelWidth, y + panelHeight, 0xF0202D3A);
        g.fill(x, y, x + panelWidth, y + 24, 0xFF101820);
        g.drawString(font, "СОХРАНЁННЫЕ ЧЕРТЕЖИ", x + 8, y + 8, ACCENT, false);
        g.drawString(font, "Найдено: " + entries.size() + " / " + savedBlueprints.size()
                + " · ЛКМ загрузить · ПКМ копия", x + 8, y + 29, MUTED, false);
        g.fill(x + 8, y + 45, x + panelWidth - 8, y + 63, 0xFF101820);
        g.drawString(font, savedBlueprintSearchQuery.isBlank()
                ? "Поиск по имени, UUID или количеству деталей"
                : "Поиск: " + savedBlueprintSearchQuery,
                x + 14, y + 50, savedBlueprintSearchQuery.isBlank() ? MUTED : 0xFFEAF4FA, false);

        if (entries.isEmpty()) {
            g.drawString(font, savedBlueprints.isEmpty()
                    ? "Создай шаблон или пустой чертёж слева."
                    : "Нет чертежей по запросу. Backspace — исправить.",
                    x + 8, y + 112, 0xFFEAF4FA, false);
        } else {
            int listTop = y + 68;
            int start = savedBlueprintPage * SAVED_BLUEPRINT_PAGE_SIZE;
            int end = Math.min(entries.size(), start + SAVED_BLUEPRINT_PAGE_SIZE);
            for (int localIndex = 0; localIndex < end - start; localIndex++) {
                BlueprintSyncPayload.BlueprintEntry entry = entries.get(start + localIndex);
                int column = localIndex / 5;
                int row = localIndex % 5;
                int itemX = x + 8 + column * columnWidth;
                int itemY = listTop + row * rowHeight;
                boolean hovered = mouseX >= itemX && mouseX < itemX + columnWidth - 8
                        && mouseY >= itemY - 3 && mouseY < itemY + rowHeight - 3;
                if (hovered) g.fill(itemX - 3, itemY - 3,
                        itemX + columnWidth - 8, itemY + rowHeight - 3, 0xFF304A59);
                String label = entry.name() + " · " + entry.partCount() + " дет.";
                g.drawString(font, fitOverlayText(label, columnWidth - 18),
                        itemX, itemY + 2, hovered ? 0xFFFFFFFF : 0xFFEAF4FA, false);
            }
        }
        int navY = y + 216;
        g.fill(x + 8, navY, x + 112, navY + 20, 0xFF263B49);
        g.fill(x + panelWidth - 112, navY, x + panelWidth - 8, navY + 20, 0xFF263B49);
        g.drawString(font, "‹ Назад", x + 32, navY + 6, 0xFFEAF4FA, false);
        g.drawString(font, "Вперёд ›", x + panelWidth - 84, navY + 6, 0xFFEAF4FA, false);
        g.drawString(font, "Страница " + (savedBlueprintPage + 1) + "/" + pages + " · колесо листает",
                x + 122, navY + 6, MUTED, false);
        g.drawString(font, fitOverlayText("Всего: " + savedBlueprints.size()
                + " · Печатай для поиска · Backspace удалить · Ctrl+A очистить · Esc закрыть",
                panelWidth - 16), x + 8, y + 239, MUTED, false);
    }

    private String fitOverlayText(String text, int maxWidth) {
        String fitted = text;
        while (fitted.length() > 1 && font.width(fitted) > maxWidth) {
            fitted = fitted.substring(0, fitted.length() - 1);
        }
        return fitted.equals(text) ? fitted : fitted + "…";
    }

    private void requestBlueprintList() {
        listOpen = true;
        catalogOpen = false;
        savedBlueprintPage = 0;
        savedBlueprintSearchQuery = "";
        syncMessage = "Запрашиваю сохранённые чертежи…";
        PacketDistributor.sendToServer(new BlueprintSyncPayload.ListRequest());
    }

    private void selectSavedBlueprint(double mouseX, double mouseY, boolean duplicate) {
        int x = viewLeft + 12;
        int y = viewTop + 12;
        int panelWidth = viewRight - viewLeft - 24;
        if (mouseX < x || mouseX > x + panelWidth || mouseY < y || mouseY > y + 250) {
            listOpen = false;
            return;
        }
        int navY = y + 216;
        if (!duplicate && mouseY >= navY && mouseY <= navY + 20) {
            int pages = savedBlueprintPageCount();
            if (mouseX >= x + 8 && mouseX <= x + 112) {
                savedBlueprintPage = Math.max(0, savedBlueprintPage - 1);
                return;
            }
            if (mouseX >= x + panelWidth - 112 && mouseX <= x + panelWidth - 8) {
                savedBlueprintPage = Math.min(pages - 1, savedBlueprintPage + 1);
                return;
            }
        }
        List<BlueprintSyncPayload.BlueprintEntry> entries = filteredSavedBlueprints();
        int columnWidth = (panelWidth - 20) / 2;
        int listTop = y + 68;
        int rowHeight = 27;
        boolean inGrid = mouseY >= listTop - 3 && mouseY < listTop + 5 * rowHeight - 3;
        int column = mouseX < x + 8 + columnWidth ? 0 : 1;
        int row = inGrid ? (int) ((mouseY - listTop) / rowHeight) : -1;
        int localIndex = column * 5 + row;
        int index = savedBlueprintPage * SAVED_BLUEPRINT_PAGE_SIZE + localIndex;
        int itemX = x + 8 + column * columnWidth;
        int itemY = listTop + Math.max(0, row) * rowHeight;
        boolean insideEntry = inGrid && row >= 0 && row < 5
                && mouseX >= itemX && mouseX < itemX + columnWidth - 8
                && mouseY >= itemY - 3 && mouseY < itemY + rowHeight - 3;
        if (insideEntry && index >= 0 && index < entries.size()) {
            BlueprintSyncPayload.BlueprintEntry entry = entries.get(index);
            if (duplicate) {
                String copyName = (entry.name() + " копия").trim();
                if (copyName.length() > 64) copyName = copyName.substring(0, 64).trim();
                send("orbital blueprint copy " + entry.id() + " " + copyName);
                savedBlueprintPage = 0;
                PacketDistributor.sendToServer(new BlueprintSyncPayload.ListRequest());
                syncMessage = "Создаю копию «" + entry.name() + "»…";
            } else {
                blueprintId.setValue(entry.id());
                listOpen = false;
                requestBlueprint();
            }
        } else if (entries.isEmpty() && savedBlueprints.isEmpty()) {
            listOpen = false;
        }
    }

    public static void acceptListSnapshot(BlueprintSyncPayload.ListSnapshot snapshot) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof VehicleAssemblyScreen screen)) return;
        screen.savedBlueprints = snapshot.entries();
        int pages = screen.savedBlueprintPageCount();
        screen.savedBlueprintPage = Math.max(0, Math.min(screen.savedBlueprintPage, pages - 1));
        screen.listOpen = true;
        screen.catalogOpen = false;
        screen.syncMessage = snapshot.message();
    }

    private void runPreviewValidation() {
        validationMessages.clear();
        validationHasErrors = false;
        showValidation = true;

        if (preview.isEmpty()) {
            addValidationError("Чертёж пустой");
        }

        long commandCount = preview.stream()
                .filter(part -> part.name.toLowerCase(java.util.Locale.ROOT).contains("command_module"))
                .count();
        if (commandCount == 0) addValidationError("Нет командного модуля");
        if (commandCount > 1) addValidationError("Командных модулей больше одного");
        if (commandCount == 1 && preview.stream().filter(
                part -> part.name.toLowerCase(java.util.Locale.ROOT).contains("command_module"))
                .anyMatch(part -> part.stage != 0)) {
            addValidationError("Командный модуль не в S0");
        }

        if (preview.stream().noneMatch(part -> isEngine(part.name))) {
            addValidationError("Нет основного двигателя");
        }

        Set<Integer> stages = new TreeSet<>();
        Set<GridPosition> positions = new HashSet<>();
        boolean duplicatePosition = false;
        for (PreviewPart part : preview) {
            stages.add(part.stage);
            if (!positions.add(new GridPosition(part.x, part.y, part.z))) duplicatePosition = true;
        }
        int expected = 0;
        for (int stageIndex : stages) {
            if (stageIndex != expected++) {
                addValidationError("В нумерации ступеней есть пропуск");
                break;
            }
        }
        if (duplicatePosition) addValidationError("Две детали стоят в одной точке");

        if (preview.stream().noneMatch(part -> isTank(part.name))) {
            addValidationWarning("Не найден топливный бак");
        }
        long separatorCount = preview.stream().filter(part -> isSeparator(part.name)).count();
        if (stages.size() > 1 && separatorCount == 0) {
            addValidationWarning("Нет разделителя ступеней");
        }
        final VehicleBlueprintConnectionAnalyzer.Report connectionReport =
                VehicleBlueprintConnectionAnalyzer.analyze(preview.stream()
                        .map(part -> new dev.tigykalash.createorbital.vehicle.VehicleBlueprint.PartPlacement(
                                dev.tigykalash.createorbital.vehicle.ComponentId.parse(componentIdFor(part.name)),
                                new dev.tigykalash.createorbital.vehicle.BlueprintPosition(part.x, part.y, part.z),
                                dev.tigykalash.createorbital.vehicle.VehicleFacing.valueOf(
                                        part.facing.toUpperCase(java.util.Locale.ROOT)),
                                part.stage,
                                part.rollDegrees))
                        .toList());
        if (connectionReport.duplicatePositionCount() > 0) {
            addValidationError("Повторяющиеся координаты: " + connectionReport.duplicatePositionCount());
        }
        if (!connectionReport.unmatchedContacts().isEmpty()) {
            addValidationWarning("Соседние детали без общего стыка: "
                    + connectionReport.unmatchedContacts().size());
        }
        if (connectionReport.connectedGroupCount() > 1) {
            addValidationWarning("Нет единой конструкции: групп "
                    + connectionReport.connectedGroupCount());
        }
        validationMessages.add("Стыки: " + connectionReport.structuralConnectionCount()
                + " структурных · " + connectionReport.propellantConnectionCount() + " топливных");
        if (preview.stream().anyMatch(part -> isTank(part.name))
                && preview.stream().anyMatch(part -> isEngine(part.name))
                && connectionReport.propellantConnectionCount() == 0) {
            addValidationWarning("Нет совместимого топливного интерфейса бак↔двигатель");
        }
        if (validationMessages.isEmpty()) {
            validationMessages.add("Проверка не нашла проблем");
        }
        syncMessage = validationHasErrors
                ? "Предварительная проверка: найдены ошибки."
                : "Предварительная проверка завершена.";
    }

    private void addValidationError(String message) {
        validationHasErrors = true;
        validationMessages.add("ОШИБКА · " + message);
    }

    private void addValidationWarning(String message) {
        validationMessages.add("ВНИМАНИЕ · " + message);
    }

    private String fitLeftPanelText(String text) {
        String fitted = text;
        while (fitted.length() > 1 && font.width(fitted) > 158) {
            fitted = fitted.substring(0, fitted.length() - 1);
        }
        return fitted.equals(text) ? fitted : fitted + "…";
    }

    private boolean isTank(String name) {
        String id = name.toLowerCase(java.util.Locale.ROOT);
        return id.contains("tank") || id.contains("vessel");
    }

    private int countConnectedGroups() {
        Set<GridPosition> remaining = new HashSet<>();
        for (PreviewPart part : preview) remaining.add(new GridPosition(part.x, part.y, part.z));
        int groups = 0;
        while (!remaining.isEmpty()) {
            GridPosition first = remaining.iterator().next();
            remaining.remove(first);
            ArrayDeque<GridPosition> queue = new ArrayDeque<>();
            queue.add(first);
            groups++;
            while (!queue.isEmpty()) {
                GridPosition current = queue.removeFirst();
                GridPosition[] neighbours = {
                        new GridPosition(current.x() + 1, current.y(), current.z()),
                        new GridPosition(current.x() - 1, current.y(), current.z()),
                        new GridPosition(current.x(), current.y() + 1, current.z()),
                        new GridPosition(current.x(), current.y() - 1, current.z()),
                        new GridPosition(current.x(), current.y(), current.z() + 1),
                        new GridPosition(current.x(), current.y(), current.z() - 1)
                };
                for (GridPosition neighbour : neighbours) {
                    if (remaining.remove(neighbour)) queue.addLast(neighbour);
                }
            }
        }
        return groups;
    }

    private String componentAlias(String value) {
        String cleaned = value.trim().replaceAll("[^a-zA-Z0-9:_-]", "");
        for (CatalogEntry entry : COMPONENT_CATALOG) {
            if (entry.alias().equals(cleaned)) return cleaned;
            String id = switch (entry.alias()) {
                case "command_module" -> "create_orbital:command_module";
                case "structural_fuselage" -> "create_orbital:structural_fuselage";
                case "fuel_tank" -> "create_orbital:fuel_tank";
                case "engine" -> "create_orbital:engine";
                case "decoupler" -> "create_orbital:decoupler";
                case "payload_bay" -> "create_orbital:payload_bay";
                case "landing_gear" -> "create_orbital:landing_gear";
                case "create_fluid_tank" -> "create:fluid_tank";
                case "propulsion_fluid_tank" -> "createpropulsion:platinum_fluid_tank";
                case "propulsion_fluid_vessel" -> "createpropulsion:platinum_fluid_vessel";
                case "propulsion_thruster" -> "createpropulsion:thruster";
                case "propulsion_vector_thruster" -> "createpropulsion:vector_thruster";
                case "propulsion_liquid_vector_thruster" -> "createpropulsion:liquid_vector_thruster";
                case "propulsion_ion_thruster" -> "createpropulsion:ion_thruster";
                case "propulsion_solid_fuel_thruster" -> "createpropulsion:solid_fuel_thruster";
                case "propulsion_rcs_thruster" -> "createpropulsion:rcs_thruster";
                case "propulsion_single_rcs_thruster" -> "createpropulsion:single_rcs_thruster";
                default -> "";
            };
            if (id.equals(cleaned)) return entry.alias();
        }
        return cleaned;
    }

    private record GridPosition(int x, int y, int z) {
    }

    private record CatalogEntry(String alias, String label) {
    }

    private void requestBlueprint() {
        String requestedId = blueprintId.getValue().trim();
        PacketDistributor.sendToServer(new BlueprintSyncPayload.Request(requestedId, "", ""));
        syncMessage = requestedId.isBlank()
                ? "Запрашиваю последний сохранённый чертёж…"
                : "Запрашиваю чертёж по UUID…";
    }

    public static void acceptSnapshot(BlueprintSyncPayload.Snapshot snapshot) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof VehicleAssemblyScreen screen)) return;
        if (snapshot.blueprintName().isBlank()) {
            screen.syncMessage = snapshot.message().isBlank()
                    ? "Чертёж не найден или нет доступа."
                    : snapshot.message();
            return;
        }
        final boolean historyRestore = snapshot.message().startsWith("История редактора:")
                || snapshot.message().startsWith("Настройки компонента:");
        screen.preview.clear();
        screen.multiSelection.clear();
        screen.newPartRollDegrees = 0;
        if (!historyRestore) {
            screen.undoHistory.clear();
            screen.redoHistory.clear();
        }
        screen.selected = -1;
        screen.showValidation = false;
        screen.catalogOpen = false;
        screen.listOpen = false;
        screen.settingsOpen = false;
        screen.blueprintId.setValue(snapshot.blueprintId());
        screen.blueprintName.setValue(snapshot.blueprintName());
        for (BlueprintSyncPayload.PartData part : snapshot.parts()) {
            screen.preview.add(new PreviewPart(part.component(), part.x(), part.y(), part.z(),
                    part.stage(), part.facing(), part.rollDegrees(), part.thrustLimitPercent(),
                    part.fuelFillPercent(), part.separationDelayTicks()));
        }
        if (!screen.preview.isEmpty()) {
            screen.selected = 0;
            screen.multiSelection.add(0);
            screen.refreshSelectedFields();
        }
        screen.syncMessage = (snapshot.message().isBlank()
                ? "Загружено с сервера: " + snapshot.blueprintName()
                : snapshot.message()) + " · деталей: " + snapshot.parts().size();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (cleanView && (mouseX < viewLeft || mouseX > viewRight
                || mouseY < viewTop || mouseY > viewBottom)) {
            return true;
        }
        if (settingsOpen) {
            if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) return true;
            int x = settingsPanelX();
            int y = settingsPanelY();
            if (mouseX < x || mouseX > x + 260 || mouseY < y || mouseY > y + 188) {
                settingsOpen = false;
                return true;
            }
            if (mouseY >= y + 158 && mouseY <= y + 180) {
                settingsOpen = false;
                return true;
            }
            int row = mouseY >= y + 39 && mouseY <= y + 61 ? 0
                    : mouseY >= y + 79 && mouseY <= y + 101 ? 1
                    : mouseY >= y + 119 && mouseY <= y + 141 ? 2 : -1;
            if (row >= 0) {
                if (mouseX >= x + 151 && mouseX <= x + 180) adjustSelectedSetting(row, -1);
                else if (mouseX >= x + 204 && mouseX <= x + 233) adjustSelectedSetting(row, 1);
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && !showValidation) {
            int panelLeft = Math.max(8, (width - 860) / 2);
            int panelTop = Math.max(8, (height - 500) / 2);
            int stageListTop = panelTop + 356;
            int stageListBottom = stageListTop + 8 * 13;
            if (mouseX >= panelLeft + 8 && mouseX <= panelLeft + 180
                    && mouseY >= stageListTop && mouseY < stageListBottom) {
                int stageIndex = (int) ((mouseY - stageListTop) / 13);
                selectStageGroup(stageIndex, hasControlDown());
                return true;
            }
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && componentListOpen
                && mouseX >= viewLeft && mouseX <= viewRight
                && mouseY >= viewTop && mouseY <= viewBottom) {
            selectComponentListEntry(mouseX, mouseY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && componentListOpen) {
            componentListOpen = false;
        }
        if ((button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) && listOpen
                && mouseX >= viewLeft && mouseX <= viewRight
                && mouseY >= viewTop && mouseY <= viewBottom) {
            selectSavedBlueprint(mouseX, mouseY, button == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && listOpen) {
            listOpen = false;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && catalogOpen
                && mouseX >= viewLeft && mouseX <= viewRight
                && mouseY >= viewTop && mouseY <= viewBottom) {
            selectCatalogEntry(mouseX, mouseY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && mouseX >= viewLeft && mouseX <= viewRight
                && mouseY >= viewTop && mouseY <= viewBottom
                && moveMode && selected >= 0 && selected < preview.size()) {
            int axis = hitTestMoveGizmo(mouseX, mouseY);
            if (axis >= 0) {
                beginGizmoDrag(axis, mouseX, mouseY);
                return true;
            }
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && mouseX >= viewLeft && mouseX <= viewRight
                && mouseY >= viewTop && mouseY <= viewBottom) {
            int nearest = hitTestPart(mouseX, mouseY);
            if (hasShiftDown() && nearest < 0) {
                beginMarquee(mouseX, mouseY);
                return true;
            }
            final boolean draggingExistingGroup = moveMode && nearest >= 0
                    && multiSelection.size() > 1 && multiSelection.contains(nearest) && !hasControlDown();
            if (nearest >= 0) {
                if (hasControlDown()) {
                    if (multiSelection.add(nearest)) {
                        selected = nearest;
                    } else {
                        multiSelection.remove(nearest);
                        if (selected == nearest) {
                            selected = multiSelection.stream().mapToInt(Integer::intValue).max().orElse(-1);
                        }
                    }
                } else if (draggingExistingGroup) {
                    selected = nearest;
                } else {
                    selected = nearest;
                    multiSelection.clear();
                    multiSelection.add(nearest);
                }
                if (selected >= 0 && selected < preview.size()) refreshSelectedFields();
                syncMessage = "Выделено деталей: " + multiSelection.size() + ". Ctrl+ЛКМ добавляет или снимает выделение.";
            }
            showValidation = false;
            draggingPart = moveMode && nearest >= 0 && !hasControlDown();
            dragging = !draggingPart && !hasControlDown();
            if (draggingPart) {
                showValidation = false;
                pushUndo();
                dragAccumX = 0; dragAccumZ = 0;
                draggingPartGroupIndices.clear();
                draggingPartGroupStartPositions.clear();
                if (multiSelection.size() > 1 && multiSelection.contains(selected)) {
                    draggingPartGroup = true;
                    List<Integer> indices = multiSelection.stream()
                            .filter(index -> index >= 0 && index < preview.size()).sorted().toList();
                    for (int index : indices) {
                        PreviewPart member = preview.get(index);
                        draggingPartGroupIndices.add(index);
                        draggingPartGroupStartPositions.add(new GridPosition(member.x, member.y, member.z));
                    }
                    draggingPartCurrentDx = 0;
                    draggingPartCurrentDz = 0;
                    syncMessage = "Перетаскивание группы из " + draggingPartGroupIndices.size() + " деталей…";
                } else {
                    draggingPartGroup = false;
                    PreviewPart p = preview.get(selected);
                    dragStartX = p.x; dragStartZ = p.z;
                }
            } else {
                draggingPartGroup = false;
            }
            lastMouseX=mouseX;lastMouseY=mouseY;return true;
        }
        return cleanView || super.mouseClicked(mouseX,mouseY,button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && marqueeDragging) {
            finishMarqueeSelection();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingGizmo) {
            draggingGizmo = false;
            boolean changed = gizmoGroupCurrentOffset != 0;
            if (changed && requireBlueprint() && !gizmoGroupStartPositions.isEmpty()) {
                int dx = gizmoAxis == 0 ? gizmoGroupCurrentOffset : 0;
                int dy = gizmoAxis == 1 ? gizmoGroupCurrentOffset : 0;
                int dz = gizmoAxis == 2 ? gizmoGroupCurrentOffset : 0;
                String positions = gizmoGroupStartPositions.stream()
                        .map(start -> start.x() + "," + start.y() + "," + start.z())
                        .collect(java.util.stream.Collectors.joining(";"));
                send("orbital blueprint translate " + id() + " " + dx + " " + dy + " " + dz + " " + positions);
                for (int index : gizmoGroupIndices) preview.get(index).commitDragOrigin();
                syncMessage = "Перемещение " + (gizmoGroupIndices.size() > 1 ? "группы из "
                        + gizmoGroupIndices.size() + " деталей" : "детали")
                        + " по оси " + "XYZ".charAt(gizmoAxis) + " отправлено на сервер.";
            } else if (!changed && !undoHistory.isEmpty()) {
                undoHistory.removeLast();
                syncMessage = "Перемещение отменено: координаты не изменились.";
            }
            gizmoGroupIndices.clear();
            gizmoGroupStartPositions.clear();
            gizmoGroupCurrentOffset = 0;
            gizmoAxis = -1;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = false;
            if (draggingPart && draggingPartGroup) {
                boolean changed = draggingPartCurrentDx != 0 || draggingPartCurrentDz != 0;
                if (changed && requireBlueprint() && !draggingPartGroupStartPositions.isEmpty()) {
                    String positions = draggingPartGroupStartPositions.stream()
                            .map(start -> start.x() + "," + start.y() + "," + start.z())
                            .collect(java.util.stream.Collectors.joining(";"));
                    send("orbital blueprint translate " + id() + " "
                            + draggingPartCurrentDx + " 0 " + draggingPartCurrentDz + " " + positions);
                    for (int index : draggingPartGroupIndices) preview.get(index).commitDragOrigin();
                    syncMessage = "Группа из " + draggingPartGroupIndices.size()
                            + " деталей перемещена перетаскиванием.";
                } else if (!changed && !undoHistory.isEmpty()) {
                    undoHistory.removeLast();
                    syncMessage = "Перемещение группы отменено: координаты не изменились.";
                }
            } else if (draggingPart && selected >= 0 && selected < preview.size()) {
                PreviewPart p = preview.get(selected);
                if (requireBlueprint() && (p.originalX != p.x || p.originalY != p.y || p.originalZ != p.z)) {
                    send("orbital blueprint move " + id() + " " + p.originalX + " " + p.originalY + " " + p.originalZ
                            + " " + p.x + " " + p.y + " " + p.z);
                    p.commitDragOrigin();
                } else if (p.originalX == p.x && p.originalZ == p.z && !undoHistory.isEmpty()) {
                    undoHistory.removeLast();
                }
            }
            draggingPart = false;
            draggingPartGroup = false;
            draggingPartGroupIndices.clear();
            draggingPartGroupStartPositions.clear();
            draggingPartCurrentDx = 0;
            draggingPartCurrentDz = 0;
        }
        return super.mouseReleased(mouseX,mouseY,button);
    }

    @Override
    public boolean mouseDragged(double mouseX,double mouseY,int button,double dragX,double dragY) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && marqueeDragging) {
            marqueeCurrentX = clampToViewportX(mouseX);
            marqueeCurrentY = clampToViewportY(mouseY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingGizmo) {
            updateGizmoDrag(mouseX, mouseY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && draggingPart && selected >= 0 && selected < preview.size()) {
            double scale = Math.max(5.0, zoom * 1.55);
            double a = (mouseX - lastMouseX) / scale;
            double pitchScale = Math.copySign(Math.max(0.25, Math.abs(Math.sin(cameraPitch))), cameraPitch == 0 ? 1 : cameraPitch);
            double b = (mouseY - lastMouseY) / (scale * pitchScale);
            dragAccumX += Math.cos(cameraYaw) * a + Math.sin(cameraYaw) * b;
            dragAccumZ += -Math.sin(cameraYaw) * a + Math.cos(cameraYaw) * b;
            if (draggingPartGroup) {
                updateDirectGroupDrag();
            } else {
                PreviewPart p = preview.get(selected);
                p.x = Math.max(-64, Math.min(64, dragStartX + (int) Math.round(dragAccumX)));
                p.z = Math.max(-64, Math.min(64, dragStartZ + (int) Math.round(dragAccumZ)));
                px.setValue(Integer.toString(p.x)); pz.setValue(Integer.toString(p.z));
            }
            lastMouseX = mouseX; lastMouseY = mouseY;
            return true;
        }
        if(dragging && button==GLFW.GLFW_MOUSE_BUTTON_LEFT){
            cameraYaw+=(float)(mouseX-lastMouseX)*0.012f;
            cameraPitch=Math.max(-1.1f,Math.min(1.1f,cameraPitch+(float)(mouseY-lastMouseY)*0.01f));
            lastMouseX=mouseX;lastMouseY=mouseY;return true;
        }
        return super.mouseDragged(mouseX,mouseY,button,dragX,dragY);
    }

    private void updateDirectGroupDrag() {
        if (draggingPartGroupIndices.isEmpty()) return;
        final int step = GRID_STEPS[gridStepIndex];
        int dx = (int) Math.round(Math.round(dragAccumX) / (double) step) * step;
        int dz = (int) Math.round(Math.round(dragAccumZ) / (double) step) * step;

        int minDx = Integer.MIN_VALUE, maxDx = Integer.MAX_VALUE;
        int minDz = Integer.MIN_VALUE, maxDz = Integer.MAX_VALUE;
        for (GridPosition start : draggingPartGroupStartPositions) {
            minDx = Math.max(minDx, -64 - start.x());
            maxDx = Math.min(maxDx, 64 - start.x());
            minDz = Math.max(minDz, -64 - start.z());
            maxDz = Math.min(maxDz, 64 - start.z());
        }
        int minGridDx = (int) Math.ceil(minDx / (double) step) * step;
        int maxGridDx = (int) Math.floor(maxDx / (double) step) * step;
        int minGridDz = (int) Math.ceil(minDz / (double) step) * step;
        int maxGridDz = (int) Math.floor(maxDz / (double) step) * step;
        if (minGridDx > maxGridDx || minGridDz > maxGridDz) {
            syncMessage = "Группу нельзя переместить в пределах границ чертежа.";
            return;
        }
        dx = Math.max(minGridDx, Math.min(maxGridDx, dx));
        dz = Math.max(minGridDz, Math.min(maxGridDz, dz));

        final Set<Integer> selectedIndices = new HashSet<>(draggingPartGroupIndices);
        for (GridPosition start : draggingPartGroupStartPositions) {
            int x = start.x() + dx;
            int z = start.z() + dz;
            for (int otherIndex = 0; otherIndex < preview.size(); otherIndex++) {
                if (selectedIndices.contains(otherIndex)) continue;
                PreviewPart other = preview.get(otherIndex);
                if (other.x == x && other.y == start.y() && other.z == z) {
                    syncMessage = "Перемещение остановлено: клетка занята невыбранной деталью.";
                    return;
                }
            }
        }

        for (int i = 0; i < draggingPartGroupIndices.size(); i++) {
            PreviewPart member = preview.get(draggingPartGroupIndices.get(i));
            GridPosition start = draggingPartGroupStartPositions.get(i);
            member.x = start.x() + dx;
            member.y = start.y();
            member.z = start.z() + dz;
        }
        draggingPartCurrentDx = dx;
        draggingPartCurrentDz = dz;
        refreshSelectedFields();
        showValidation = false;
        syncMessage = "Перетаскивание группы: " + draggingPartGroupIndices.size()
                + " деталей · смещение " + dx + ", " + dz;
    }

    @Override
    public boolean mouseScrolled(double mouseX,double mouseY,double scrollX,double scrollY) {
        if (componentListOpen && mouseX >= viewLeft && mouseX <= viewRight
                && mouseY >= viewTop && mouseY <= viewBottom && scrollY != 0) {
            int pages = componentListPageCount();
            componentListPage = Math.max(0, Math.min(pages - 1,
                    componentListPage + (scrollY < 0 ? 1 : -1)));
            return true;
        }
        if (listOpen && mouseX >= viewLeft && mouseX <= viewRight
                && mouseY >= viewTop && mouseY <= viewBottom && scrollY != 0) {
            int pages = savedBlueprintPageCount();
            savedBlueprintPage = Math.max(0, Math.min(pages - 1,
                    savedBlueprintPage + (scrollY < 0 ? 1 : -1)));
            return true;
        }
        if(mouseX>=viewLeft && mouseX<=viewRight && mouseY>=viewTop && mouseY<=viewBottom){
            zoom=Math.max(5f,Math.min(30f,zoom+(float)scrollY));return true;
        }
        return super.mouseScrolled(mouseX,mouseY,scrollX,scrollY);
    }

    private void closeVab() {
        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void onClose() {
        closeVab();
    }

    @Override public boolean isPauseScreen(){return false;}

    private record ComponentListRow(int stageIndex, int partIndex, int partCount) {
        private boolean isStageHeader() {
            return partIndex < 0;
        }
    }

    private record PreviewMirror(int index, int x, int z, String facing, int rollDegrees) {
    }

    private record PreviewRotation(int index, int x, int y, int z, String facing, int rollDegrees) {
    }

    private static final class PreviewPart {
        private final String name;
        private int x, y, z;
        private int originalX, originalY, originalZ;
        private int stage;
        private String facing;
        private int rollDegrees;
        private int thrustLimitPercent = 100;
        private int fuelFillPercent = 100;
        private int separationDelayTicks;
        private PreviewPart(String name,int x,int y,int z,int stage,String facing){
            this(name, x, y, z, stage, facing, 0);
        }
        private PreviewPart(String name,int x,int y,int z,int stage,String facing,int rollDegrees){
            this(name, x, y, z, stage, facing, rollDegrees, 100, 100, 0);
        }
        private PreviewPart(String name,int x,int y,int z,int stage,String facing,int rollDegrees,
                int thrustLimitPercent, int fuelFillPercent, int separationDelayTicks){
            this.name=name;this.x=x;this.y=y;this.z=z;
            this.originalX=x;this.originalY=y;this.originalZ=z;
            this.stage=stage;this.facing=facing;
            this.rollDegrees = Math.floorMod(rollDegrees, 360);
            this.thrustLimitPercent = thrustLimitPercent;
            this.fuelFillPercent = fuelFillPercent;
            this.separationDelayTicks = separationDelayTicks;
        }
        private PreviewPart copy() {
            return new PreviewPart(name, x, y, z, stage, facing, rollDegrees,
                    thrustLimitPercent, fuelFillPercent, separationDelayTicks);
        }
        private void commitDragOrigin() {
            originalX=x; originalY=y; originalZ=z;
        }
    }
}
