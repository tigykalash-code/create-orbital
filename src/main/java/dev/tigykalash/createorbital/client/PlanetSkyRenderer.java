package dev.tigykalash.createorbital.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tigykalash.createorbital.CreateOrbital;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.OverlayTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** First-pass Terra horizon renderer; flight telemetry will replace the temporary height source. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, value = Dist.CLIENT)
public final class PlanetSkyRenderer {
    private static final ResourceLocation TERRA_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "textures/environment/terra.png");

    // Artistic gameplay scale, deliberately separate from Terra's physical radius.
    private static final double TERRA_VISUAL_RADIUS_METERS = 120_000.0D;
    private static final double VANILLA_CLOUD_Y = 192.0D;
    private static final double REVEAL_DISTANCE_METERS = 320.0D;
    private static final double CAMERA_RENDER_DISTANCE = 320.0D;
    private static final int LATITUDE_SEGMENTS = 32;
    private static final int LONGITUDE_SEGMENTS = 64;

    private PlanetSkyRenderer() {
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null
                || minecraft.level.dimension() != Level.OVERWORLD) return;

        PoseStack poseStack = event.getPoseStack();
        if (poseStack == null) return;

        Camera camera = event.getCamera();
        double cameraY = camera.getPosition().y;
        BlockPos cameraBlock = BlockPos.containing(camera.getPosition());
        int groundY = minecraft.level.getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cameraBlock.getX(), cameraBlock.getZ());

        double altitudeAboveSurface = Math.max(0.0D, cameraY - groundY);
        double altitudeAboveClouds = cameraY - VANILLA_CLOUD_Y;
        double alpha = PlanetVisualMath.cloudRevealAlpha(altitudeAboveClouds, REVEAL_DISTANCE_METERS);
        if (alpha <= 0.001D) return;

        double apparentRadius = PlanetVisualMath.renderedRadius(
                CAMERA_RENDER_DISTANCE, TERRA_VISUAL_RADIUS_METERS, altitudeAboveSurface);
        if (!Double.isFinite(apparentRadius) || apparentRadius <= 0.0D) return;

        renderPlanet(minecraft, poseStack, camera, apparentRadius, alpha, minecraft.level.getDayTime());
    }

    private static void renderPlanet(Minecraft minecraft, PoseStack poseStack, Camera camera,
                                     double radius, double alpha, long gameTime) {
        Vector3f downInView = new Quaternionf(camera.rotation()).conjugate()
                .transform(new Vector3f(0.0F, -1.0F, 0.0F)).normalize();
        Vector3f reference = Math.abs(downInView.y) > 0.96F
                ? new Vector3f(1.0F, 0.0F, 0.0F)
                : new Vector3f(0.0F, 1.0F, 0.0F);
        Vector3f right = new Vector3f(reference).cross(downInView).normalize();
        Vector3f up = new Vector3f(downInView).cross(right).normalize();

        float rotation = (float) (gameTime * 0.00008D);
        float cos = (float) Math.cos(rotation);
        float sin = (float) Math.sin(rotation);
        Vector3f center = new Vector3f(downInView).mul((float) CAMERA_RENDER_DISTANCE);

        RenderType renderType = RenderType.entityTranslucent(TERRA_TEXTURE);
        var buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(renderType);
        PoseStack.Pose pose = poseStack.last();
        int alphaByte = (int) Math.round(Math.max(0.0D, Math.min(1.0D, alpha)) * 255.0D);
        Vector3f light = new Vector3f(-0.35F, 0.72F, 0.48F).normalize();

        for (int lat = 0; lat < LATITUDE_SEGMENTS; lat++) {
            double lat0 = -Math.PI / 2.0D + Math.PI * lat / LATITUDE_SEGMENTS;
            double lat1 = -Math.PI / 2.0D + Math.PI * (lat + 1) / LATITUDE_SEGMENTS;
            for (int lon = 0; lon < LONGITUDE_SEGMENTS; lon++) {
                double lon0 = 2.0D * Math.PI * lon / LONGITUDE_SEGMENTS;
                double lon1 = 2.0D * Math.PI * (lon + 1) / LONGITUDE_SEGMENTS;
                emitVertex(consumer, pose, center, right, up, downInView, radius,
                        lat0, lon0, cos, sin, light, alphaByte);
                emitVertex(consumer, pose, center, right, up, downInView, radius,
                        lat1, lon0, cos, sin, light, alphaByte);
                emitVertex(consumer, pose, center, right, up, downInView, radius,
                        lat1, lon1, cos, sin, light, alphaByte);
                emitVertex(consumer, pose, center, right, up, downInView, radius,
                        lat0, lon1, cos, sin, light, alphaByte);
            }
        }
        buffers.endBatch(renderType);
    }

    private static void emitVertex(VertexConsumer consumer, PoseStack.Pose pose,
                                   Vector3f center, Vector3f right, Vector3f up, Vector3f forward,
                                   double radius, double latitude, double longitude,
                                   float cosRotation, float sinRotation,
                                   Vector3f light, int alpha) {
        float nx = (float) (Math.cos(latitude) * Math.cos(longitude));
        float ny = (float) Math.sin(latitude);
        float nz = (float) (Math.cos(latitude) * Math.sin(longitude));
        float rotatedX = nx * cosRotation - nz * sinRotation;
        float rotatedZ = nx * sinRotation + nz * cosRotation;

        Vector3f normal = new Vector3f(right).mul(rotatedX)
                .add(new Vector3f(up).mul(ny))
                .add(new Vector3f(forward).mul(rotatedZ)).normalize();
        Vector3f point = new Vector3f(center).add(new Vector3f(normal).mul((float) radius));
        float u = (float) (longitude / (Math.PI * 2.0D));
        float v = (float) (1.0D - (latitude + Math.PI / 2.0D) / Math.PI);
        float illumination = 0.16F + 0.84F * Math.max(0.0F, normal.dot(light));
        int shade = Math.max(30, Math.min(255, Math.round(255.0F * illumination)));

        consumer.addVertex(pose, point.x, point.y, point.z)
                .setColor(shade, shade, shade, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }
}
