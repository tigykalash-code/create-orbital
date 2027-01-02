package dev.tigykalash.createorbital.client;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.client.render.SolarSystemSkyRenderer;
import dev.tigykalash.createorbital.client.screen.CockpitMapScreen;
import dev.tigykalash.createorbital.space.CockpitSeatAccess;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Client tick bridge: cockpit map input and independent celestial-sky state updates. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, value = Dist.CLIENT)
public final class OrbitalClientControls {
    private static int refreshTicks;

    private OrbitalClientControls() { }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) return;

        if (OrbitalKeyMappings.OPEN_COCKPIT_MAP != null) {
            while (OrbitalKeyMappings.OPEN_COCKPIT_MAP.consumeClick()) {
                if (minecraft.screen == null && CockpitSeatAccess.isSeatedInPilotSeat(minecraft.player)) {
                    minecraft.setScreen(new CockpitMapScreen());
                }
            }
        }

        if (++refreshTicks >= 5) {
            refreshTicks = 0;
            AvionicsModuleBlockEntity computer = CockpitSeatAccess.findComputer(minecraft.player);
            if (computer != null) {
                // Planets and stars no longer depend on an MFD renderer being visible.
                SolarSystemSkyRenderer.update(computer.getCockpitMapRenderData());
            }
        }
    }
}
