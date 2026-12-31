package dev.tigykalash.createorbital.client;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/** Adds Orbital construction components to vanilla's functional blocks tab. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class OrbitalCreativeTabs {
    private OrbitalCreativeTabs() {
    }

    @SubscribeEvent
    public static void buildContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(OrbitalBlocks.COMMAND_CAPSULE_ITEM.get());
        }
    }
}
