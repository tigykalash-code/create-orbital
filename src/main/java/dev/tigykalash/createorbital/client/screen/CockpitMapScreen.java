package dev.tigykalash.createorbital.client.screen;

import com.mojang.math.Axis;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.network.CockpitMapPayload;
import dev.tigykalash.createorbital.space.CelestialSystem;
import dev.tigykalash.createorbital.space.CockpitSeatAccess;
import dev.tigykalash.createorbital.space.OrbitalFlightSimulation;
import dev.tigykalash.createorbital.space.OrbitalMechanicsSimulation;
import dev.tigykalash.createorbital.space.OrbitalNavigationSimulation;
import dev.tigykalash.createorbital.space.OrbitalPhysicsSimulation;
import dev.tigykalash.createorbital.space.CelestialEnvironmentSimulation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * Interactive orbital map inspired by the free-flight planning workflow of
 * spaceflight simulators. All map camera movement is local; flight plans and
 * maneuver edits remain server-authoritative.
 */
public final class CockpitMapScreen extends Screen {
    private static final double BASE_VIEW_RADIUS = 24_000.0D;
    private static final double MIN_ZOOM = 0.18D;
    private static final double MAX_ZOOM = 650.0D;
    private static final int SIDE_PANEL_WIDTH = 250;

    private AvionicsModuleBlockEntity.SolarMapRenderData data;
    private int refreshTicks;
    private double viewCenterX = Double.NaN;
    private double viewCenterY = 0.0D;
    private double viewCenterZ = Double.NaN;
    private double viewZoom = 1.0D;
    private double viewYawDegrees;
    private double viewPitchDegrees = 28.0D;
    private boolean dragging;
    private boolean dragMoved;
    private int dragButton = -1;
    private double lastMouseX;
    private double lastMouseY;
    private double pressMouseX;
    private double pressMouseY;

    private record MapViewport(int left, int top, int right, int bottom) {
        int width() { return Math.max(1, right - left); }
        int height() { return Math.max(1, bottom - top); }
        float centerX() { return (left + right) * 0.5F; }
        float centerY() { return (top + bottom) * 0.5F; }
        boolean contains(double x, double y) {
            return x >= left && x <= right && y >= top && y <= bottom;
        }
    }

    public CockpitMapScreen() {
        super(Component.literal("Create: Orbital — Карта полёта"));
    }

    @Override
    protected void init() {
        int frameLeft = 14;
        int frameRight = width - 14;
        int frameBottom = height - 14;
        int columns = 7;
        int gap = 3;
        int buttonWidth = Math.max(52, Math.min(105,
                (frameRight - frameLeft - 24 - (columns - 1) * gap) / columns));
        int totalWidth = columns * buttonWidth + (columns - 1) * gap;
        int buttonLeft = frameLeft + Math.max(5, (frameRight - frameLeft - totalWidth) / 2);
        int rowOneY = frameBottom - 52;
        int rowTwoY = rowOneY + 23;

        addActionButton(buttonLeft, rowOneY, buttonWidth, "＋ УЗЕЛ", 14, 1);
        addActionButton(buttonLeft, rowOneY, buttonWidth, "◀ УЗЕЛ", 15, -1);
        addActionButton(buttonLeft, rowOneY, buttonWidth, "УЗЕЛ ▶", 16, 1);
        addActionButton(buttonLeft, rowOneY, buttonWidth, "УДАЛИТЬ", 17, 1);
        addActionButton(buttonLeft, rowOneY, buttonWidth, "В ОЧЕРЕДЬ", 18, 1);
        addActionButton(buttonLeft, rowOneY, buttonWidth, "AN / DN", 4, 1);
        addActionButton(buttonLeft, rowOneY, buttonWidth, "СБРОС", 12, 1);

        addActionButton(buttonLeft, rowTwoY, buttonWidth, "P −", 5, -1);
        addActionButton(buttonLeft, rowTwoY, buttonWidth, "P ＋", 6, 1);
        addActionButton(buttonLeft, rowTwoY, buttonWidth, "N −", 7, -1);
        addActionButton(buttonLeft, rowTwoY, buttonWidth, "N ＋", 8, 1);
        addActionButton(buttonLeft, rowTwoY, buttonWidth, "R −", 9, -1);
        addActionButton(buttonLeft, rowTwoY, buttonWidth, "R ＋", 10, 1);
        addActionButton(buttonLeft, rowTwoY, buttonWidth, "ЦЕЛЬ ▶", 1, 1);

        addRenderableWidget(Button.builder(Component.literal("СИСТЕМА"),
                button -> fitSolarSystem())
                .bounds(frameLeft + 8, 18, 78, 20).build());
        addRenderableWidget(Button.builder(Component.literal("КОРАБЛЬ"),
                button -> focusShip())
                .bounds(frameLeft + 91, 18, 78, 20).build());
        refreshData();
        initializeCamera();
    }

    private void addActionButton(int startX, int y, int buttonWidth,
                                 String label, int action, int amount) {
        int index = children().size();
        // The first 2 x 7 action rows are laid out independently of the two
        // camera buttons added afterwards.
        int actionIndex = actionIndexForLabel(label);
        int row = actionIndex / 7;
        int column = actionIndex % 7;
        int x = startX + column * (buttonWidth + 3);
        addRenderableWidget(Button.builder(Component.literal(label),
                button -> CockpitMapPayload.sendAction(action, amount))
                .bounds(x, y + row * 0, buttonWidth, 20).build());
    }

    private int actionIndexForLabel(String label) {
        return switch (label) {
            case "＋ УЗЕЛ" -> 0;
            case "◀ УЗЕЛ" -> 1;
            case "УЗЕЛ ▶" -> 2;
            case "УДАЛИТЬ" -> 3;
            case "В ОЧЕРЕДЬ" -> 4;
            case "AN / DN" -> 5;
            case "СБРОС" -> 6;
            case "P −" -> 7;
            case "P ＋" -> 8;
            case "N −" -> 9;
            case "N ＋" -> 10;
            case "R −" -> 11;
            case "R ＋" -> 12;
            default -> 13;
        };
    }

    private void refreshData() {
        Player player = minecraft == null ? null : minecraft.player;
        AvionicsModuleBlockEntity computer = CockpitSeatAccess.findComputer(player);
        data = computer == null ? null : computer.getCockpitMapRenderData();
    }

    private void initializeCamera() {
        if (Double.isFinite(viewCenterX) && Double.isFinite(viewCenterZ)) return;
        if (data != null && data.shipPosition() != null && data.shipPosition().isFinite()) {
            viewCenterX = data.shipPosition().x();
            viewCenterY = data.shipPosition().y();
            viewCenterZ = data.shipPosition().z();
            viewZoom = 4.0D;
        } else if (data != null) {
            CelestialSystem.Position body = CelestialSystem.positionAt(data.currentBodyId(), data.gameTime());
            viewCenterX = body.x();
            viewCenterY = body.y();
            viewCenterZ = body.z();
            viewZoom = 2.4D;
        } else {
            viewCenterX = 0.0D;
            viewCenterY = 0.0D;
            viewCenterZ = 0.0D;
            viewZoom = 1.0D;
        }
    }

    private MapViewport viewport() {
        int frameLeft = 14;
        int frameTop = 14;
        int frameRight = width - 14;
        int frameBottom = height - 14;
        int sideLeft = frameRight - SIDE_PANEL_WIDTH;
        return new MapViewport(frameLeft + 12, frameTop + 48,
                sideLeft - 10, frameBottom - 78);
    }

    private void fitSolarSystem() {
        viewCenterX = 0.0D;
        viewCenterY = 0.0D;
        viewCenterZ = 0.0D;
        viewZoom = 1.0D;
        viewYawDegrees = 0.0D;
        viewPitchDegrees = 28.0D;
    }

    private void focusShip() {
        if (data == null || data.shipPosition() == null || !data.shipPosition().isFinite()) return;
        viewCenterX = data.shipPosition().x();
        viewCenterY = data.shipPosition().y();
        viewCenterZ = data.shipPosition().z();
        viewZoom = 28.0D;
    }

    private double worldPerPixel(MapViewport map) {
        return (BASE_VIEW_RADIUS / Math.max(MIN_ZOOM, viewZoom) * 2.0D) / map.width();
    }

    private float[] project(CelestialSystem.Position point, MapViewport map) {
        double yaw = Math.toRadians(viewYawDegrees);
        double pitch = Math.toRadians(viewPitchDegrees);
        double dx = point.x() - viewCenterX;
        double dy = point.y() - viewCenterY;
        double dz = point.z() - viewCenterZ;
        double rotatedX = dx * Math.cos(yaw) + dz * Math.sin(yaw);
        double rotatedZ = -dx * Math.sin(yaw) + dz * Math.cos(yaw);
        double vertical = rotatedZ * Math.cos(pitch) + dy * Math.sin(pitch);
        double scale = 1.0D / worldPerPixel(map);
        return new float[]{
                map.centerX() + (float) (rotatedX * scale),
                map.centerY() - (float) (vertical * scale)
        };
    }

    /** Unprojects onto the camera's central-height plane for stable zoom anchoring. */
    private CelestialSystem.Position unproject(double x, double y, MapViewport map) {
        double yaw = Math.toRadians(viewYawDegrees);
        double pitch = Math.toRadians(viewPitchDegrees);
        double scale = worldPerPixel(map);
        double rotatedX = (x - map.centerX()) * scale;
        double cosinePitch = Math.max(0.25D, Math.cos(pitch));
        double rotatedZ = (map.centerY() - y) * scale / cosinePitch;
        double dx = rotatedX * Math.cos(yaw) - rotatedZ * Math.sin(yaw);
        double dz = rotatedX * Math.sin(yaw) + rotatedZ * Math.cos(yaw);
        return new CelestialSystem.Position(viewCenterX + dx, viewCenterY, viewCenterZ + dz);
    }

    private void zoomAt(double mouseX, double mouseY, double scrollY) {
        MapViewport map = viewport();
        CelestialSystem.Position anchor = unproject(mouseX, mouseY, map);
        double multiplier = Math.pow(1.20D, scrollY);
        double next = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, viewZoom * multiplier));
        if (Math.abs(next - viewZoom) < 1.0E-8D) return;
        viewZoom = next;
        double yaw = Math.toRadians(viewYawDegrees);
        double pitch = Math.toRadians(viewPitchDegrees);
        double scale = worldPerPixel(map);
        double rotatedX = (mouseX - map.centerX()) * scale;
        double rotatedZ = (map.centerY() - mouseY) * scale
                / Math.max(0.25D, Math.cos(pitch));
        viewCenterX = anchor.x() - (rotatedX * Math.cos(yaw) - rotatedZ * Math.sin(yaw));
        viewCenterZ = anchor.z() - (rotatedX * Math.sin(yaw) + rotatedZ * Math.cos(yaw));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (++refreshTicks >= 5) {
            refreshTicks = 0;
            refreshData();
            initializeCamera();
        }
        int frameLeft = 14;
        int frameTop = 14;
        int frameRight = width - 14;
        int frameBottom = height - 14;
        int sideLeft = frameRight - SIDE_PANEL_WIDTH;
        MapViewport map = viewport();

        graphics.fill(0, 0, width, height, 0x7002070C);
        graphics.fill(frameLeft - 2, frameTop - 2, frameRight + 2, frameBottom + 2, 0xF01A3340);
        graphics.fill(frameLeft, frameTop, frameRight, frameBottom, 0xE90A141D);
        graphics.drawString(font, "CREATE: ORBITAL  /  НАВИГАЦИЯ", frameLeft + 182,
                frameTop + 25, 0xFF80E4D8, false);
        graphics.drawString(font, "ЛКМ: ПАНОРАМА • ПКМ: ВРАЩЕНИЕ • КОЛЕСО: МАСШТАБ • HOME: СБРОС ВИДА",
                frameLeft + 12, frameTop + 30, 0xFF7F9DAA, false);

        graphics.fill(map.left() - 2, map.top() - 2, map.right() + 2, map.bottom() + 2, 0xC6294654);
        graphics.fill(map.left(), map.top(), map.right(), map.bottom(), 0xB906111A);
        graphics.fill(sideLeft, map.top(), frameRight - 8, map.bottom(), 0xD4152833);
        graphics.drawString(font, "ОРБИТАЛЬНАЯ КАРТА", map.left() + 8, map.top() + 7, 0xFF9ED0D6, false);
        graphics.drawString(font, "МАНЁВРЫ / ДАННЫЕ", sideLeft + 9, map.top() + 7, 0xFF9ED0D6, false);

        graphics.enableScissor(map.left() + 2, map.top() + 22, map.right() - 2, map.bottom() - 2);
        drawSolarMap(graphics, map, mouseX, mouseY);
        graphics.disableScissor();
        drawSidePanel(graphics, sideLeft + 9, map.top() + 24,
                frameRight - sideLeft - 26, map.bottom() - map.top() - 30);

        graphics.drawString(font, String.format(Locale.ROOT, "ZOOM %.2f×", viewZoom),
                map.left() + 8, map.bottom() - 13, 0xFF86A9B7, false);
        graphics.drawString(font, "M / ESC — закрыть", sideLeft + 9, map.bottom() - 13, 0xFF86A9B7, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawSolarMap(GuiGraphics graphics, MapViewport map, int mouseX, int mouseY) {
        long gameTime = data != null ? data.gameTime()
                : minecraft.level == null ? 0L : minecraft.level.getGameTime();
        drawGrid(graphics, map);

        // Planetary and lunar orbit tracks.
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            if (body.isStar() || body.orbitalPeriodTicks() <= 0L) continue;
            boolean showOrbit = viewZoom < 4.0D
                    ? "sol".equals(body.parentId())
                    : isLocalNeighbour(body, data == null ? "terra" : data.selectedBodyId());
            if (!showOrbit) continue;
            CelestialSystem.Position previous = null;
            for (int i = 0; i <= 96; i++) {
                long sampleTime = gameTime + Math.round(body.orbitalPeriodTicks() * i / 96.0D);
                CelestialSystem.Position point = CelestialSystem.positionAt(body.id(), sampleTime);
                float[] next = project(point, map);
                if (previous != null) {
                    float[] before = project(previous, map);
                    drawClippedLine(graphics, before, next,
                            map.left(), map.top(), map.right(), map.bottom(), 0x76607F91, 1);
                }
                previous = point;
            }
        }

        String currentId = data == null ? "terra" : data.currentBodyId();
        String selectedId = data == null ? currentId : data.selectedBodyId();
        drawTransferPath(graphics, map, currentId, selectedId, gameTime,
                data == null ? null : data.shipPosition());

        // Local current orbit and the predicted orbit after the edited maneuver.
        drawCraftOrbitPreview(graphics, map, gameTime);

        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            CelestialSystem.Position position = CelestialSystem.positionAt(body.id(), gameTime);
            float[] p = project(position, map);
            if (p[0] < map.left() - 24 || p[0] > map.right() + 24
                    || p[1] < map.top() - 24 || p[1] > map.bottom() + 24) continue;
            int radius = body.isStar() ? 5 : body.isMoon()
                    ? (viewZoom > 3.5D ? 3 : 2) : 4;
            int color = body.isStar() ? 0xFFFFD66B : bodyColor(body.type());
            graphics.fill((int) p[0] - radius, (int) p[1] - radius,
                    (int) p[0] + radius + 1, (int) p[1] + radius + 1, color);
            if (body.id().equals(currentId)) {
                drawCircle(graphics, p[0], p[1], radius + 5, 0xFF65E3D6, 24, 1);
            }
            if (body.id().equals(selectedId)) {
                drawCircle(graphics, p[0], p[1], radius + 8, 0xFFFFC36B, 32, 2);
            }
            if (radius >= 3 || body.id().equals(selectedId)) {
                graphics.drawString(font, body.nameRu(), (int) p[0] + radius + 4,
                        (int) p[1] - 4, color, true);
            }
        }

        if (data != null && data.shipPosition() != null && data.shipPosition().isFinite()) {
            float[] ship = project(data.shipPosition(), map);
            drawCircle(graphics, ship[0], ship[1], 7, 0xFF64FFF0, 20, 2);
            drawLine(graphics, ship[0] - 10, ship[1], ship[0] + 10, ship[1], 0xFF64FFF0, 1);
            drawLine(graphics, ship[0], ship[1] - 10, ship[0], ship[1] + 10, 0xFF64FFF0, 1);
            graphics.drawString(font, "КОРАБЛЬ", (int) ship[0] + 9, (int) ship[1] + 7, 0xFF64FFF0, true);
        }

        drawManeuverNodeMarkers(graphics, map, gameTime);

        if (map.contains(mouseX, mouseY)) {
            CelestialSystem.Position cursor = unproject(mouseX, mouseY, map);
            graphics.drawString(font, String.format(Locale.ROOT, "X %.0f  Z %.0f", cursor.x(), cursor.z()),
                    map.left() + 8, map.top() + 23, 0xFF8CA8B5, false);
        }
    }

    private void drawGrid(GuiGraphics graphics, MapViewport map) {
        double worldPerPixel = worldPerPixel(map);
        double roughStep = worldPerPixel * 72.0D;
        double power = Math.pow(10.0D, Math.floor(Math.log10(Math.max(1.0D, roughStep))));
        double normalized = roughStep / power;
        double step = (normalized < 2.0D ? 2.0D : normalized < 5.0D ? 5.0D : 10.0D) * power;
        CelestialSystem.Position topLeft = unproject(map.left(), map.top(), map);
        CelestialSystem.Position bottomRight = unproject(map.right(), map.bottom(), map);
        double firstX = Math.floor(topLeft.x() / step) * step;
        double firstZ = Math.floor(bottomRight.z() / step) * step;
        for (double x = firstX; x <= bottomRight.x(); x += step) {
            float[] a = project(new CelestialSystem.Position(x, 0.0D, topLeft.z()), map);
            float[] b = project(new CelestialSystem.Position(x, 0.0D, bottomRight.z()), map);
            drawLine(graphics, a[0], a[1], b[0], b[1], 0x245B8192, 1);
        }
        for (double z = firstZ; z <= topLeft.z(); z += step) {
            float[] a = project(new CelestialSystem.Position(topLeft.x(), 0.0D, z), map);
            float[] b = project(new CelestialSystem.Position(bottomRight.x(), 0.0D, z), map);
            drawLine(graphics, a[0], a[1], b[0], b[1], 0x245B8192, 1);
        }
        float[] origin = project(new CelestialSystem.Position(0.0D, 0.0D, 0.0D), map);
        if (origin[0] >= map.left() && origin[0] <= map.right()
                && origin[1] >= map.top() && origin[1] <= map.bottom()) {
            drawCircle(graphics, origin[0], origin[1], 9, 0xFFFFD56A, 24, 1);
        }
    }

    private boolean isLocalNeighbour(CelestialSystem.Body body, String selectedId) {
        CelestialSystem.Body selected = CelestialSystem.findBody(selectedId).orElse(null);
        if (selected == null) return "sol".equals(body.parentId());
        return body.id().equals(selected.id())
                || java.util.Objects.equals(body.parentId(), selected.id())
                || java.util.Objects.equals(body.parentId(), selected.parentId());
    }

    private void drawTransferPath(GuiGraphics graphics, MapViewport map,
                                  String currentId, String targetId, long gameTime,
                                  CelestialSystem.Position shipPosition) {
        if (currentId.equals(targetId)) return;
        OrbitalNavigationSimulation.TransferPath path =
                OrbitalNavigationSimulation.transferPath(currentId, targetId, gameTime, shipPosition, 96);
        if (!path.isFinite()) return;
        float[] previous = null;
        int index = 0;
        for (CelestialSystem.Position point : path.points()) {
            float[] next = project(point, map);
            if (previous != null) {
                int color = index % 7 < 4 ? 0xFFFFB45C : 0xBEEAC78A;
                drawClippedLine(graphics, previous, next,
                        map.left(), map.top(), map.right(), map.bottom(), color, 2);
            }
            previous = next;
            index++;
        }
    }

    private void drawCraftOrbitPreview(GuiGraphics graphics, MapViewport map, long gameTime) {
        if (data == null || !OrbitalNavigationSimulation.canRenderOrbit(data.orbitElements())) return;
        String orbitBodyId = data.phase() == OrbitalFlightSimulation.Phase.TRANSFER
                ? "sol" : data.currentBodyId();
        double mu = OrbitalPhysicsSimulation.gravitationalParameter(orbitBodyId);
        OrbitalNavigationSimulation.OrbitPreview preview =
                OrbitalNavigationSimulation.previewOrbitAfterImpulse(data.orbitElements(), mu,
                        data.maneuverProgradeDeltaV(), data.maneuverNormalDeltaV(),
                        data.maneuverRadialDeltaV(), 120);
        if (!preview.isFinite()) return;
        CelestialSystem.Position center = CelestialSystem.positionAt(orbitBodyId, gameTime);
        drawOrbitTrace(graphics, map, preview.currentOrbit(), center, 0xB879C9E6, 1, 3);
        drawOrbitTrace(graphics, map, preview.predictedOrbit(), center, 0xFFFFB45C, 2, 5);
        graphics.drawString(font, "ОРБИТА ПОСЛЕ Δv", map.left() + 8, map.top() + 36,
                0xFFFFC078, false);
    }

    private void drawOrbitTrace(GuiGraphics graphics, MapViewport map,
                                java.util.List<CelestialSystem.Position> points,
                                CelestialSystem.Position center, int color, int thickness, int dash) {
        float[] previous = null;
        int index = 0;
        for (CelestialSystem.Position point : points) {
            float[] next = project(center.add(point), map);
            if (previous != null && index % dash < dash - 1) {
                drawClippedLine(graphics, previous, next,
                        map.left(), map.top(), map.right(), map.bottom(), color, thickness);
            }
            previous = next;
            index++;
        }
    }

    private void drawManeuverNodeMarkers(GuiGraphics graphics, MapViewport map, long gameTime) {
        if (data == null || data.orbitElements() == null || !data.orbitElements().isFinite()) return;
        String orbitBodyId = data.phase() == OrbitalFlightSimulation.Phase.TRANSFER
                ? "sol" : data.currentBodyId();
        CelestialSystem.Position center = CelestialSystem.positionAt(orbitBodyId, gameTime);
        OrbitalNavigationSimulation.ManeuverNodes nodes = data.maneuverNodes();
        if (nodes == null || !nodes.valid()) return;
        OrbitalNavigationSimulation.NodePass an = nodes.ascending();
        OrbitalNavigationSimulation.NodePass dn = nodes.descending();
        drawNodeMarker(graphics, map, center, an, "AN", 0xFFFFBD66,
                data.maneuverNode() == 0);
        drawNodeMarker(graphics, map, center, dn, "DN", 0xFF8DCBFF,
                data.maneuverNode() == 1);
    }

    private void drawNodeMarker(GuiGraphics graphics, MapViewport map, CelestialSystem.Position center,
                                OrbitalNavigationSimulation.NodePass node, String label, int color,
                                boolean selected) {
        if (node == null || !node.valid()) return;
        CelestialSystem.Position local = OrbitalNavigationSimulation.orbitPositionAtTrueAnomaly(
                data.orbitElements(), node.trueAnomalyDegrees());
        if (!local.isFinite()) return;
        float[] p = project(center.add(local), map);
        if (p[0] < map.left() - 12 || p[0] > map.right() + 12
                || p[1] < map.top() - 12 || p[1] > map.bottom() + 12) return;
        drawDiamond(graphics, p[0], p[1], selected ? 7 : 5, color);
        graphics.drawString(font, label + " " + formatTicks(node.timeToNodeTicks()),
                (int) p[0] + 7, (int) p[1] + 4, color, true);
    }

    private void drawSidePanel(GuiGraphics graphics, int x, int y, int panelWidth, int panelHeight) {
        if (data == null) {
            graphics.drawString(font, "НЕТ ДАННЫХ КОМПЬЮТЕРА", x, y, 0xFFFFB45C, false);
            graphics.drawString(font, "Проверь пилотский модуль", x, y + 16, 0xFFB5C7D0, false);
            return;
        }
        String current = CelestialSystem.findBody(data.currentBodyId())
                .map(CelestialSystem.Body::nameRu).orElse(data.currentBodyId());
        String target = CelestialSystem.findBody(data.targetBodyId())
                .map(CelestialSystem.Body::nameRu).orElse(data.targetBodyId());
        int lineY = y;
        lineY = panelLine(graphics, x, lineY, "КОРАБЛЬ: " + current, 0xFFB7D2DC);
        lineY = panelLine(graphics, x, lineY, "ЦЕЛЬ: " + target, 0xFFFFC36B);
        lineY = panelLine(graphics, x, lineY, "ФАЗА: " + OrbitalFlightSimulation.phaseLabel(data.phase()), 0xFF8CE9D4);
        lineY = panelLine(graphics, x, lineY,
                data.shipPosition() == null ? "ТЕЛЕМЕТРИЯ: НЕТ" : "ТЕЛЕМЕТРИЯ: ONLINE",
                data.shipPosition() == null ? 0xFFFFB45C : 0xFF8CE9D4);
        if (data.shipPosition() != null && data.shipPosition().isFinite()) {
            if (data.phase() == OrbitalFlightSimulation.Phase.TRANSFER) {
                lineY = panelLine(graphics, x, lineY, "АТМОСФЕРА: VACUUM", 0xFF8CE9D4);
                lineY = panelLine(graphics, x, lineY, "ДАВЛЕНИЕ 0.000 kPa", 0xFF8CE9D4);
            } else {
                String environmentBody = data.phase() == OrbitalFlightSimulation.Phase.DESCENT
                        ? data.targetBodyId() : data.currentBodyId();
                CelestialSystem.Position bodyCentre =
                        CelestialSystem.positionAt(environmentBody, data.gameTime());
                double altitude = Math.max(0.0D,
                        data.shipPosition().distance(bodyCentre)
                                - OrbitalPhysicsSimulation.referenceRadius(environmentBody));
                CelestialEnvironmentSimulation.Conditions environment =
                        CelestialEnvironmentSimulation.conditionsAt(environmentBody, altitude);
                lineY = panelLine(graphics, x, lineY,
                        String.format(Locale.ROOT, "ВЫСОТА %.0f м", altitude), 0xFFB7D2DC);
                lineY = panelLine(graphics, x, lineY,
                        "АТМОСФЕРА: " + environment.atmosphere(), 0xFFB7D2DC);
                lineY = panelLine(graphics, x, lineY,
                        String.format(Locale.ROOT, "ДАВЛЕНИЕ %.3f kPa", environment.pressureKpa()),
                        environment.pressureKpa() < 0.01D ? 0xFF8CE9D4 : 0xFFFFC36B);
            }
        }

        OrbitalNavigationSimulation.TransferPlan transfer =
                OrbitalNavigationSimulation.planTransfer(data.currentBodyId(), data.targetBodyId(), data.gameTime());
        if (transfer.valid() && !data.currentBodyId().equals(data.targetBodyId())) {
            lineY = panelLine(graphics, x, lineY,
                    "ОКНО: " + (transfer.windowOpen() ? "ОТКРЫТО" : formatTicks(transfer.waitTicks())),
                    transfer.windowOpen() ? 0xFF8CE9D4 : 0xFFFFC36B);
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "ПЕРЕЛЁТ Δv %.1f", transfer.totalDeltaV()), 0xFFB7D2DC);
        }

        OrbitalMechanicsSimulation.OrbitElements orbit = data.orbitElements();
        if (orbit != null && orbit.isFinite()) {
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "ПЕРИЦЕНТР %.1f", orbit.periapsis()), 0xFFB7D2DC);
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "АПОЦЕНТР %.1f", orbit.apoapsis()), 0xFFB7D2DC);
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "ЭКСЦЕНТРИСИТЕТ %.3f", orbit.eccentricity()), 0xFFB7D2DC);
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "НАКЛОН %.1f°", orbit.inclinationDegrees()), 0xFFB7D2DC);
        } else {
            lineY = panelLine(graphics, x, lineY, "ОРБИТА: НЕТ РЕШЕНИЯ", 0xFFFFB45C);
        }

        lineY += 5;
        lineY = panelLine(graphics, x, lineY,
                "УЗЛЫ МАНЁВРОВ " + data.maneuverPlans().size() + "/8", 0xFFFFC36B);
        if (data.maneuverPlans().isEmpty()) {
            lineY = panelLine(graphics, x, lineY, "Нажми + УЗЕЛ", 0xFF9BB2BC);
        } else {
            for (AvionicsModuleBlockEntity.ManeuverNodeSnapshot plan : data.maneuverPlans()) {
                if (lineY > y + panelHeight - 46) break;
                String status = plan.id() == data.activeManeuverId() ? "АКТИВЕН"
                        : plan.queued() ? "ОЧЕРЕДЬ" : "ЧЕРНОВИК";
                String node = plan.node() == 0 ? "AN" : "DN";
                double magnitude = Math.sqrt(plan.progradeDeltaV() * plan.progradeDeltaV()
                        + plan.normalDeltaV() * plan.normalDeltaV()
                        + plan.radialDeltaV() * plan.radialDeltaV());
                int color = plan.id() == data.selectedManeuverId() ? 0xFFFFC36B
                        : plan.queued() ? 0xFF8CE9D4 : 0xFFB7D2DC;
                lineY = panelLine(graphics, x, lineY,
                        String.format(Locale.ROOT, "%s %s  Δv %.1f", node, status, magnitude), color);
            }
        }
        AvionicsModuleBlockEntity.ManeuverNodeSnapshot selected = data.maneuverPlans().stream()
                .filter(plan -> plan.id() == data.selectedManeuverId()).findFirst().orElse(null);
        if (selected != null && lineY < y + panelHeight - 34) {
            lineY += 4;
            lineY = panelLine(graphics, x, lineY, "ВЫБРАННЫЙ УЗЕЛ #" + selected.id(), 0xFFFFC36B);
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "PROGRADE %+.1f", selected.progradeDeltaV()), 0xFF8CE9D4);
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "NORMAL %+.1f", selected.normalDeltaV()), 0xFFB79BFF);
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "RADIAL %+.1f", selected.radialDeltaV()), 0xFF8BC8FF);
            if (selected.queued()) lineY = panelLine(graphics, x, lineY, "УЗЕЛ В ОЧЕРЕДИ", 0xFF8CE9D4);
        }
        if (data.maneuverBurnActive()) {
            lineY = panelLine(graphics, x, lineY,
                    String.format(Locale.ROOT, "СОВМЕЩЕНИЕ %.0f%%", data.maneuverBurnAlignment() * 100.0D),
                    data.maneuverBurnAlignment() >= 0.75D ? 0xFF8CE9D4 : 0xFFFFB45C);
            lineY = panelLine(graphics, x, lineY, "ИМПУЛЬС: ВЫПОЛНЯЕТСЯ", 0xFFFFC36B);
        } else if (data.maneuverPlanned()) {
            lineY = panelLine(graphics, x, lineY,
                    "ЗАПУСК ЧЕРЕЗ " + formatTicks(Math.max(0L, data.maneuverBurnTick() - data.gameTime())),
                    0xFFFFC36B);
        }
    }

    private int panelLine(GuiGraphics graphics, int x, int y, String value, int color) {
        graphics.drawString(font, value, x, y, color, false);
        return y + 12;
    }

    private void drawDiamond(GuiGraphics graphics, float x, float y, int radius, int color) {
        drawLine(graphics, x, y - radius, x + radius, y, color, 2);
        drawLine(graphics, x + radius, y, x, y + radius, color, 2);
        drawLine(graphics, x, y + radius, x - radius, y, color, 2);
        drawLine(graphics, x - radius, y, x, y - radius, color, 2);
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

    private static void drawCircle(GuiGraphics graphics, float cx, float cy, float r,
                                   int color, int segments, int thickness) {
        float[] previous = null;
        for (int i = 0; i <= segments; i++) {
            double angle = Math.PI * 2.0D * i / segments;
            float[] point = {cx + (float) Math.cos(angle) * r, cy + (float) Math.sin(angle) * r};
            if (previous != null) drawLine(graphics, previous[0], previous[1],
                    point[0], point[1], color, thickness);
            previous = point;
        }
    }

    private static void drawClippedLine(GuiGraphics graphics, float[] a, float[] b,
                                        int left, int top, int right, int bottom,
                                        int color, int thickness) {
        if (a[0] < left - 400 || a[0] > right + 400 || a[1] < top - 400 || a[1] > bottom + 400
                || b[0] < left - 400 || b[0] > right + 400 || b[1] < top - 400 || b[1] > bottom + 400) return;
        drawLine(graphics, a[0], a[1], b[0], b[1], color, thickness);
    }

    private static void drawLine(GuiGraphics graphics, float x0, float y0, float x1, float y1,
                                 int color, int thickness) {
        double dx = x1 - x0, dy = y1 - y0;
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
        if ((button != 0 && button != 1) || !viewport().contains(mouseX, mouseY)) return false;
        // Both mouse buttons pan the map. A short left click selects a celestial
        // body on release; moving the pointer turns that click into a drag.
        dragging = true;
        dragMoved = false;
        dragButton = button;
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        pressMouseX = mouseX;
        pressMouseY = mouseY;
        return true;
    }

    private void selectBodyAt(double mouseX, double mouseY) {
        if (data == null || minecraft == null || minecraft.level == null) return;
        MapViewport map = viewport();
        CelestialSystem.Body nearest = null;
        double bestDistance = 15.0D * 15.0D;
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            CelestialSystem.Position position = CelestialSystem.positionAt(body.id(), data.gameTime());
            float[] point = project(position, map);
            double dx = point[0] - mouseX, dy = point[1] - mouseY;
            double distance = dx * dx + dy * dy;
            if (distance < bestDistance) {
                bestDistance = distance;
                nearest = body;
            }
        }
        if (nearest != null) {
            CockpitMapPayload.sendAction(13, CelestialSystem.BODIES.indexOf(nearest));
        }
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button,
                                double dragX, double dragY) {
        if (!dragging || button != dragButton) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        double dx = mouseX - lastMouseX;
        double dy = mouseY - lastMouseY;
        if (Math.abs(mouseX - pressMouseX) + Math.abs(mouseY - pressMouseY) > 4.0D) {
            dragMoved = true;
        }
        if (dragButton == 1) {
            viewYawDegrees = (viewYawDegrees + dx * 0.35D) % 360.0D;
            viewPitchDegrees = Math.max(0.0D, Math.min(70.0D, viewPitchDegrees + dy * 0.25D));
        } else {
            MapViewport map = viewport();
            double worldPerPixel = worldPerPixel(map);
            double yaw = Math.toRadians(viewYawDegrees);
            double pitch = Math.toRadians(viewPitchDegrees);
            double rightX = Math.cos(yaw);
            double rightZ = Math.sin(yaw);
            double downX = -Math.sin(yaw) * Math.cos(pitch);
            double downY = Math.sin(pitch);
            double downZ = Math.cos(yaw) * Math.cos(pitch);
            // Horizontal drag shifts the camera opposite screen-right;
            // vertical drag follows screen-down in the tilted camera plane.
            viewCenterX += (-rightX * dx + downX * dy) * worldPerPixel;
            viewCenterY += downY * dy * worldPerPixel;
            viewCenterZ += (-rightZ * dx + downZ * dy) * worldPerPixel;
        }
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (!dragging || button != dragButton) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        boolean select = button == 0 && !dragMoved;
        dragging = false;
        dragButton = -1;
        if (select && viewport().contains(mouseX, mouseY)) selectBodyAt(mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0.0D || !viewport().contains(mouseX, mouseY)) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        zoomAt(mouseX, mouseY, scrollY);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_M || keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_HOME) { fitSolarSystem(); return true; }
        if (keyCode == GLFW.GLFW_KEY_F) { focusShip(); return true; }
        if (keyCode == GLFW.GLFW_KEY_A) { viewYawDegrees = (viewYawDegrees - 5.0D) % 360.0D; return true; }
        if (keyCode == GLFW.GLFW_KEY_D) { viewYawDegrees = (viewYawDegrees + 5.0D) % 360.0D; return true; }
        if (keyCode == GLFW.GLFW_KEY_W) { viewPitchDegrees = Math.min(70.0D, viewPitchDegrees + 3.0D); return true; }
        if (keyCode == GLFW.GLFW_KEY_S) { viewPitchDegrees = Math.max(0.0D, viewPitchDegrees - 3.0D); return true; }
        if (keyCode == GLFW.GLFW_KEY_N) { CockpitMapPayload.sendAction(14, 1); return true; }
        if (keyCode == GLFW.GLFW_KEY_Q) { CockpitMapPayload.sendAction(18, 1); return true; }
        if (keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            CockpitMapPayload.sendAction(17, 1);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT) { CockpitMapPayload.sendAction(15, -1); return true; }
        if (keyCode == GLFW.GLFW_KEY_RIGHT) { CockpitMapPayload.sendAction(16, 1); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(null);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
