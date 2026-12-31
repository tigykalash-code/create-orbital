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

        // The three displays are separate overlays on the actual Blockbench
        // instrument meshes. Values come from the server-synchronised BE snapshot.
        renderInstrumentOverlays(blockEntity, poseStack, buffers, packedLight);
        poseStack.popPose();
    }

    private static void renderInstrumentOverlays(CommandCapsuleBlockEntity be, PoseStack poseStack,
                                                  MultiBufferSource buffers, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(24.0D, 18.25D, 14.775D);
        poseStack.mulPose(Axis.XP.rotationDegrees(-22.5F));
        poseStack.translate(-24.0D, -18.25D, -14.775D);

        boolean linked = be.isTelemetryLinked();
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
                        linked ? fmt("ALT %6.0fm", be.getAltitude()) : "ALT   ---",
                        linked ? fmt("VSPD %+6.1f", be.getVerticalSpeed()) : "VSPD  ---",
                        linked ? fmt("HSPD %6.1f", be.getHorizontalSpeed()) : "HSPD  ---",
                        linked ? fmt("HDG %03.0f", normaliseHeading(be.getYaw())) : "HDG  ---",
                        linked ? "LINK ONLINE" : "LINK NO DATA"
                }, new int[]{cyan, white, white, white, white, status}, 0.095F);

        // Centre display — heading readout plus a moving pitch ladder.
        // The ladder rotates with roll and shifts with pitch to form a compact
        // artificial horizon without inventing a vehicle attitude when unlinked.
        if (linked) {
            drawDisplayText(poseStack, buffers, packedLight, 21.05F, 20.95F,
                    new String[]{
                            "ATTITUDE",
                            fmt("H%03.0f P%+03.0f", normaliseHeading(be.getYaw()), be.getPitch())
                    }, new int[]{cyan, white}, 0.11F);
            drawArtificialHorizon(poseStack, buffers, be);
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

        // Small right-hand gauge panel.
        drawDisplayText(poseStack, buffers, packedLight, 35.55F, 20.65F,
                new String[]{
                        "ALT",
                        linked ? fmt("%4.0f", be.getAltitude()) : "---",
                        "SPD",
                        linked ? fmt("%4.0f", be.getTotalSpeed()) : "---"
                }, new int[]{cyan, white, cyan, white}, 0.105F);

        poseStack.popPose();
    }

    private static void drawArtificialHorizon(PoseStack poseStack, MultiBufferSource buffers,
                                               CommandCapsuleBlockEntity be) {
        float pitchShift = (float) Math.max(-4.0D, Math.min(4.0D, be.getPitch() * 0.35D));
        float roll = (float) be.getRoll();
        net.minecraft.client.gui.Font font = Minecraft.getInstance().font;

        poseStack.pushPose();
        // The origin is the centre of the middle MFD glass. Rotating this group
        // makes the ladder bank with the capsule; pitch moves the ladder vertically.
        poseStack.translate(24.0D, 17.55D, 19.245D);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-roll));
        poseStack.scale(0.105F, -0.105F, 0.105F);

        drawCenteredScreenText(font, buffers, poseStack, "+20---", -14.0F - pitchShift, 0xFF6A9997);
        drawCenteredScreenText(font, buffers, poseStack, "+10---", -7.0F - pitchShift, 0xFF8AB9B5);
        drawCenteredScreenText(font, buffers, poseStack, "---+---", -pitchShift, 0xFF62E6E0);
        drawCenteredScreenText(font, buffers, poseStack, "-10---", 7.0F - pitchShift, 0xFF8AB9B5);
        drawCenteredScreenText(font, buffers, poseStack, "-20---", 14.0F - pitchShift, 0xFF6A9997);
        poseStack.popPose();
    }

    private static void drawCenteredScreenText(net.minecraft.client.gui.Font font, MultiBufferSource buffers,
                                               PoseStack poseStack, String text, float y, int color) {
        float x = -font.width(text) / 2.0F;
        font.drawInBatch(text, x, y, color, false, poseStack.last().pose(), buffers,
                net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, 0x00F000F0);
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
        // A slight forward offset avoids z-fighting with the screen glass.
        poseStack.translate(x, topY, 19.235D);
        poseStack.scale(scale, -scale, scale);
        net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
        for (int i = 0; i < rows.length; i++) {
            font.drawInBatch(rows[i], 0.0F, i * 10.0F, colors[i],
                    false, poseStack.last().pose(), buffers,
                    net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, 0x00F000F0);
        }
        poseStack.popPose();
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

    private record CapsuleModel(List<Element> elements) { }
    private record Element(String name, double[] from, double[] to, double[] origin, double[] rotation, List<Face> faces) { }
    private record Face(String direction, double u0, double v0, double u1, double v1, int texture, int rotation) { }
}