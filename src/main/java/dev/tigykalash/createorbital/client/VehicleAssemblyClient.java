package dev.tigykalash.createorbital.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.tigykalash.createorbital.CreateOrbital;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = CreateOrbital.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class VehicleAssemblyClient {
    private static final KeyMapping OPEN_VAB = new KeyMapping(
            "key.create_orbital.open_vab",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            "key.categories.create_orbital"
    );
    private static final KeyMapping CLOSE_VAB = new KeyMapping(
            "key.create_orbital.close_vab",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_F10,
            "key.categories.create_orbital"
    );

    private VehicleAssemblyClient() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_VAB);
        event.register(CLOSE_VAB);
    }

    static boolean consumeOpenRequest() {
        return OPEN_VAB.consumeClick();
    }

    static boolean consumeCloseRequest() {
        return CLOSE_VAB.consumeClick();
    }
}
