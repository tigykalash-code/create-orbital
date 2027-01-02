package dev.tigykalash.createorbital.client.screen;

import com.mojang.math.Axis;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.network.CockpitMapPayload;
import dev.tigykalash.createorbital.space.CelestialSystem;
import dev.tigykalash.createorbital.space.CockpitSeatAccess;
import dev.tigykalash.createorbital.space.OrbitalFlightSimulation;
import dev.tigykalash.createorbital.space.OrbitalMechanicsSimulation;
import dev.tigykalash.createorbital.space.OrbitalNavigationSimulation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;
import org.lwjgl.glfw.GLFW;

/** Full-screen KSP-style map and maneuver editor opened with M from the pilot seat. */
public final class CockpitMapScreen extends Screen {
    private AvionicsModuleBlockEntity.SolarMapRenderData data;
    private int refreshTicks;

    public CockpitMapScreen() {
        super(Component.literal("Create: Orbital — Навигационная карта"));
    }

    @Override
    protected void init() {
        int frameLeft = Math.max(18, width / 8);
        int frameRight = width - frameLeft;
        int frameBottom = height - Math.max(18, height / 8);
        int gap = 3;
        int buttonWidth = Math.min(72, Math.max(42, (frameRight - frameLeft - 24 - 6 * gap) / 7));
        int total = 7 * buttonWidth + 6 * gap;
        int left = (width - total) / 2;
        int y = frameBottom - 57;
        addActionButton(left, y, buttonWidth, "Цель −", 0, -1);
        addActionButton(left, y, buttonWidth, "Цель +", 1, 1);
        addActionButton(left, y, buttonWidth, "Масштаб −", 2, -1);
        addActionButton(left, y, buttonWidth, "Масштаб +", 3, 1);
        addActionButton(left, y, buttonWidth, "AN / DN", 4, 1);
        addActionButton(left, y, buttonWidth, "ПРОГ −", 5, -1);
        addActionButton(left, y, buttonWidth, "ПРОГ +", 6, 1);
        addActionButton(left, y, buttonWidth, "НОРМ −", 7, -1);
        addActionButton(left, y, buttonWidth, "НОРМ +", 8, 1);
        addActionButton(left, y, buttonWidth, "РАД −", 9, -1);
        addActionButton(left, y, buttonWidth, "РАД +", 10, 1);
        addActionButton(left, y, buttonWidth, "УЗЕЛ", 11, 1);
        addActionButton(left, y, buttonWidth, "СБРОС", 12, 1);
        refreshData();
    }

    private void addActionButton(int startX, int y, int buttonWidth, String label, int action, int amount) {
        int index = children().size();
        int x = startX + (index % 7) * (buttonWidth + 3);
        int row = index / 7;
        addRenderableWidget(Button.builder(Component.literal(label),
                button -> CockpitMapPayload.sendAction(action, amount))
                .bounds(x, y + row * 22, buttonWidth, 20).build());
    }

    public void refreshData() {
        Player player = minecraft == null ? null : minecraft.player;
        AvionicsModuleBlockEntity computer = CockpitSeatAccess.findComputer(player);
        data = computer == null ? null : computer.getCockpitMapRenderData();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (++refreshTicks >= 5) {
            refreshTicks = 0;
            refreshData();
        }
        int frameLeft = Math.max(18, width / 8);
        int frameTop = Math.max(18, height / 8);
        int frameRight = width - frameLeft;
        int frameBottom = height - frameTop;
        graphics.fill(0, 0, width, height, 0x28040B12);
        graphics.fill(frameLeft - 3, frameTop - 3, frameRight + 3, frameBottom + 3, 0xD8203543);
        graphics.fill(frameLeft, frameTop, frameRight, frameBottom, 0xC90B1620);
        graphics.drawString(font, "CREATE: ORBITAL  //  НАВИГАЦИЯ И ПЛАНИРОВАНИЕ ПОЛЁТА",
                frameLeft + 10, frameTop + 10, 0xFF71E4DE, false);
        int mapLeft = frameLeft + 8;
        int mapTop = frameTop + 34;
        int sideLeft = frameRight - 238;
        int mapRight = sideLeft - 10;
        int mapBottom = frameBottom - 65;
        graphics.fill(mapLeft, mapTop, mapRight, mapBottom, 0xA90B1620);
        graphics.fill(sideLeft, mapTop, frameRight - 8, mapBottom, 0xB2162935);
        graphics.drawString(font, "СОЛНЕЧНАЯ СИСТЕМА // ОРБИТАЛЬНАЯ СХЕМА",
                mapLeft + 8, mapTop + 7, 0xFF9ED0D6, false);
        graphics.drawString(font, "МАНЁВРЫ И ТЕЛЕМЕТРИЯ",
                sideLeft + 9, mapTop + 7, 0xFF9ED0D6, false);

        graphics.enableScissor(mapLeft + 4, mapTop + 22, mapRight - 4, mapBottom - 4);
        drawSolarMap(graphics, mapLeft + 4, mapTop + 22,
                mapRight - mapLeft - 8, mapBottom - mapTop - 26);
        graphics.disableScissor();
        drawSidePanel(graphics, sideLeft + 9, mapTop + 24,
                frameRight - sideLeft - 25, mapBottom - mapTop - 30);

        graphics.drawString(font, "M / ESC — закрыть • Колесо — масштаб • Клик — цель • Манёвры применяются на сервере",
                frameLeft + 7, frameBottom - 14, 0xFF7795A5, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawSolarMap(GuiGraphics graphics, int left, int top, int mapWidth, int mapHeight) {
        long gameTime = data != null ? data.gameTime()
                : minecraft.level == null ? 0L : minecraft.level.getGameTime();
        String currentId = data == null ? "terra" : data.currentBodyId();
        String selectedId = data == null ? currentId : data.selectedBodyId();
        int zoom = data == null ? 0 : CelestialSystem.clampSolarMapZoom(data.zoomLevel());
        CelestialSystem.Body selected = CelestialSystem.findBody(selectedId)
                .orElse(CelestialSystem.findBody("terra").orElseThrow());
        CelestialSystem.Position focus = zoom == 0
                ? CelestialSystem.positionAt("sol", gameTime)
                : CelestialSystem.positionAt(selected.id(), gameTime);
        double viewRadius = 23_000.0D / (1 << zoom);
        float centreX = left + mapWidth * 0.5F;
        float centreY = top + mapHeight * 0.5F;
        for (int i = 1; i <= 4; i++) {
            float radius = Math.min(mapWidth, mapHeight) * i / 10.0F;
            drawCircle(graphics, centreX, centreY, radius, 0x345A8795, 48, 1);
        }
        drawLine(graphics, left, centreY, left + mapWidth, centreY, 0x385A8795, 1);
        drawLine(graphics, centreX, top, centreX, top + mapHeight, 0x385A8795, 1);

        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            if (body.isStar() || body.orbitalPeriodTicks() <= 0L) continue;
            boolean visibleOrbit = zoom == 0 ? "sol".equals(body.parentId())
                    : selected.id().equals(body.parentId());
            if (!visibleOrbit) continue;
            CelestialSystem.Position previous = null;
            for (int i = 0; i <= 80; i++) {
                long sampleTime = gameTime + Math.round(body.orbitalPeriodTicks() * i / 80.0D);
                CelestialSystem.Position point = CelestialSystem.positionAt(body.id(), sampleTime);
                if (previous != null) {
                    float[] a = project(previous, focus, viewRadius, centreX, centreY,
                            mapWidth, mapHeight);
                    float[] b = project(point, focus, viewRadius, centreX, centreY,
                            mapWidth, mapHeight);
                    drawClippedLine(graphics, a, b, left, top, left + mapWidth, top + mapHeight, 0x80627D8B, 1);
                }
                previous = point;
            }
        }

        drawTransferPath(graphics, focus, viewRadius, centreX, centreY, mapWidth, mapHeight,
                left, top, left + mapWidth, top + mapHeight, currentId, selectedId, gameTime,
                data == null ? null : data.shipPosition());

        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            boolean show;
            if (zoom == 0) {
                show = body.isStar() || "sol".equals(body.parentId());
            } else {
                show = body.id().equals(selected.id()) || body.isStar()
                        || selected.id().equals(body.parentId())
                        || body.parentId() != null && body.parentId().equals(selected.parentId());
            }
            if (!show) continue;
            CelestialSystem.Position position = CelestialSystem.positionAt(body.id(), gameTime);
            float[] p = project(position, focus, viewRadius, centreX, centreY, mapWidth, mapHeight);
            int radius = body.isStar() ? 5 : body.type().equals("MOON") ? 2 : 4;
            int color = body.isStar() ? 0xFFFFD66B : bodyColor(body.type());
            graphics.fill((int) p[0] - radius, (int) p[1] - radius,
                    (int) p[0] + radius + 1, (int) p[1] + radius + 1, color);
            if (body.id().equals(currentId)) {
                drawCircle(graphics, p[0], p[1], radius + 4, 0xFF65E3D6, 24, 1);
            }
            if (body.id().equals(selectedId)) {
                drawCircle(graphics, p[0], p[1], radius + 7, 0xFFFFC36B, 32, 2);
            }
            if (radius >= 4 || body.id().equals(selectedId)) {
                graphics.drawString(font, body.nameRu(), (int) p[0] + radius + 4,
                        (int) p[1] - 4, color, true);
            }
        }

        if (data != null && data.shipPosition() != null && data.shipPosition().isFinite()) {
            float[] ship = project(data.shipPosition(), focus, viewRadius, centreX, centreY,
                    mapWidth, mapHeight);
            drawCircle(graphics, ship[0], ship[1], 6, 0xFF64FFF0, 16, 2);
            drawLine(graphics, ship[0] - 8, ship[1], ship[0] + 8, ship[1], 0xFF64FFF0, 1);
            drawLine(graphics, ship[0], ship[1] - 8, ship[0], ship[1] + 8, 0xFF64FFF0, 1);
        }
        graphics.drawString(font, zoom == 0 ? "ВИД: СИСТЕМА" : "ВИД: " + selected.nameRu().toUpperCase(Locale.ROOT),
                left + 6, top + mapHeight - 13, 0xFF8DAAB8, false);
        graphics.drawString(font, "МАСШТАБ x" + (1 << zoom), left + mapWidth - 78,
                top + mapHeight - 13, 0xFF8DAAB8, false);
    }

    private void drawTransferPath(GuiGraphics graphics, CelestialSystem.Position focus, double viewRadius,
                                  float cx, float cy, int mapWidth, int mapHeight,
                                  int clipLeft, int clipTop, int clipRight, int clipBottom,
                                  String currentId, String targetId, long gameTime,
                                  CelestialSystem.Position shipPosition) {
        if (currentId.equals(targetId)) return;
        OrbitalNavigationSimulation.TransferPath path =
                OrbitalNavigationSimulation.transferPath(currentId, targetId, gameTime, shipPosition, 72);
        if (!path.isFinite()) return;
        float[] previous = null, first = null, last = null;
        int index = 0;
        for (CelestialSystem.Position point : path.points()) {
            float[] next = project(point, focus, viewRadius, cx, cy, mapWidth, mapHeight);
            if (first == null) first = next;
            if (previous != null) {
                int color = index % 6 < 4 ? 0xFFFFB45C : 0xCCF4D29A;
                drawClippedLine(graphics, previous, next,
                        clipLeft, clipTop, clipRight, clipBottom, color, 2);
            }
            previous = next;
            last = next;
            index++;
        }
        if (first != null) drawCircle(graphics, first[0], first[1], 4.0F, 0xFF64E6D8, 16, 2);
        if (last != null) drawCircle(graphics, last[0], last[1], 4.0F, 0xFFFFC36B, 16, 2);
    }

    private void drawSidePanel(GuiGraphics graphics, int x, int y, int panelWidth, int panelHeight) {
        if (data == null) {
            graphics.drawString(font, "НЕТ ДАННЫХ КОМПЬЮТЕРА", x, y, 0xFFFFB45C, false);
            graphics.drawString(font, "Проверь связь с пилотским", x, y + 16, 0xFFB5C7D0, false);
            graphics.drawString(font, "компьютером ракеты.", x, y + 29, 0xFFB5C7D0, false);
            return;
        }
        String current = CelestialSystem.findBody(data.currentBodyId())
                .map(CelestialSystem.Body::nameRu).orElse(data.currentBodyId());
        String target = CelestialSystem.findBody(data.targetBodyId())
                .map(CelestialSystem.Body::nameRu).orElse(data.targetBodyId());
        int lineY = y;
        lineY = panelLine(graphics, x, lineY, "ТЕКУЩЕЕ ТЕЛО: " + current, 0xFFB7D2DC);
        lineY = panelLine(graphics, x, lineY, "ЦЕЛЬ: " + target, 0xFFFFC36B);
        lineY = panelLine(graphics, x, lineY, "ПЛОСКОСТЬ AN/DN: " + target, 0xFFB79BFF);
        lineY = panelLine(graphics, x, lineY, "ФАЗА: " + OrbitalFlightSimulation.phaseLabel(data.phase()), 0xFF8CE9D4);
        lineY = panelLine(graphics, x, lineY,
                data.shipPosition() == null ? "КОРАБЛЬ: НЕТ ТЕЛЕМЕТРИИ" : "КОРАБЛЬ: ОТСЛЕЖИВАЕТСЯ",
                data.shipPosition() == null ? 0xFFFFB45C : 0xFF8CE9D4);

        OrbitalNavigationSimulation.TransferPlan transfer =
                OrbitalNavigationSimulation.planTransfer(data.currentBodyId(), data.targetBodyId(), data.gameTime());
        if (transfer.valid() && !data.currentBodyId().equals(data.targetBodyId())) {
            lineY = panelLine(graphics, x, lineY,
                    "ОКНО: " + (transfer.windowOpen() ? "ОТКРЫТО" : "ЧЕРЕЗ " + formatTicks(transfer.waitTicks())),
                    transfer.windowOpen() ? 0xFF8CE9D4 : 0xFFFFC36B);
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "ТРАНСФЕР ΔV %.1f", transfer.totalDeltaV()), 0xFFB7D2DC);
        }

        OrbitalMechanicsSimulation.OrbitElements orbit = data.orbitElements();
        if (orbit != null && orbit.isFinite() && orbit.bound()) {
            lineY = panelLine(graphics, x, lineY, String.format(Locale.ROOT, "ПЕРИЦЕНТР %.1f", orbit.periapsis()), 0xFFB7D2DC);
            lineY = panelLine(graphics, x, lineY, String.format(Locale.ROOT, "АПОЦЕНТР %.1f", orbit.apoapsis()), 0xFFB7D2DC);
            lineY = panelLine(graphics, x, lineY, String.format(Locale.ROOT, "НАКЛОН %.1f°", orbit.inclinationDegrees()), 0xFFB7D2DC);
        } else {
            lineY = panelLine(graphics, x, lineY, "ОРБИТА: НЕТ РЕШЕНИЯ", 0xFFFFB45C);
        }

        lineY += 7;
        lineY = panelLine(graphics, x, lineY, "РЕДАКТОР МАНЁВРОВ", 0xFFFFC36B);
        String nodeName = data.maneuverNode() == 0 ? "ВОСХОДЯЩИЙ AN" : "НИСХОДЯЩИЙ DN";
        lineY = panelLine(graphics, x, lineY, "УЗЕЛ: " + nodeName, 0xFFB7D2DC);
        lineY = panelLine(graphics, x, lineY, String.format(Locale.ROOT, "PROGRADE %+.1f", data.maneuverProgradeDeltaV()), 0xFF8CE9D4);
        lineY = panelLine(graphics, x, lineY, String.format(Locale.ROOT, "NORMAL %+.1f", data.maneuverNormalDeltaV()), 0xFF8CE9D4);
        lineY = panelLine(graphics, x, lineY, String.format(Locale.ROOT, "RADIAL %+.1f", data.maneuverRadialDeltaV()), 0xFF8CE9D4);
        double plannedDeltaV = Math.sqrt(data.maneuverProgradeDeltaV() * data.maneuverProgradeDeltaV()
                + data.maneuverNormalDeltaV() * data.maneuverNormalDeltaV()
                + data.maneuverRadialDeltaV() * data.maneuverRadialDeltaV());
        lineY = panelLine(graphics, x, lineY,
                String.format(Locale.ROOT, "ИМПУЛЬС ΔV %.2f", plannedDeltaV), 0xFF8CE9D4);
        OrbitalNavigationSimulation.ManeuverNodes nodes = data.maneuverNodes();
        if (nodes != null && nodes.valid()) {
            OrbitalNavigationSimulation.NodePass node = data.maneuverNode() == 0
                    ? nodes.ascending() : nodes.descending();
            lineY = panelLine(graphics, x, lineY, "УЗЕЛ ЧЕРЕЗ " + formatTicks(node.timeToNodeTicks()), 0xFFB7D2DC);
        } else {
            lineY = panelLine(graphics, x, lineY, "УЗЛЫ: НУЖНА ЗАМКНУТАЯ ОРБИТА", 0xFFFFB45C);
        }
        lineY = panelLine(graphics, x, lineY, data.maneuverPlanned()
                ? "СТАТУС: УЗЕЛ ЗАПЛАНИРОВАН" : "СТАТУС: ЧЕРНОВИК", data.maneuverPlanned()
                ? 0xFF8CE9D4 : 0xFFB7D2DC);
        if (data.maneuverPlanned()) {
            lineY = panelLine(graphics, x, lineY,
                    "УЗЕЛ ЧЕРЕЗ " + formatTicks(Math.max(0L, data.maneuverBurnTick() - data.gameTime())),
                    0xFFFFC36B);
        }
        if (data.maneuverBurnActive()) {
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "СОВМЕЩЕНИЕ %.0f%%", data.maneuverBurnAlignment() * 100.0D),
                    data.maneuverBurnAlignment() >= 0.75D ? 0xFF8CE9D4 : 0xFFFFB45C);
            lineY = panelLine(graphics, x, lineY, "ИМПУЛЬС: ВЫПОЛНЯЕТСЯ", 0xFFFFC36B);
        }
        if (lineY < y + panelHeight - 34) {
            drawOrbitInset(graphics, x, lineY + 7, Math.max(80, panelWidth - 10), y + panelHeight - lineY - 16);
        }
    }

    private void drawOrbitInset(GuiGraphics graphics, int x, int y, int w, int h) {
        OrbitalMechanicsSimulation.OrbitElements orbit = data.orbitElements();
        if (orbit == null || !orbit.bound() || !orbit.isFinite()) return;
        int cx = x + w / 2;
        int cy = y + Math.max(24, h / 2);
        int rx = Math.max(12, Math.min(w / 2 - 12, 75));
        int ry = Math.max(9, Math.min(h / 2 - 16, 36));
        graphics.drawString(font, "ЛОКАЛЬНАЯ ОРБИТА", x + 2, y, 0xFF9EC7D3, false);
        drawEllipse(graphics, cx, cy, rx, ry, 0xFF6D9FB5);
        float craftX = cx + (float) Math.cos(Math.toRadians(orbit.trueAnomalyDegrees())) * rx;
        float craftY = cy - (float) Math.sin(Math.toRadians(orbit.trueAnomalyDegrees())) * ry;
        drawCircle(graphics, craftX, craftY, 4, 0xFF62E6E0, 16, 2);
        OrbitalNavigationSimulation.ManeuverNodes nodes = data.maneuverNodes();
        if (nodes != null && nodes.valid()) {
            float anX = cx + (float) Math.cos(Math.toRadians(nodes.ascending().trueAnomalyDegrees())) * rx;
            float anY = cy - (float) Math.sin(Math.toRadians(nodes.ascending().trueAnomalyDegrees())) * ry;
            float dnX = cx + (float) Math.cos(Math.toRadians(nodes.descending().trueAnomalyDegrees())) * rx;
            float dnY = cy - (float) Math.sin(Math.toRadians(nodes.descending().trueAnomalyDegrees())) * ry;
            drawCircle(graphics, anX, anY, data.maneuverNode() == 0 ? 5 : 3,
                    0xFFFFB45C, 16, data.maneuverNode() == 0 ? 2 : 1);
            drawCircle(graphics, dnX, dnY, data.maneuverNode() == 1 ? 5 : 3,
                    0xFF8BC8FF, 16, data.maneuverNode() == 1 ? 2 : 1);
        }
        double plannedMagnitude = Math.sqrt(data.maneuverProgradeDeltaV() * data.maneuverProgradeDeltaV()
                + data.maneuverRadialDeltaV() * data.maneuverRadialDeltaV());
        double radialX = (craftX - cx) / Math.max(1.0D, rx);
        double radialY = (craftY - cy) / Math.max(1.0D, ry);
        double progradeX = -radialY;
        double progradeY = radialX;
        double vectorX = progradeX * data.maneuverProgradeDeltaV()
                + radialX * data.maneuverRadialDeltaV();
        double vectorY = progradeY * data.maneuverProgradeDeltaV()
                + radialY * data.maneuverRadialDeltaV();
        if (plannedMagnitude >= 0.01D) {
            float endX = craftX + (float) (vectorX * 0.18D);
            float endY = craftY - (float) (vectorY * 0.18D);
            drawLine(graphics, craftX, craftY, endX, endY, 0xFFFFC36B, 2);
            drawCircle(graphics, endX, endY, 2.5F, 0xFFFFC36B, 12, 2);
        }
        if (Math.abs(data.maneuverNormalDeltaV()) > 0.01D) {
            graphics.drawString(font, String.format(Locale.ROOT, "N %+.1f", data.maneuverNormalDeltaV()),
                    x + 4, y + h - 12, 0xFFB79BFF, false);
        }
    }

    private int panelLine(GuiGraphics graphics, int x, int y, String value, int color) {
        graphics.drawString(font, value, x, y, color, false);
        return y + 13;
    }

    private static float[] project(CelestialSystem.Position p, CelestialSystem.Position focus,
                                   double radius, float cx, float cy, int w, int h) {
        return new float[]{
                cx + (float) ((p.x() - focus.x()) / radius) * (w * 0.48F),
                cy - (float) ((p.z() - focus.z()) / radius) * (h * 0.48F)
        };
    }

    private static int bodyColor(String type) {
        return switch (type) {
            case "HABITABLE" -> 0xFF5ED4AA;
            case "DESERT" -> 0xFFD77A56;
            case "GAS_GIANT", "RINGED_GIANT" -> 0xFFE7B06E;
            case "ICE_GIANT" -> 0xFF75C9EE;
            case "MOON", "ASTEROID" -> 0xFFB7C1CA;
            default -> 0xFF91A5B5;
        };
    }

    private static void drawEllipse(GuiGraphics graphics, float cx, float cy, float rx, float ry, int color) {
        float[] previous = null;
        for (int i = 0; i <= 96; i++) {
            double angle = Math.PI * 2.0D * i / 96.0D;
            float[] point = {cx + (float) Math.cos(angle) * rx, cy + (float) Math.sin(angle) * ry};
            if (previous != null) drawLine(graphics, previous[0], previous[1], point[0], point[1], color, 1);
            previous = point;
        }
    }

    private static void drawCircle(GuiGraphics graphics, float cx, float cy, float r,
                                   int color, int segments, int thickness) {
        float[] previous = null;
        for (int i = 0; i <= segments; i++) {
            double angle = Math.PI * 2.0D * i / segments;
            float[] point = {cx + (float) Math.cos(angle) * r, cy + (float) Math.sin(angle) * r};
            if (previous != null) drawLine(graphics, previous[0], previous[1], point[0], point[1], color, thickness);
            previous = point;
        }
    }

    private static void drawClippedLine(GuiGraphics graphics, float[] a, float[] b,
                                        int l, int t, int r, int bottom, int color, int thickness) {
        if (a[0] < l - 300 || a[0] > r + 300 || a[1] < t - 300 || a[1] > bottom + 300
                || b[0] < l - 300 || b[0] > r + 300 || b[1] < t - 300 || b[1] > bottom + 300) return;
        drawLine(graphics, a[0], a[1], b[0], b[1], color, thickness);
    }

    private static void drawLine(GuiGraphics graphics, float x0, float y0, float x1, float y1,
                                 int color, int thickness) {
        double dx = x1 - x0;
        double dy = y1 - y0;
        double length = Math.hypot(dx, dy);
        if (!Double.isFinite(length) || length < 0.5D) return;
        graphics.pose().pushPose();
        graphics.pose().translate(x0, y0, 0.0D);
        graphics.pose().mulPose(Axis.ZP.rotation((float) Math.atan2(dy, dx)));
        int end = Math.max(1, (int) Math.ceil(length));
        int half = Math.max(0, thickness / 2);
        graphics.fill(0, -half, end, half + 1, color);
        graphics.pose().popPose();
    }

    private static String formatTicks(long ticks) {
        long seconds = Math.max(0L, (ticks + 19L) / 20L);
        if (seconds < 60) return seconds + "с";
        long minutes = (seconds + 59) / 60;
        if (minutes < 60) return minutes + "м";
        return minutes / 60 + "ч " + minutes % 60 + "м";
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0 || data == null || minecraft.level == null) return false;

        int frameLeft = Math.max(18, width / 8);
        int frameTop = Math.max(18, height / 8);
        int frameRight = width - frameLeft;
        int frameBottom = height - frameTop;
        int mapLeft = frameLeft + 8;
        int mapTop = frameTop + 34;
        int sideLeft = frameRight - 238;
        int mapRight = sideLeft - 10;
        int mapBottom = frameBottom - 65;
        int left = mapLeft + 4;
        int top = mapTop + 22;
        int mapWidth = mapRight - mapLeft - 8;
        int mapHeight = mapBottom - mapTop - 26;
        if (mouseX < left || mouseX > left + mapWidth || mouseY < top || mouseY > top + mapHeight) {
            return false;
        }

        int zoom = CelestialSystem.clampSolarMapZoom(data.zoomLevel());
        CelestialSystem.Body selected = CelestialSystem.findBody(data.selectedBodyId())
                .orElse(CelestialSystem.findBody("terra").orElseThrow());
        CelestialSystem.Position focus = zoom == 0
                ? CelestialSystem.positionAt("sol", data.gameTime())
                : CelestialSystem.positionAt(selected.id(), data.gameTime());
        double viewRadius = 23_000.0D / (1 << zoom);
        float cx = left + mapWidth * 0.5F;
        float cy = top + mapHeight * 0.5F;
        CelestialSystem.Body nearest = null;
        double bestDistance = 14.0D * 14.0D;
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            boolean visible;
            if (zoom == 0) visible = body.isStar() || "sol".equals(body.parentId());
            else {
                visible = body.id().equals(selected.id()) || body.isStar()
                        || selected.id().equals(body.parentId())
                        || body.parentId() != null && body.parentId().equals(selected.parentId());
            }
            if (!visible || body.isStar()) continue;
            CelestialSystem.Position position = CelestialSystem.positionAt(body.id(), data.gameTime());
            float[] point = project(position, focus, viewRadius, cx, cy, mapWidth, mapHeight);
            double dx = point[0] - mouseX;
            double dy = point[1] - mouseY;
            double distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = body;
            }
        }
        if (nearest != null) {
            CockpitMapPayload.sendAction(13, CelestialSystem.BODIES.indexOf(nearest));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (data == null || scrollY == 0.0D) return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        int frameLeft = Math.max(18, width / 8);
        int frameTop = Math.max(18, height / 8);
        int frameRight = width - frameLeft;
        int frameBottom = height - frameTop;
        int mapLeft = frameLeft + 8;
        int mapTop = frameTop + 34;
        int sideLeft = frameRight - 238;
        int mapRight = sideLeft - 10;
        int mapBottom = frameBottom - 65;
        int left = mapLeft + 4, top = mapTop + 22;
        int mapWidth = mapRight - mapLeft - 8, mapHeight = mapBottom - mapTop - 26;
        if (mouseX < left || mouseX > left + mapWidth || mouseY < top || mouseY > top + mapHeight) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        CockpitMapPayload.sendAction(scrollY > 0.0D ? 3 : 2, scrollY > 0.0D ? 1 : -1);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_M) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
