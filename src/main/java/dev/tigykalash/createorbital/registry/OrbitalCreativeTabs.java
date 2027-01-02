package dev.tigykalash.createorbital.registry;

import dev.tigykalash.createorbital.CreateOrbital;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Dedicated creative inventory tab for Create: Orbital components. */
public final class OrbitalCreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CreateOrbital.MOD_ID);

    public static final Supplier<CreativeModeTab> ORBITAL = TABS.register("orbital",
            () -> CreativeModeTab.builder()
                    .title(Component.literal("Create: Orbital"))
                    .icon(() -> OrbitalBlocks.COMMAND_CAPSULE_ITEM.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(OrbitalBlocks.COMMAND_CAPSULE_ITEM.get());
                        output.accept(OrbitalBlocks.PILOT_SEAT_ITEM.get());
                        output.accept(OrbitalBlocks.THERMAL_SHIELD_ITEM.get());
                        output.accept(OrbitalBlocks.STAGE_SEPARATOR_ITEM.get());
                        output.accept(OrbitalBlocks.PARACHUTE_ITEM.get());
                        output.accept(OrbitalBlocks.LIFE_SUPPORT_UNIT_ITEM.get());
                        output.accept(OrbitalBlocks.OXYGEN_CARTRIDGE.get());
                        output.accept(OrbitalBlocks.POWER_CELL_ITEM.get());
                        output.accept(OrbitalBlocks.ENGINE_CONTROL_ITEM.get());
                        output.accept(OrbitalBlocks.POWER_CARTRIDGE.get());
                        output.accept(OrbitalBlocks.FLIGHT_COMPUTER_ITEM.get());
                        output.accept(OrbitalBlocks.MFD_DISPLAY_ITEM.get());
                        output.accept(OrbitalBlocks.FLIGHT_CONTROL_PANEL_ITEM.get());
                        output.accept(OrbitalBlocks.DOCKING_PORT_ITEM.get());
                        output.accept(OrbitalBlocks.ROVER_CONTROLLER_ITEM.get());
                        output.accept(OrbitalBlocks.SPACE_SUIT_HELMET.get());
                        output.accept(OrbitalBlocks.SPACE_SUIT_CHESTPLATE.get());
                        output.accept(OrbitalBlocks.SPACE_SUIT_LEGGINGS.get());
                        output.accept(OrbitalBlocks.SPACE_SUIT_BOOTS.get());
                        output.accept(OrbitalBlocks.PLANETARY_SURVEY_SCANNER.get());
                        output.accept(OrbitalBlocks.PLANETARY_SAMPLE.get());
                        output.accept(OrbitalBlocks.PLANETARY_SAMPLE_ANALYZER.get());
                        output.accept(OrbitalBlocks.SATELLITE_DEPLOYMENT_KIT.get());
                    }).build());

    private OrbitalCreativeTabs() { }
    public static void register(IEventBus modEventBus) { TABS.register(modEventBus); }
}
