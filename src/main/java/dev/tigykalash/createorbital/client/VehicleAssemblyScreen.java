package dev.tigykalash.createorbital.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.UUID;

/**
 * Compact VAB control desk. All mutations are sent to the server's existing
 * authoritative blueprint commands; this screen never edits world state locally.
 */
public final class VehicleAssemblyScreen extends Screen {
    private static final int PANEL = 0xE91A2029;
    private static final int PANEL_INNER = 0xFF252F3B;
    private static final int ACCENT = 0xFF55B7D5;
    private static final int MUTED = 0xFF9AA9B8;

    private EditBox blueprintId;
    private EditBox blueprintName;
    private EditBox component;
    private EditBox x;
    private EditBox y;
    private EditBox z;
    private EditBox facing;
    private EditBox stage;

    public VehicleAssemblyScreen() {
        super(Component.literal("Vehicle Assembly Building"));
    }

    @Override
    protected void init() {
        final int left = Math.max(12, (width - 520) / 2);
        final int top = Math.max(12, (height - 330) / 2);
        final int w = Math.min(520, width - 24);

        blueprintName = field(left + 16, top + 62, 220, "Название чертежа");
        blueprintName.setValue("My first rocket");
        blueprintId = field(left + 256, top + 62, 248, "UUID чертежа");

        component = field(left + 16, top + 137, 220, "ID детали / alias");
        component.setValue("command_module");
        x = field(left + 256, top + 137, 72, "X");
        y = field(left + 336, top + 137, 72, "Y");
        z = field(left + 416, top + 137, 88, "Z");
        x.setValue("0"); y.setValue("5"); z.setValue("0");

        facing = field(left + 16, top + 211, 150, "Направление");
        facing.setValue("up");
        stage = field(left + 176, top + 211, 90, "Ступень 0–7");
        stage.setValue("0");

        addRenderableWidget(Button.builder(Component.literal("Стартовый шаблон"), b ->
                send("orbital blueprint template starter " + safeName()))
                .bounds(left + 16, top + 94, 156, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Пустой чертёж"), b ->
                send("orbital blueprint create " + safeName()))
                .bounds(left + 180, top + 94, 124, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Мои чертежи"), b ->
                send("orbital blueprint list"))
                .bounds(left + 312, top + 94, 112, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Каталог деталей"), b ->
                send("orbital parts"))
                .bounds(left + 432, top + 94, 72, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Добавить деталь"), b ->
                send("orbital blueprint add " + id() + " " + value(component) + " "
                        + number(x, "0") + " " + number(y, "0") + " " + number(z, "0") + " "
                        + value(facing) + " " + number(stage, "0")))
                .bounds(left + 16, top + 243, 156, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Показать состав"), b ->
                send("orbital blueprint show " + id()))
                .bounds(left + 180, top + 243, 132, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Проверить"), b ->
                send("orbital blueprint validate " + id()))
                .bounds(left + 320, top + 243, 92, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Сохранить / закрыть"), b -> onClose())
                .bounds(left + 16, top + 280, 156, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Очистить чертёж"), b ->
                send("orbital blueprint clear " + id()))
                .bounds(left + 180, top + 280, 132, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Удалить деталь"), b ->
                send("orbital blueprint remove " + id() + " " + number(x, "0") + " "
                        + number(y, "0") + " " + number(z, "0")))
                .bounds(left + 320, top + 280, 120, 20).build());
    }

    private EditBox field(int x, int y, int width, String hint) {
        EditBox box = new EditBox(font, x, y, width, 20, Component.literal(hint));
        box.setHint(Component.literal(hint));
        addRenderableWidget(box);
        return box;
    }

    private String safeName() {
        String value = blueprintName.getValue().trim().replaceAll("[^a-zA-Z0-9 _-]", "");
        return value.isBlank() ? "Rocket" : value;
    }

    private String id() {
        String raw = blueprintId.getValue().trim();
        try {
            return UUID.fromString(raw).toString();
        } catch (IllegalArgumentException ignored) {
            return "00000000-0000-0000-0000-000000000000";
        }
    }

    private static String value(EditBox box) {
        return box.getValue().trim().replaceAll("[^a-zA-Z0-9:_-]", "");
    }

    private static String number(EditBox box, String fallback) {
        try {
            return Integer.toString(Integer.parseInt(box.getValue().trim()));
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void send(String command) {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.connection.sendCommand(command);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        final int left = Math.max(12, (width - 520) / 2);
        final int top = Math.max(12, (height - 330) / 2);
        graphics.fill(left, top, left + 520, top + 330, PANEL);
        graphics.fill(left + 1, top + 1, left + 519, top + 34, 0xFF111820);
        graphics.fill(left + 12, top + 42, left + 508, top + 120, PANEL_INNER);
        graphics.fill(left + 12, top + 125, left + 508, top + 196, PANEL_INNER);
        graphics.fill(left + 12, top + 200, left + 508, top + 270, PANEL_INNER);
        graphics.fill(left + 12, top + 274, left + 508, top + 316, 0xFF202A34);
        graphics.fill(left + 1, top + 34, left + 519, top + 36, ACCENT);

        graphics.drawString(font, "CREATE: ORBITAL  /  VEHICLE ASSEMBLY BUILDING",
                left + 14, top + 12, 0xFFEAF4FA, false);
        graphics.drawString(font, "DESIGN", left + 16, top + 47, ACCENT, false);
        graphics.drawString(font, "COMPONENT PLACEMENT", left + 16, top + 126, ACCENT, false);
        graphics.drawString(font, "ORIENTATION & STAGING", left + 16, top + 201, ACCENT, false);
        graphics.drawString(font, "SERVER-AUTHORITATIVE BLUEPRINT CONTROLS",
                left + 16, top + 319, MUTED, false);
        graphics.drawString(font, "1) Создай шаблон  2) Скопируй UUID из чата в поле  3) Добавляй детали",
                left + 16, top + 260, MUTED, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
