package dev.tigykalash.createorbital.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.space.CelestialEnvironmentSimulation;
import dev.tigykalash.createorbital.space.CelestialSystem;
import dev.tigykalash.createorbital.space.OrbitalDimensions;
import dev.tigykalash.createorbital.space.OrbitalPhysicsSimulation;
import dev.tigykalash.createorbital.space.PlanetSurfaceGenerator;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

/** Procedural starfield and planet billboards tied to the shared orbital ephemeris. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, value = Dist.CLIENT)
public final class SolarSystemSkyRenderer {
    private static final float SKY_RADIUS = 480.0F;
    private static final float STAR_RADIUS = 720.0F;
    private static final int STAR_COUNT = 520;
    private static final int PLANET_SEGMENTS = 64;
    private static final int PLANET_RINGS = 6;
    private static volatile SkyState state = new SkyState(false, 0.0D, 0.0D, 0.0D, 0L, "terra", false);
    private static final List<Star> STARS = createStars();

    private record SkyState(boolean valid, double originX, double originY, double originZ, long epochTime,
                            String currentBodyId, boolean inertialFrame) { }
    private record Star(Vector3f direction, float size, float alpha, int tint) { }
    private record BodyView(CelestialSystem.Body body, Vector3f world, Vector3f direction,
                            double distance, float radius) { }
    private record VertexPoint(Vector3f position, float nx, float ny, float nz) { }

    private SolarSystemSkyRenderer() { }

    public static void update(AvionicsModuleBlockEntity.SolarMapRenderData data) {
        if (data == null) return;
        state = new SkyState(data.anchorValid(), data.systemOriginX(), 0.0D, data.systemOriginZ(),
                data.gameTime(), data.currentBodyId(), data.inertialFrame());
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        Camera camera = event.getCamera();
        if (camera == null || camera.getEntity() == null) return;
        Level level = camera.getEntity().level();
        if (level == null) return;

        SkyState snapshot = state;
        boolean deepSpace = level.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        if (!deepSpace && !snapshot.valid()) return;

        // The generated surface remains fixed at its saved epoch, but the sky
        // follows the live ephemeris relative to the body the player stands on.
        SkyState renderState = snapshot;
        if (!deepSpace) {
            long liveTime = level.getGameTime();
            String frameBodyId = CelestialSystem.findBody(snapshot.currentBodyId()).isPresent()
                    ? snapshot.currentBodyId() : "terra";
            CelestialSystem.Position epochAnchor =
                    CelestialSystem.positionAt(frameBodyId, snapshot.epochTime());
            CelestialSystem.Position liveAnchor =
                    CelestialSystem.positionAt(frameBodyId, liveTime);
            renderState = new SkyState(true,
                    snapshot.originX() + epochAnchor.x() - liveAnchor.x(),
                    -liveAnchor.y(),
                    snapshot.originZ() + epochAnchor.z() - liveAnchor.z(),
                    liveTime, frameBodyId, false);
        }
        float visibility = deepSpace ? 1.0F : atmosphereFade(renderState, camera);
        if (visibility < 0.005F) return;

        PoseStack stack = event.getPoseStack();
        if (stack == null) return;
        stack.pushPose();
        try {
            stack.mulPose(event.getModelViewMatrix());
            Matrix4f matrix = stack.last().pose();
            Vector3f right = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camera.rotation()).normalize();
            Vector3f up = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camera.rotation()).normalize();
            Vector3f forward = new Vector3f(0.0F, 0.0F, -1.0F).rotate(camera.rotation()).normalize();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            if (deepSpace) drawDarkBackdrop(matrix, right, up, forward);
            drawStarfield(matrix, right, up, visibility);
            if (renderState.valid()) {
                drawPlanets(matrix, right, up, forward, camera, renderState,
                        deepSpace ? level.getGameTime() : renderState.epochTime(), visibility);
            }
        } finally {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
            stack.popPose();
        }
    }

    private static float atmosphereFade(SkyState snapshot, Camera camera) {
        String bodyId = CelestialSystem.findBody(snapshot.currentBodyId()).isPresent()
                ? snapshot.currentBodyId() : "terra";
        CelestialSystem.Position centre = CelestialSystem.positionAt(bodyId, snapshot.epochTime());
        double centreY = "terra".equals(bodyId) ? 0.0D : PlanetSurfaceGenerator.PLANET_CENTER_Y;
        double dx = snapshot.originX() + centre.x() - camera.getPosition().x;
        double dy = snapshot.originY() + centreY + centre.y() - camera.getPosition().y;
        double dz = snapshot.originZ() + centre.z() - camera.getPosition().z;
        double altitude = Math.max(0.0D, Math.sqrt(dx * dx + dy * dy + dz * dz)
                - OrbitalPhysicsSimulation.visualSurfaceRadius(bodyId));
        CelestialEnvironmentSimulation.Profile profile = CelestialEnvironmentSimulation.profile(bodyId);
        double surfacePressure = profile.surfacePressureKpa();
        if (surfacePressure <= 0.0D) return 1.0F;
        double pressure = CelestialEnvironmentSimulation.pressureKpaAt(bodyId, altitude);
        double vacuumPressure = 0.01D;
        double denominator = Math.log(Math.max(vacuumPressure, surfacePressure))
                - Math.log(vacuumPressure);
        if (denominator <= 1.0E-9D) return 1.0F;
        double fade = (Math.log(Math.max(vacuumPressure, surfacePressure))
                - Math.log(Math.max(vacuumPressure, pressure))) / denominator;
        return (float) Math.max(0.0D, Math.min(1.0D, fade));
    }

    private static void drawDarkBackdrop(Matrix4f matrix, Vector3f right, Vector3f up, Vector3f forward) {
        Vector3f centre = new Vector3f(forward).mul(510.0F);
        Vector3f side = new Vector3f(right).mul(2100.0F);
        Vector3f vertical = new Vector3f(up).mul(2100.0F);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_COLOR);
        quad(builder, matrix, new Vector3f(centre).sub(side).sub(vertical),
                new Vector3f(centre).add(side).sub(vertical),
                new Vector3f(centre).add(side).add(vertical),
                new Vector3f(centre).sub(side).add(vertical), 0.0F, 0.0F, 0.0F, 1.0F);
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static void drawStarfield(Matrix4f matrix, Vector3f right, Vector3f up, float visibility) {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_COLOR);
        for (Star star : STARS) {
            Vector3f centre = new Vector3f(star.direction()).mul(STAR_RADIUS);
            Vector3f side = new Vector3f(right).mul(star.size());
            Vector3f vertical = new Vector3f(up).mul(star.size());
            float alpha = visibility * star.alpha();
            float red = ((star.tint() >> 16) & 255) / 255.0F;
            float green = ((star.tint() >> 8) & 255) / 255.0F;
            float blue = (star.tint() & 255) / 255.0F;
            quad(builder, matrix, new Vector3f(centre).sub(side).sub(vertical),
                    new Vector3f(centre).add(side).sub(vertical),
                    new Vector3f(centre).add(side).add(vertical),
                    new Vector3f(centre).sub(side).add(vertical), red, green, blue, alpha);
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static void drawPlanets(Matrix4f matrix, Vector3f right, Vector3f up,
                                    Vector3f forward, Camera camera, SkyState snapshot,
                                    long gameTime, float visibility) {
        double camX = camera.getPosition().x;
        double camY = camera.getPosition().y;
        double camZ = camera.getPosition().z;
        List<BodyView> bodies = new ArrayList<>();
        for (CelestialSystem.Body body : CelestialSystem.BODIES) {
            CelestialSystem.Position p = CelestialSystem.positionAt(body.id(), gameTime);
            double centreY = "terra".equals(body.id()) ? 0.0D : PlanetSurfaceGenerator.PLANET_CENTER_Y;
            Vector3f world = new Vector3f((float) (snapshot.originX() + p.x()),
                    (float) (snapshot.originY() + centreY + p.y()),
                    (float) (snapshot.originZ() + p.z()));
            Vector3f relative = new Vector3f(world).sub((float) camX, (float) camY, (float) camZ);
            double distance = relative.length();
            if (distance < 1.0D) continue;
            Vector3f direction = new Vector3f(relative).div((float) distance);
            boolean currentBody = body.id().equals(snapshot.currentBodyId());
            double visualRadius = OrbitalPhysicsSimulation.visualSurfaceRadius(body.id());
            if (currentBody && distance < visualRadius * 1.12D) continue;

            // Local vessel altitude is already measured in metres (1 block = 1 m).
            // Use the body's real radius for the body under the rocket, so the planet
            // fills the lower sky at liftoff and shrinks naturally as altitude grows.
            double altitude = Math.max(0.0D, distance - visualRadius);
            double physicalDistance = body.isStar() ? distance
                    : OrbitalPhysicsSimulation.referenceRadius(body.id()) + altitude;
            double angularFraction = body.isStar() ? visualRadius / Math.max(1.0D, distance)
                    : OrbitalPhysicsSimulation.referenceRadius(body.id()) / Math.max(1.0D, physicalDistance);

            // The current planet's disc can intersect the view even when its centre
            // is below the horizon. Distant bodies are kept in the forward hemisphere.
            double visibleDiscExtent = currentBody && !body.isStar()
                    ? Math.min(0.9995D, Math.max(0.0D, angularFraction)) : 0.08D;
            if (direction.dot(forward) < -visibleDiscExtent) continue;

            boolean giant = body.type().contains("GIANT");
            float min = body.isStar() ? 2.2F : body.isMoon() ? 1.7F : giant ? 3.8F : 2.7F;
            float apparent;
            float max;
            if (body.isStar()) {
                apparent = (float) (visualRadius / Math.max(1.0D, distance) * SKY_RADIUS * 2.15D);
                max = 18.0F;
            } else if (currentBody) {
                // A perspective body disc: near the surface it is almost a hemisphere,
                // then its apparent radius falls with the real planet radius / distance.
                apparent = (float) (SKY_RADIUS * Math.min(0.98D, Math.max(0.0D, angularFraction)));
                max = SKY_RADIUS * 0.98F;
            } else {
                // Remote planets remain compact, recognisable markers in the sky.
                apparent = (float) (visualRadius / Math.max(1.0D, distance) * SKY_RADIUS * 2.15D);
                max = body.isMoon() ? 22.0F : 42.0F;
            }
            bodies.add(new BodyView(body, world, direction, distance,
                    Math.max(min, Math.min(max, apparent))));
        }
        bodies.sort(Comparator.comparingDouble(BodyView::distance).reversed());
        CelestialSystem.Position sunPosition = CelestialSystem.positionAt("sol", gameTime);
        Vector3f sunWorld = new Vector3f((float) (snapshot.originX() + sunPosition.x()),
                (float) (snapshot.originY() + PlanetSurfaceGenerator.PLANET_CENTER_Y + sunPosition.y()),
                (float) (snapshot.originZ() + sunPosition.z()));
        for (BodyView body : bodies) {
            Vector3f centre = new Vector3f(body.direction()).mul(SKY_RADIUS);
            Vector3f cameraDirection = new Vector3f(body.direction()).negate();
            Vector3f light = new Vector3f(sunWorld).sub(body.world()).normalize();
            if (body.body().isStar()) light.set(cameraDirection);

            boolean currentBody = body.body().id().equals(snapshot.currentBodyId());
            // Atmosphere hides stars and distant worlds, but must never hide the
            // surface directly beneath the spacecraft during ascent.
            float bodyVisibility = currentBody ? 1.0F : visibility;
            if (body.body().id().equals("saturn")) {
                drawSaturnRing(matrix, centre, right, up, body.radius(), bodyVisibility);
            }
            if (!body.body().isStar()
                    && CelestialEnvironmentSimulation.profile(body.body().id()).surfacePressureKpa() > 0.01D) {
                float atmosphereRadius = body.radius() + Math.max(1.2F, body.radius() * 0.055F);
                float atmosphereAlpha = currentBody
                        ? 0.20F + 0.16F * (1.0F - visibility)
                        : visibility * 0.20F;
                drawSphereDisc(matrix, centre, right, up, cameraDirection, light, atmosphereRadius,
                        atmosphereColor(body.body()), atmosphereAlpha, false);
            }
            drawSphereDisc(matrix, centre, right, up, cameraDirection, light, body.radius(),
                    bodyColor(body.body()), bodyVisibility, body.body().type().contains("GIANT"));
            drawPlanetSurfaceFeatures(matrix, centre, right, up, cameraDirection, light,
                    body.radius(), body.body(), bodyVisibility);
            if (body.body().isStar()) {
                drawSphereDisc(matrix, centre, right, up, cameraDirection, cameraDirection,
                        body.radius() * 1.55F, 0xFFFFD56A, visibility * 0.20F, false);
            }
        }
    }

    private static void drawSphereDisc(Matrix4f matrix, Vector3f centre, Vector3f right, Vector3f up,
                                       Vector3f cameraDirection, Vector3f light, float radius,
                                       int rgb, float alpha, boolean gasGiant) {
        if (radius <= 0.1F || alpha <= 0.001F) return;
        float red = ((rgb >> 16) & 255) / 255.0F;
        float green = ((rgb >> 8) & 255) / 255.0F;
        float blue = (rgb & 255) / 255.0F;
        float lx = light.dot(right), ly = light.dot(up), lz = light.dot(cameraDirection);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES,
                DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < PLANET_SEGMENTS; i++) {
            double a0 = Math.PI * 2.0D * i / PLANET_SEGMENTS;
            double a1 = Math.PI * 2.0D * (i + 1) / PLANET_SEGMENTS;
            Vector3f edge0 = new Vector3f(centre).fma((float) Math.cos(a0) * radius, right)
                    .fma((float) Math.sin(a0) * radius, up);
            Vector3f edge1 = new Vector3f(centre).fma((float) Math.cos(a1) * radius, right)
                    .fma((float) Math.sin(a1) * radius, up);
            vertex(builder, matrix, centre, red, green, blue, alpha * 0.45F);
            vertexLit(builder, matrix, edge0, (float) Math.cos(a0), (float) Math.sin(a0),
                    red, green, blue, alpha, lx, ly, lz, gasGiant);
            vertexLit(builder, matrix, edge1, (float) Math.cos(a1), (float) Math.sin(a1),
                    red, green, blue, alpha, lx, ly, lz, gasGiant);
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static void vertexLit(BufferBuilder builder, Matrix4f matrix, Vector3f p,
                                  float nx, float ny, float red, float green, float blue, float alpha,
                                  float lx, float ly, float lz, boolean gasGiant) {
        float nz = (float) Math.sqrt(Math.max(0.0D, 1.0D - nx * nx - ny * ny));
        float lambert = Math.max(0.08F, nx * lx + ny * ly + nz * lz);
        float limb = 0.5F + 0.5F * nz;
        float bands = gasGiant ? 0.88F + 0.12F * (float) Math.sin((ny + 1.0F) * 12.0F) : 1.0F;
        float shade = (0.16F + 0.84F * lambert) * limb * bands;
        vertex(builder, matrix, p, red * shade, green * shade, blue * shade, alpha);
    }

    private static void vertex(BufferBuilder builder, Matrix4f matrix, Vector3f p,
                               float red, float green, float blue, float alpha) {
        builder.addVertex(matrix, p.x, p.y, p.z).setColor(red, green, blue, alpha);
    }

    private static void drawSaturnRing(Matrix4f matrix, Vector3f centre, Vector3f right,
                                       Vector3f up, float radius, float visibility) {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.LINES,
                DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 96; i++) {
            double a0 = Math.PI * 2.0D * i / 96.0D;
            double a1 = Math.PI * 2.0D * (i + 1) / 96.0D;
            Vector3f p0 = new Vector3f(centre).fma((float) Math.cos(a0) * radius * 1.85F, right)
                    .fma((float) Math.sin(a0) * radius * 0.55F, up);
            Vector3f p1 = new Vector3f(centre).fma((float) Math.cos(a1) * radius * 1.85F, right)
                    .fma((float) Math.sin(a1) * radius * 0.55F, up);
            vertex(builder, matrix, p0, 0.78F, 0.66F, 0.49F, visibility * 0.82F);
            vertex(builder, matrix, p1, 0.78F, 0.66F, 0.49F, visibility * 0.82F);
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static int atmosphereColor(CelestialSystem.Body body) {
        return switch (body.id()) {
            case "terra" -> 0xFF559EDB;
            case "venus" -> 0xFFE4B65D;
            case "mars" -> 0xFFD17B5D;
            case "titan" -> 0xFFD59A55;
            case "jupiter", "saturn" -> 0xFFD8B98D;
            case "uranus", "neptune" -> 0xFF79BFE0;
            default -> 0xFF9DB9C9;
        };
    }

    private static int bodyColor(CelestialSystem.Body body) {
        if (body.isStar()) return 0xFFFFD46A;
        return switch (body.id()) {
            case "mercury" -> 0xFF9C8A79;
            case "venus" -> 0xFFD9AE79;
            case "terra" -> 0xFF2867B7;
            case "luna" -> 0xFFA9A9A4;
            case "mars" -> 0xFFB85E48;
            case "jupiter" -> 0xFFC9A47C;
            case "saturn" -> 0xFFD9C39C;
            case "uranus" -> 0xFF77BFD0;
            case "neptune" -> 0xFF356BC2;
            case "titan" -> 0xFFD08B42;
            case "pluto", "charon" -> 0xFFB4A69A;
            default -> switch (body.type()) {
                case "HABITABLE" -> 0xFF327DC7;
                case "DESERT" -> 0xFFD47C51;
                case "GAS_GIANT" -> 0xFFC89B68;
                case "RINGED_GIANT" -> 0xFFD2B28A;
                case "ICE_GIANT" -> 0xFF63B4D8;
                case "MOON", "ASTEROID" -> 0xFFA4A6A8;
                default -> 0xFF95A8B7;
            };
        };
    }

    /** Coloured surface patches give close-up planets recognizable texture at launch altitude. */
    private static void drawPlanetSurfaceFeatures(
            Matrix4f matrix, Vector3f centre, Vector3f right, Vector3f up,
            Vector3f cameraDirection, Vector3f light, float radius,
            CelestialSystem.Body body, float visibility) {
        int[] colours;
        float[][] patches;
        switch (body.id()) {
            case "terra" -> {
                colours = new int[]{0xFF5D985B, 0xFF6EAC69, 0xFF498A57, 0xFFB5A36E};
                patches = new float[][]{{-0.34F,-0.12F,0.23F},{0.10F,0.28F,0.27F},
                        {0.38F,-0.22F,0.19F},{-0.02F,-0.42F,0.14F},{0.48F,0.25F,0.12F}};
            }
            case "mars" -> {
                colours = new int[]{0xFF8B4739,0xFFCE8060,0xFF77483E};
                patches = new float[][]{{-0.28F,0.18F,0.21F},{0.22F,-0.18F,0.28F},{0.02F,0.42F,0.13F}};
            }
            case "venus" -> {
                colours = new int[]{0xFFE9C58B,0xFFB88451,0xFFF1D6A0};
                patches = new float[][]{{-0.30F,0.22F,0.25F},{0.24F,0.02F,0.32F},{0.03F,-0.36F,0.20F}};
            }
            case "titan" -> {
                colours = new int[]{0xFF9F642F,0xFFE2A14C,0xFFB87936};
                patches = new float[][]{{-0.26F,0.12F,0.23F},{0.24F,-0.20F,0.22F}};
            }
            case "jupiter", "saturn", "uranus", "neptune" -> {
                colours = new int[0];
                patches = new float[0][];
            }
            default -> {
                return;
            }
        }
        for (int i = 0; i < patches.length; i++) {
            float[] patch = patches[i];
            Vector3f patchCentre = new Vector3f(centre)
                    .fma(patch[0] * radius, right).fma(patch[1] * radius, up);
            drawSphereDisc(matrix, patchCentre, right, up, cameraDirection, light,
                    radius * patch[2], colours[i % colours.length], visibility * 0.86F, false);
        }
    }

    private static List<Star> createStars() {
        Random random = new Random(0x4F52424954414CL);
        int[] tints = {0xFFFFFFFF, 0xFFFFE8D3, 0xFFDCEBFF, 0xFFFFF6E4};
        List<Star> stars = new ArrayList<>(STAR_COUNT);
        for (int i = 0; i < STAR_COUNT; i++) {
            float y = random.nextFloat() * 2.0F - 1.0F;
            double angle = random.nextDouble() * Math.PI * 2.0D;
            float horizontal = (float) Math.sqrt(Math.max(0.0F, 1.0F - y * y));
            Vector3f direction = new Vector3f(horizontal * (float) Math.cos(angle), y,
                    horizontal * (float) Math.sin(angle)).normalize();
            stars.add(new Star(direction, 0.25F + random.nextFloat() * 0.55F,
                    0.50F + random.nextFloat() * 0.50F, tints[random.nextInt(tints.length)]));
        }
        return List.copyOf(stars);
    }

    private static void quad(BufferBuilder builder, Matrix4f matrix, Vector3f a, Vector3f b,
                             Vector3f c, Vector3f d, float red, float green, float blue, float alpha) {
        vertex(builder, matrix, a, red, green, blue, alpha);
        vertex(builder, matrix, b, red, green, blue, alpha);
        vertex(builder, matrix, c, red, green, blue, alpha);
        vertex(builder, matrix, d, red, green, blue, alpha);
    }
}