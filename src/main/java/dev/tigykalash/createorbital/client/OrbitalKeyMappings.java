package dev.tigykalash.createorbital.client;

import dev.tigykalash.createorbital.CreateOrbital;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/** Default key bindings for in-cockpit navigation. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class OrbitalKeyMappings {
    public static KeyMapping OPEN_COCKPIT_MAP;

    private OrbitalKeyMappings() { }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        OPEN_COCKPIT_MAP = new KeyMapping(
                "key.create_orbital.open_cockpit_map",
                GLFW.GLFW_KEY_M,
                "key.categories.create_orbital");
        event.register(OPEN_COCKPIT_MAP);
    }
}
