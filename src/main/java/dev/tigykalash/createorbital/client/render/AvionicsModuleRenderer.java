package dev.tigykalash.createorbital.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.tigykalash.createorbital.block.AvionicsModuleBlock;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/** Live front-panel text renderer for the modular avionics blocks. */
public final class AvionicsModuleRenderer implements BlockEntityRenderer<AvionicsModuleBlockEntity> {
    public AvionicsModuleRenderer(BlockEntityRendererProvider.Context context) { }

    @Override
    public void render(AvionicsModuleBlockEntity module, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        try {
            Direction facing = module.getBlockState().getValue(AvionicsModuleBlock.FACING);
            float rotation = switch (facing) {
                case NORTH -> 180.0F;
                case EAST -> 90.0F;
                case SOUTH -> 0.0F;
                case WEST -> 270.0F;
                default -> 180.0F;
            };
            poseStack.translate(0.5D, 0.5D, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
            poseStack.translate(-0.5D, -0.5D, -0.5D);

            AvionicsModuleBlockEntity.SolarMapRenderData mapData = module.getSolarMapRenderData();
            if (mapData != null) {
                SolarSystemSkyRenderer.update(mapData);
                if (mapData.showMapPage()) {
                    SolarMapMfdRenderer.render(mapData, poseStack, buffers);
                    return;
                }
            }

            String[] rows = module.isDisplayModule() ? module.getDisplayRows()
                    : module.isLifeSupportModule() ? module.getLifeSupportRows()
                    : module.isPowerModule() ? module.getPowerRows()
                    : module.isEngineControlModule() ? module.getEngineControlRows()
                    : module.isComputerModule()
                    ? new String[]{"ORBITAL CPU", module.isPowered() ? "CORE ONLINE" : "CORE OFF",
                            module.hasTelemetrySource() ? "TELEMETRY LINK" : "SEARCHING...", "", "", "", "", "R-CLICK: POWER"}
                    : new String[]{"FLIGHT CONTROL", module.isPowered() ? "PANEL ACTIVE" : "PANEL OFF",
                            "AVIONICS " + (module.isNetworkPowered() ? "ONLINE" : "OFFLINE"),
                            "", "", "", "", "R-CLICK: TOGGLE"};

            int cyan = 0xFF62E6E0;
            int white = 0xFFE4F7F4;
            int amber = 0xFFFFB45C;
            int green = 0xFF7CFF9B;
            int red = 0xFFFF6868;
            int body = module.isLifeSupportModule()
                    ? (module.getLifeSupportAlertLevel() == 2 ? red
                            : module.getLifeSupportAlertLevel() == 1 ? amber : green)
                    : module.isPowerModule()
                    ? (module.isPowered() ? green : red)
                    : module.isDisplayModule()
                    ? (module.isNetworkPowered() ? white : amber)
                    : (module.isPowered() ? white : amber);
            poseStack.translate(0.12D, 0.79D, 0.002D);
            poseStack.scale(0.007F, -0.007F, 0.007F);
            var font = Minecraft.getInstance().font;
            for (int i = 0; i < rows.length; i++) {
                int color = i == 0 ? cyan : body;
                if (module.isDisplayModule() && i == 1 && !module.isNetworkPowered()) color = red;
                font.drawInBatch(rows[i], 0.0F, i * 10.0F, color,
                        false, poseStack.last().pose(), buffers,
                        net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, 0x00F000F0);
            }
        } catch (RuntimeException exception) {
            // The solid block remains usable even if a client-only label fails.
        } finally {
            poseStack.popPose();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(AvionicsModuleBlockEntity blockEntity) { return true; }

    @Override
    public int getViewDistance() { return 64; }
}
