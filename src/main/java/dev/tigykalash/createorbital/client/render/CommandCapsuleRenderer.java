package dev.tigykalash.createorbital.client.render;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.CommandCapsuleBlock;
import dev.tigykalash.createorbital.block.entity.CommandCapsuleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws the complete 3x3x3 Blockbench mesh from the central capsule controller.
 * The 26 helper blocks remain responsible for placement and collision only.
 */
public final class CommandCapsuleRenderer implements BlockEntityRenderer<CommandCapsuleBlockEntity> {
    private static final ResourceLocation MODEL_LOCATION =
            ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "geometry/command_capsule.json");
    private static final ResourceLocation SHELL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "textures/entity/command_capsule_shell.png");
    private static final ResourceLocation INTERIOR_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "textures/entity/command_capsule_interior.png");
    private static final ResourceLocation SHELL_EMISSIVE =
            ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "textures/entity/command_capsule_shell_emissive.png");
    private static final ResourceLocation INTERIOR_EMISSIVE =
            ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "textures/entity/command_capsule_interior_emissive.png");

    private static volatile CapsuleModel cachedModel;
    private static volatile boolean modelLoadFailed;
    private static volatile boolean instrumentRenderWarningLogged;
    private static final Map<CommandCapsuleBlockEntity, InstrumentAnimation> INSTRUMENT_ANIMATION = new WeakHashMap<>();

    public CommandCapsuleRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(CommandCapsuleBlockEntity blockEntity, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        CapsuleModel model = getModel();
        if (model == null) return;

        Direction facing = blockEntity.getBlockState().getValue(CommandCapsuleBlock.FACING);
        float yaw = switch (facing) {
            case EAST -> -90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            default -> 0.0F;
        };

        poseStack.pushPose();
        // The controller occupies the bottom-centre cell of the 3x3x3 model.
        poseStack.translate(-1.0D, 0.0D, -1.0D);
        poseStack.translate(1.5D, 1.5D, 1.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.translate(-1.5D, -1.5D, -1.5D);
        poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);

        for (Element element : model.elements()) {
            if (blockEntity.isHatchOpen() && (element.name().equals("Aft pressure wall")
                    || element.name().equals("Aft inner equipment bulkhead")
                    || element.name().equals("Aft hatch outer frame"))) continue;
            poseStack.pushPose();
            if (blockEntity.isHatchOpen() && (element.name().equals("Aft hatch inset") || element.name().equals("Aft hatch handle"))) {
                poseStack.translate(24.0D, 29.0D, 47.0D);
                poseStack.mulPose(Axis.XP.rotationDegrees(-115.0F));
                poseStack.translate(-24.0D, -29.0D, -47.0D);
            }
            double[] pivot = element.origin();
            poseStack.translate(pivot[0], pivot[1], pivot[2]);
            poseStack.mulPose(Axis.ZP.rotationDegrees((float) element.rotation()[2]));
            poseStack.mulPose(Axis.YP.rotationDegrees((float) element.rotation()[1]));
            poseStack.mulPose(Axis.XP.rotationDegrees((float) element.rotation()[0]));
            poseStack.translate(-pivot[0], -pivot[1], -pivot[2]);

            for (Face face : element.faces()) {
                ResourceLocation texture = face.texture() == 0 ? SHELL_TEXTURE
                        : face.texture() == 1 ? INTERIOR_TEXTURE : null;
                if (texture == null) continue;
                VertexConsumer consumer = buffers.getBuffer(RenderType.entityTranslucent(texture));
                emitFace(consumer, poseStack.last(), element.from(), element.to(), face,
                        packedLight, packedOverlay);

                // The emissive atlases share the same UV layout as their diffuse partners.
                ResourceLocation emissive = face.texture() == 0 ? SHELL_EMISSIVE : INTERIOR_EMISSIVE;
                VertexConsumer glow = buffers.getBuffer(RenderType.eyes(emissive));
                emitFace(glow, poseStack.last(), element.from(), element.to(), face, 0x00F000F0, packedOverlay);
            }
            poseStack.popPose();
        }

        // Restore the cockpit instruments using text-only rendering first.
        // The previous experimental pass submitted custom line render types
        // from the BER; this safe pass uses the normal Font buffer path only.
        try {
            renderStableInstrumentReadouts(blockEntity, poseStack, buffers, packedLight);
        } catch (RuntimeException exception) {
            if (!instrumentRenderWarningLogged) {
                instrumentRenderWarningLogged = true;
                CreateOrbital.LOGGER.warn("Unable to draw command capsule instrument readouts; keeping the cabin mesh active.", exception);
            }
        }
        poseStack.popPose();
    }

    /**
     * Crash-safe first restoration pass for the cockpit sensors.
     * It deliberately avoids RenderType.lines() and custom vertex formats.
     */
    /**
     * Graphic cockpit pass built only from the vanilla font renderer.
     * It avoids custom line RenderTypes so the cockpit cannot reintroduce the
     * previous BER line-buffer crash. ASCII raster pages provide stable,
     * low-resolution artificial-horizon and system-instrument graphics.
     */
    private static void renderStableInstrumentReadouts(CommandCapsuleBlockEntity be,
                                                        PoseStack poseStack,
                                                        MultiBufferSource buffers,
                                                        int packedLight) {
        poseStack.pushPose();
        try {
            poseStack.translate(24.0D, 18.25D, 14.775D);
            poseStack.mulPose(Axis.XP.rotationDegrees(-22.5F));
            poseStack.translate(-24.0D, -18.25D, -14.775D);

            boolean linked = be.isTelemetryLinked();
            int cyan = 0xFF62E6E0;
            int white = 0xFFE4F7F4;
            int muted = 0xFF6A9997;
            int amber = 0xFFFFB45C;
            int green = 0xFF7CFF9B;
            int red = 0xFFFF6868;
            boolean blink = Minecraft.getInstance().level != null
                    && (Minecraft.getInstance().level.getGameTime() / 10L) % 2L == 0L;

            // LEFT MFD — flight data plus a live horizontal-speed bar.
            String[] leftRows = new String[]{
                    "+-- NAV / FLIGHT --+",
                    linked ? fmt("ALT  %8.0fm", be.getAltitude()) : "ALT  --------",
                    linked ? fmt("VSPD %+7.1fm/s", be.getVerticalSpeed()) : "VSPD -------",
                    linked ? fmt("HSPD  %7.1fm/s", be.getHorizontalSpeed()) : "HSPD -------",
                    linked ? fmt("HDG    %03.0f", normaliseHeading(be.getYaw())) : "HDG  ---",
                    linked && be.hasGroundTrack()
                            ? fmt("TRK    %03.0f", normaliseHeading(be.getGroundTrack())) : "TRK  ---",
                    linked ? makeBar(be.getHorizontalSpeed() / 500.0D, 12) : "[------------]",
                    "+-----------------+",
                    linked ? "NAV DATA VALID" : "NO TELEMETRY",
                    linked ? "PHYSICS LINK  OK" : "PHYSICS LINK OFF"
            };
            int[] leftColors = new int[]{cyan, white, white, white, white, white,
                    linked ? green : muted, muted,
                    linked ? green : amber, linked ? green : amber};
            drawDisplayText(poseStack, buffers, packedLight, 13.35F, 22.55F,
                    leftRows, leftColors, 0.057F);

            // CENTRE MFD — a continuously updated artificial horizon raster.
            // Pitch shifts the horizon, roll inclines it, and the amber @ marks
            // the craft-relative velocity direction.
            String[] horizon = buildHorizonPage(be);
            int[] horizonColors = new int[horizon.length];
            horizonColors[0] = cyan;
            for (int i = 1; i <= 7; i++) horizonColors[i] = white;
            horizonColors[8] = linked ? green : amber;
            horizonColors[9] = linked ? white : muted;
            drawDisplayText(poseStack, buffers, packedLight, 20.90F, 22.62F,
                    horizon, horizonColors, 0.050F);

            // RIGHT MFD — subsystem overview. Unknown subsystem values remain
            // explicitly offline/unavailable until their real adapters exist.
            String hatchStatus = be.isHatchOpen() ? "OPEN"
                    : be.isHatchInterlockActive()
                    ? "CHECK " + be.getHatchInterlockSeconds() + "s" : "SEALED";
            String hatchPrompt = be.isHatchOpen()
                    ? "CLICK SIDE PAD: CLOSE"
                    : be.isHatchInterlockActive() ? "CLICK AGAIN: CANCEL" : "CLICK SIDE PAD: OPEN";
            int hatchColor = be.isHatchOpen() ? red
                    : be.isHatchInterlockActive() ? amber : green;
            int oxygenColor = be.getOxygenReserve() <= 5.0D ? red
                    : be.getOxygenReserve() <= 20.0D ? amber : green;
            int pressureColor = be.getCabinPressure() <= 20.0D ? red
                    : be.getCabinPressure() <= 70.0D ? amber : green;
            int lifeSupportColor = be.getLifeSupportStatus() == 2 ? red
                    : be.getLifeSupportStatus() == 1 ? amber : green;
            String[] rightRows = new String[]{
                    "+-- VEHICLE SYS --+",
                    "AVIONICS " + (be.isAvionicsPowered() ? "[ ON ]" : "[ OFF ]"),
                    "O2 RES " + fmt("%5.1f%%", be.getOxygenReserve()),
                    "CABIN " + fmt("%5.1f kPa", be.getCabinPressure()),
                    fmt("CREW %02d FLOW %s", be.getLifeSupportOccupants(),
                            be.isOxygenFlowActive() ? "ON" : "OFF"),
                    "LIFE: " + be.getLifeSupportStatusLabel(),
                    "FUEL      [ -- ]",
                    "POWER     [ -- ]",
                    "AIRLOCK: " + hatchStatus,
                    hatchPrompt
            };
            int[] rightColors = new int[]{cyan,
                    be.isAvionicsPowered() ? green : amber,
                    oxygenColor, pressureColor,
                    be.isOxygenFlowActive() ? green : muted,
                    lifeSupportColor, muted, muted,
                    hatchColor, be.isHatchInterlockActive() && blink ? amber : cyan};
            drawDisplayText(poseStack, buffers, packedLight, 28.30F, 22.55F,
                    rightRows, rightColors, 0.055F);

            // SMALL RIGHT-HAND GAUGES — compact analogue-style scales. The
            // pointer moves with real telemetry; no link means no pointer.
            double altitudeFraction = linked ? clamp01(be.getAltitude() / 10000.0D) : -1.0D;
            double speedFraction = linked ? clamp01(be.getTotalSpeed() / 500.0D) : -1.0D;
            String[] altitudeGauge = new String[]{
                    "ALTITUDE",
                    makeGaugeBar(altitudeFraction, 9),
                    "0  5K 10K",
                    linked ? fmt("%.0fm", be.getAltitude()) : "---"
            };
            String[] speedGauge = new String[]{
                    "VELOCITY",
                    makeGaugeBar(speedFraction, 9),
                    "0 250 500",
                    linked ? fmt("%.1fm/s", be.getTotalSpeed()) : "---"
            };
            drawDisplayText(poseStack, buffers, packedLight, 35.52F, 22.45F,
                    altitudeGauge, new int[]{cyan, linked ? green : muted, muted, white}, 0.050F);
            drawDisplayText(poseStack, buffers, packedLight, 35.52F, 19.92F,
                    speedGauge, new int[]{cyan, linked ? green : muted, muted, white}, 0.050F);
        } finally {
            poseStack.popPose();
        }
    }

    private static String makeBar(double fraction, int length) {
        double value = clamp01(fraction);
        int filled = (int) Math.round(value * length);
        StringBuilder bar = new StringBuilder(length + 2).append('[');
        for (int i = 0; i < length; i++) bar.append(i < filled ? '#' : '.');
        return bar.append(']').toString();
    }

    private static String makeGaugeBar(double fraction, int length) {
        if (fraction < 0.0D) return "[" + "-".repeat(length) + "]";
        int pointer = (int) Math.round(clamp01(fraction) * (length - 1));
        StringBuilder bar = new StringBuilder(length + 2).append('[');
        for (int i = 0; i < length; i++) bar.append(i == pointer ? '^' : '-');
        return bar.append(']').toString();
    }

    private static String[] buildHorizonPage(CommandCapsuleBlockEntity be) {
        final int columns = 15;
        final int rows = 7;
        char[][] raster = new char[rows][columns];
        boolean linked = be.isTelemetryLinked();
        double pitch = linked ? Math.max(-60.0D, Math.min(60.0D, be.getPitch())) : 0.0D;
        double roll = linked ? be.getRoll() : 0.0D;
        double rollRadians = Math.toRadians(roll);
        double pitchOffset = pitch / 45.0D;
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                if (!linked) {
                    raster[row][column] = row == rows / 2 ? '-' : '.';
                    continue;
                }
                double x = (column - (columns - 1) / 2.0D) / 7.0D;
                double y = ((rows - 1) / 2.0D - row) / 3.0D;
                double distance = y * Math.cos(rollRadians)
                        - x * Math.sin(rollRadians) + pitchOffset * 0.48D;
                if (Math.abs(distance) < 0.12D) {
                    raster[row][column] = Math.abs(roll) < 8.0D ? '=' : (roll > 0.0D ? '/' : '\\');
                } else if (Math.abs(distance) < 0.34D
                        && (row == 1 || row == 5) && column >= 4 && column <= 10) {
                    raster[row][column] = '-';
                } else {
                    raster[row][column] = distance > 0.0D ? '.' : ':';
                }
            }
        }

        // Fixed aircraft reference stays centred while the artificial horizon moves.
        int centreRow = rows / 2;
        int centreColumn = columns / 2;
        raster[centreRow][centreColumn] = '+';
        raster[centreRow][centreColumn - 1] = '-';
        raster[centreRow][centreColumn + 1] = '-';

        if (linked) {
            double vx = be.getLocalVelocityX();
            double vy = be.getLocalVelocityY();
            double vz = be.getLocalVelocityZ();
            double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
            if (speed > 0.1D) {
                int markerColumn = centreColumn + (int) Math.round(
                        Math.max(-1.0D, Math.min(1.0D, vx / speed)) * 5.0D);
                int markerRow = centreRow - (int) Math.round(
                        Math.max(-1.0D, Math.min(1.0D, vy / speed)) * 2.0D);
                markerColumn = Math.max(0, Math.min(columns - 1, markerColumn));
                markerRow = Math.max(0, Math.min(rows - 1, markerRow));
                raster[markerRow][markerColumn] = '@';
            }
        }

        String[] page = new String[10];
        page[0] = "+--- NAV BALL ----+";
        for (int row = 0; row < rows; row++) {
            page[row + 1] = "|" + new String(raster[row]) + "|";
        }
        page[8] = linked ? "PITCH/ROLL ACTIVE" : "NO ATTITUDE DATA";
        page[9] = linked
                ? fmt("P%+04.1f R%+04.1f", be.getPitch(), be.getRoll())
                : "WAITING FOR LINK";
        return page;
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value)) return 0.0D;
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private static void renderInstrumentOverlays(CommandCapsuleBlockEntity be, PoseStack poseStack,
                                                  MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(24.0D, 18.25D, 14.775D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-22.5F));
        poseStack.translate(-24.0D, -18.25D, -14.775D);

        boolean linked = be.isTelemetryLinked();
        InstrumentAnimation animation = INSTRUMENT_ANIMATION.computeIfAbsent(be, InstrumentAnimation::new);
        animation.update(be);
        int cyan = 0xFF62E6E0;
        int white = 0xFFE4F7F4;
        int muted = 0xFF6A9997;
        int amber = 0xFFFFB45C;
        int status = linked ? 0xFF7CFF9B : amber;

        // Left MFD — navigation page. The compact text scale is sized to the
        // 6.75-unit glass so labels and live values remain inside the bezel.
        drawDisplayText(poseStack, buffers, packedLight, 13.45F, 20.95F,
                new String[]{
                        "NAV / ORBIT",
                        linked ? fmt("ALT %6.0fm", animation.altitude) : "ALT   ---",
                        linked ? fmt("VSPD %+6.1f", animation.verticalSpeed) : "VSPD  ---",
                        linked ? fmt("HSPD %6.1f", animation.horizontalSpeed) : "HSPD  ---",
                        linked ? fmt("HDG %03.0f", normaliseHeading(animation.yaw)) : "HDG  ---",
                        linked ? "LINK ONLINE" : "LINK NO DATA"
                }, new int[]{cyan, white, white, white, white, status}, 0.095F);

        // Centre display — heading readout plus a moving pitch ladder.
        // The ladder rotates with roll and shifts with pitch to form a compact
        // artificial horizon without inventing a vehicle attitude when unlinked.
        if (linked) {
            drawDisplayText(poseStack, buffers, packedLight, 21.05F, 20.95F,
                    new String[]{
                            "NAVBALL",
                            fmt("HDG %03.0f", normaliseHeading(animation.yaw)),
                            fmt("P%+03.0f R%+03.0f", animation.pitch, animation.roll)
                    }, new int[]{cyan, white, white}, 0.08F);
            drawNavBall(poseStack, buffers, animation);
        } else {
            drawDisplayText(poseStack, buffers, packedLight, 21.05F, 20.95F,
                    new String[]{"ATTITUDE", "NO DATA", "LINK OFF"},
                    new int[]{cyan, amber, muted}, 0.11F);
        }

        // Right MFD — subsystem page. Values stay unavailable until a real
        // Create/FE/engine adapter exists; never display invented fuel data.
        drawDisplayText(poseStack, buffers, packedLight, 28.45F, 20.95F,
                new String[]{
                        "VEHICLE SYS",
                        "FUEL   --",
                        "POWER  --",
                        "ENGINE --",
                        "STAGE  --"
                }, new int[]{cyan, muted, muted, muted, muted}, 0.095F);

        // Two compact analogue instruments. Their scales are explicit and
        // the digital readout retains the full value even when the needle
        // reaches the end stop.
        drawDisplayText(poseStack, buffers, packedLight, 35.55F, 20.78F,
                new String[]{"ALT 10K"},
                new int[]{cyan}, 0.075F);
        drawDisplayText(poseStack, buffers, packedLight, 35.55F, 18.82F,
                new String[]{linked ? fmt("%.0fm", animation.altitude) : "NO DATA"},
                new int[]{white}, 0.075F);
        drawAnalogGauge(poseStack, buffers, 37.00F, 19.55F, 0.48F,
                linked ? clamp01(animation.altitude / 10000.0D) : 0.0D, linked, cyan, amber);

        drawDisplayText(poseStack, buffers, packedLight, 35.55F, 18.35F,
                new String[]{"SPD 500"},
                new int[]{cyan}, 0.075F);
        drawDisplayText(poseStack, buffers, packedLight, 35.55F, 16.55F,
                new String[]{linked ? fmt("%.0fm/s", animation.totalSpeed) : "NO DATA"},
                new int[]{white}, 0.075F);
        drawAnalogGauge(poseStack, buffers, 37.00F, 17.28F, 0.48F,
                linked ? clamp01(animation.totalSpeed / 500.0D) : 0.0D, linked, cyan, amber);

        poseStack.popPose();
    }

    private static void drawNavBall(PoseStack poseStack, MultiBufferSource buffers,
                                    InstrumentAnimation animation) {
        final float centerX = 24.0F;
        final float centerY = 17.18F;
        final float z = 19.245F;
        final float radius = 1.04F;
        final int cyan = 0xFF62E6E0;
        final int pale = 0xFFB9DCD9;
        final int dim = 0xFF467A78;
        final int amber = 0xFFFFB45C;

        drawCircle(poseStack, buffers, centerX, centerY, z, radius, cyan, 48);
        drawLine(poseStack, buffers, centerX - radius, centerY, centerX + radius, centerY, z, dim);
        drawLine(poseStack, buffers, centerX, centerY - radius, centerX, centerY + radius, z, dim);

        float pitchShift = (float) Math.max(-0.58D, Math.min(0.58D, animation.pitch * 0.025D));
        poseStack.pushPose();
        poseStack.translate(centerX, centerY, z + 0.001F);
        poseStack.mulPose(Axis.ZP.rotationDegrees((float) -animation.roll));
        poseStack.translate(0.0D, pitchShift, 0.0D);

        for (int degrees = -30; degrees <= 30; degrees += 10) {
            float y = -degrees * 0.027F;
            if (degrees == 0) {
                drawLine(poseStack, buffers, -0.74F, y, 0.74F, y, 0.0F, pale);
            } else {
                float halfWidth = (float) Math.sqrt(Math.max(0.0F,
                        radius * radius - y * y)) * 0.62F;
                drawLine(poseStack, buffers, -halfWidth, y, -halfWidth + 0.20F, y, 0.0F, dim);
                drawLine(poseStack, buffers, halfWidth - 0.20F, y, halfWidth, y, 0.0F, dim);
                drawLine(poseStack, buffers, 0.0F, y, 0.13F, y, 0.0F, pale);
            }
        }
        poseStack.popPose();

        drawLine(poseStack, buffers, centerX - 0.30F, centerY, centerX - 0.09F, centerY, z + 0.003F, cyan);
        drawLine(poseStack, buffers, centerX + 0.09F, centerY, centerX + 0.30F, centerY, z + 0.003F, cyan);
        drawLine(poseStack, buffers, centerX - 0.09F, centerY, centerX, centerY - 0.09F, z + 0.003F, cyan);
        drawLine(poseStack, buffers, centerX, centerY - 0.09F, centerX + 0.09F, centerY, z + 0.003F, cyan);

        double speed = Math.sqrt(animation.localVelocityX * animation.localVelocityX
                + animation.localVelocityY * animation.localVelocityY
                + animation.localVelocityZ * animation.localVelocityZ);
        if (speed > 0.05D) {
            float markerX = (float) (Math.max(-1.0D, Math.min(1.0D, animation.localVelocityX / speed)) * 0.76D);
            float markerY = (float) (-Math.max(-1.0D, Math.min(1.0D, animation.localVelocityY / speed)) * 0.76D);
            float mx = centerX + markerX;
            float my = centerY + markerY;
            drawLine(poseStack, buffers, centerX, centerY, mx, my, z + 0.005F, amber);
            drawCircle(poseStack, buffers, mx, my, z + 0.006F, 0.075F, amber, 16);
            drawLine(poseStack, buffers, mx - 0.11F, my, mx + 0.11F, my, z + 0.007F, amber);
            drawLine(poseStack, buffers, mx, my - 0.11F, mx, my + 0.11F, z + 0.007F, amber);
        }
    }

    private static void drawAnalogGauge(PoseStack poseStack, MultiBufferSource buffers,
                                        float cx, float cy, float radius, double fraction,
                                        boolean linked, int ringColor, int needleColor) {
        final float z = 19.247F;
        final int tickColor = 0xFF6A9997;
        if (!linked) {
            drawCircle(poseStack, buffers, cx, cy, z, radius, tickColor, 28);
            drawLine(poseStack, buffers, cx - 0.11F, cy - 0.11F,
                    cx + 0.11F, cy + 0.11F, z + 0.002F, tickColor);
            return;
        }

        drawCircle(poseStack, buffers, cx, cy, z, radius, ringColor, 32);
        for (int tick = 0; tick <= 10; tick++) {
            double angle = Math.toRadians(-135.0D + tick * 27.0D);
            float outer = radius - 0.015F;
            float inner = radius - (tick % 5 == 0 ? 0.13F : 0.075F);
            float x1 = cx + (float) Math.cos(angle) * inner;
            float y1 = cy + (float) Math.sin(angle) * inner;
            float x2 = cx + (float) Math.cos(angle) * outer;
            float y2 = cy + (float) Math.sin(angle) * outer;
            drawLine(poseStack, buffers, x1, y1, x2, y2, z + 0.001F, tickColor);
        }

        double needleAngle = Math.toRadians(-135.0D + clamp01(fraction) * 270.0D);
        float nx = cx + (float) Math.cos(needleAngle) * (radius - 0.16F);
        float ny = cy + (float) Math.sin(needleAngle) * (radius - 0.16F);
        drawLine(poseStack, buffers, cx, cy, nx, ny, z + 0.004F, needleColor);
        drawCircle(poseStack, buffers, cx, cy, z + 0.005F, 0.045F, needleColor, 12);
    }

    private static void drawCircle(PoseStack poseStack, MultiBufferSource buffers,
                                   float cx, float cy, float z, float radius, int color, int segments) {
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2.0D * i / segments;
            double a1 = Math.PI * 2.0D * (i + 1) / segments;
            float x0 = cx + (float) Math.cos(a0) * radius;
            float y0 = cy + (float) Math.sin(a0) * radius;
            float x1 = cx + (float) Math.cos(a1) * radius;
            float y1 = cy + (float) Math.sin(a1) * radius;
            drawLine(poseStack, buffers, x0, y0, x1, y1, z, color);
        }
    }

    private static void drawLine(PoseStack poseStack, MultiBufferSource buffers,
                                 float x0, float y0, float x1, float y1, float z, int argb) {
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack.Pose pose = poseStack.last();
        int red = (argb >> 16) & 0xFF;
        int green = (argb >> 8) & 0xFF;
        int blue = argb & 0xFF;
        int alpha = (argb >>> 24) & 0xFF;
        lines.addVertex(pose, x0, y0, z).setColor(red, green, blue, alpha)
                .setNormal(pose, 0.0F, 0.0F, -1.0F);
        lines.addVertex(pose, x1, y1, z).setColor(red, green, blue, alpha)
                .setNormal(pose, 0.0F, 0.0F, -1.0F);
    }

    private static String fmt(String pattern, double... values) {
        return String.format(java.util.Locale.ROOT, pattern, values);
    }

    private static double normaliseHeading(double heading) {
        double result = heading % 360.0D;
        return result < 0.0D ? result + 360.0D : result;
    }

    private static void drawDisplayText(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                                        float x, float topY, String[] rows, int[] colors, float scale) {
        poseStack.pushPose();
        try {
            // A slight forward offset avoids z-fighting with the screen glass.
            poseStack.translate(x, topY, 19.235D);
            poseStack.scale(scale, -scale, scale);
            net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
            for (int i = 0; i < rows.length; i++) {
                font.drawInBatch(rows[i], 0.0F, i * 10.0F, colors[i],
                        false, poseStack.last().pose(), buffers,
                        net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, 0x00F000F0);
            }
        } finally {
            poseStack.popPose();
        }
    }

    @Override
    public AABB getRenderBoundingBox(CommandCapsuleBlockEntity blockEntity) {
        // A normal block-sized AABB would clip the model's other 26 cells.
        return new AABB(blockEntity.getBlockPos()).inflate(1.0D).expandTowards(0.0D, 1.0D, 0.0D);
    }

    @Override
    public boolean shouldRenderOffScreen(CommandCapsuleBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    private static CapsuleModel getModel() {
        CapsuleModel result = cachedModel;
        if (result != null || modelLoadFailed) return result;
        synchronized (CommandCapsuleRenderer.class) {
            if (cachedModel != null || modelLoadFailed) return cachedModel;
            try {
                Optional<Resource> optional = Minecraft.getInstance().getResourceManager().getResource(MODEL_LOCATION);
                if (optional.isEmpty()) {
                    throw new IOException("Missing capsule geometry resource: " + MODEL_LOCATION);
                }
                try (InputStreamReader reader = new InputStreamReader(optional.get().open(), StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    JsonArray sourceElements = root.getAsJsonArray("elements");
                    List<Element> elements = new ArrayList<>(sourceElements.size());
                    for (JsonElement sourceElement : sourceElements) {
                        JsonObject source = sourceElement.getAsJsonObject();
                        double[] from = readVector(source.getAsJsonArray("from"), new double[]{0, 0, 0});
                        double[] to = readVector(source.getAsJsonArray("to"), new double[]{0, 0, 0});
                        double[] origin = readVector(source.getAsJsonArray("origin"), new double[]{24, 24, 24});
                        double[] rotation = readVector(source.getAsJsonArray("rotation"), new double[]{0, 0, 0});
                        List<Face> faces = new ArrayList<>(6);
                        JsonObject sourceFaces = source.getAsJsonObject("faces");
                        for (String direction : List.of("north", "south", "east", "west", "up", "down")) {
                            if (!sourceFaces.has(direction)) continue;
                            JsonObject sourceFace = sourceFaces.getAsJsonObject(direction);
                            if (!sourceFace.has("texture") || sourceFace.get("texture").isJsonNull()) continue;
                            JsonArray uv = sourceFace.getAsJsonArray("uv");
                            if (uv == null || uv.size() < 4) continue;
                            faces.add(new Face(direction,
                                    uv.get(0).getAsDouble(), uv.get(1).getAsDouble(),
                                    uv.get(2).getAsDouble(), uv.get(3).getAsDouble(),
                                    sourceFace.get("texture").getAsInt(),
                                    sourceFace.has("rotation") ? sourceFace.get("rotation").getAsInt() : 0));
                        }
                        elements.add(new Element(source.has("name") ? source.get("name").getAsString() : "", from, to, origin, rotation, faces));
                    }
                    cachedModel = new CapsuleModel(elements);
                }
            } catch (Exception exception) {
                modelLoadFailed = true;
                CreateOrbital.LOGGER.error("Unable to load the Orbital command capsule Blockbench mesh.", exception);
            }
            return cachedModel;
        }
    }

    private static double[] readVector(JsonArray array, double[] fallback) {
        if (array == null || array.size() < 3) return fallback;
        return new double[]{
                array.get(0).getAsDouble(),
                array.get(1).getAsDouble(),
                array.get(2).getAsDouble()
        };
    }

    private static void emitFace(VertexConsumer consumer, PoseStack.Pose pose,
                                 double[] from, double[] to, Face face,
                                 int packedLight, int packedOverlay) {
        double x0 = from[0], y0 = from[1], z0 = from[2];
        double x1 = to[0], y1 = to[1], z1 = to[2];
        double[][] vertices;
        float nx = 0, ny = 0, nz = 0;
        switch (face.direction()) {
            case "north" -> {
                vertices = new double[][]{{x0,y0,z0},{x0,y1,z0},{x1,y1,z0},{x1,y0,z0}};
                nz = -1;
            }
            case "south" -> {
                vertices = new double[][]{{x1,y0,z1},{x1,y1,z1},{x0,y1,z1},{x0,y0,z1}};
                nz = 1;
            }
            case "east" -> {
                vertices = new double[][]{{x1,y0,z0},{x1,y1,z0},{x1,y1,z1},{x1,y0,z1}};
                nx = 1;
            }
            case "west" -> {
                vertices = new double[][]{{x0,y0,z1},{x0,y1,z1},{x0,y1,z0},{x0,y0,z0}};
                nx = -1;
            }
            case "up" -> {
                vertices = new double[][]{{x0,y1,z0},{x0,y1,z1},{x1,y1,z1},{x1,y1,z0}};
                ny = 1;
            }
            case "down" -> {
                vertices = new double[][]{{x0,y0,z1},{x0,y0,z0},{x1,y0,z0},{x1,y0,z1}};
                ny = -1;
            }
            default -> { return; }
        }

        // This model declares a 16x16 UV coordinate space for each texture.
        float u0 = (float) (face.u0() / 16.0D);
        float v0 = (float) (face.v0() / 16.0D);
        float u1 = (float) (face.u1() / 16.0D);
        float v1 = (float) (face.v1() / 16.0D);
        float[][] uv = new float[][]{{u0,v1},{u0,v0},{u1,v0},{u1,v1}};
        int turns = Math.floorMod(face.rotation() / 90, 4);
        for (int i = 0; i < turns; i++) {
            float[] first = uv[0];
            uv[0] = uv[1];
            uv[1] = uv[2];
            uv[2] = uv[3];
            uv[3] = first;
        }

        for (int i = 0; i < 4; i++) {
            double[] vertex = vertices[i];
            consumer.addVertex(pose, (float) vertex[0], (float) vertex[1], (float) vertex[2])
                    .setColor(255, 255, 255, 255)
                    .setUv(uv[i][0], uv[i][1])
                    .setOverlay(packedOverlay)
                    .setLight(packedLight)
                    .setNormal(pose, nx, ny, nz);
        }
    }

    private static final class InstrumentAnimation {
        private double altitude;
        private double verticalSpeed;
        private double horizontalSpeed;
        private double totalSpeed;
        private double pitch;
        private double yaw;
        private double roll;
        private double localVelocityX;
        private double localVelocityY;
        private double localVelocityZ;

        private InstrumentAnimation(CommandCapsuleBlockEntity be) {
            altitude = be.getAltitude();
            verticalSpeed = be.getVerticalSpeed();
            horizontalSpeed = be.getHorizontalSpeed();
            totalSpeed = be.getTotalSpeed();
            pitch = be.getPitch();
            yaw = be.getYaw();
            roll = be.getRoll();
            localVelocityX = be.getLocalVelocityX();
            localVelocityY = be.getLocalVelocityY();
            localVelocityZ = be.getLocalVelocityZ();
        }

        private void update(CommandCapsuleBlockEntity be) {
            double factor = 0.22D;
            altitude = approach(altitude, be.getAltitude(), factor);
            verticalSpeed = approach(verticalSpeed, be.getVerticalSpeed(), factor);
            horizontalSpeed = approach(horizontalSpeed, be.getHorizontalSpeed(), factor);
            totalSpeed = approach(totalSpeed, be.getTotalSpeed(), factor);
            pitch = approach(pitch, be.getPitch(), factor);
            yaw = approachAngle(yaw, be.getYaw(), factor);
            roll = approachAngle(roll, be.getRoll(), factor);
            localVelocityX = approach(localVelocityX, be.getLocalVelocityX(), factor);
            localVelocityY = approach(localVelocityY, be.getLocalVelocityY(), factor);
            localVelocityZ = approach(localVelocityZ, be.getLocalVelocityZ(), factor);
        }

        private static double approach(double current, double target, double factor) {
            return current + (target - current) * factor;
        }

        private static double approachAngle(double current, double target, double factor) {
            double delta = (target - current) % 360.0D;
            if (delta > 180.0D) delta -= 360.0D;
            if (delta < -180.0D) delta += 360.0D;
            return current + delta * factor;
        }
    }

    private record CapsuleModel(List<Element> elements) { }
    private record Element(String name, double[] from, double[] to, double[] origin, double[] rotation, List<Face> faces) { }
    private record Face(String direction, double u0, double v0, double u1, double v1, int texture, int rotation) { }
}