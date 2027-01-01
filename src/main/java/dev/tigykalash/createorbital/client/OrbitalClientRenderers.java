package dev.tigykalash.createorbital.client;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.client.render.AvionicsModuleRenderer;
import dev.tigykalash.createorbital.client.render.CommandCapsuleRenderer;
import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client render registration for modular avionics and command capsules. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class OrbitalClientRenderers {
    private OrbitalClientRenderers() { }

    @SubscribeEvent
    public static void registerBlockEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(OrbitalBlockEntities.COMMAND_CAPSULE.get(), CommandCapsuleRenderer::new);
        event.registerBlockEntityRenderer(OrbitalBlockEntities.AVIONICS_MODULE.get(), AvionicsModuleRenderer::new);
    }
}
