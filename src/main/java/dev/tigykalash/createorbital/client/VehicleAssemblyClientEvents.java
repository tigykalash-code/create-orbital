package dev.tigykalash.createorbital.client;

import com.mojang.brigadier.arguments.StringArgumentType;
import dev.tigykalash.createorbital.CreateOrbital;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Game-bus client entry points for the VAB.
 *
 * Kept separate from the mod-bus key registration because these events run
 * on the main NeoForge event bus in an active client world.
 */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, value = Dist.CLIENT)
public final class VehicleAssemblyClientEvents {
    private VehicleAssemblyClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(final ClientTickEvent.Post event) {
        final Minecraft minecraft = Minecraft.getInstance();
        while (VehicleAssemblyClient.consumeCloseRequest()) {
            if (minecraft.screen instanceof VehicleAssemblyScreen) {
                // Global emergency close: independent of the screen's focused widget
                // and its own keyPressed implementation.
                minecraft.setScreen(null);
            }
        }
        while (VehicleAssemblyClient.consumeOpenRequest()) {
            if (minecraft.player == null || minecraft.screen instanceof VehicleAssemblyScreen) {
                continue;
            }
            // The hotkey is available in-world and from the pause menu, but
            // never steals keystrokes from text-entry screens.
            if (minecraft.screen == null || minecraft.screen instanceof PauseScreen) {
                minecraft.setScreen(new VehicleAssemblyScreen());
            }
        }
    }

    @SubscribeEvent
    public static void registerClientCommands(final RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("orbital-vab")
                .executes(context -> {
                    final Minecraft minecraft = Minecraft.getInstance();
                    if (minecraft.player == null) {
                        context.getSource().sendFailure(Component.literal(
                                "Открой мир, чтобы запустить конструктор ракет."));
                        return 0;
                    }
                    minecraft.setScreen(new VehicleAssemblyScreen());
                    return 1;
                }));
    }
}
