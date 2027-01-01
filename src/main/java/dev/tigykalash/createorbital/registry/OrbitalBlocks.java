package dev.tigykalash.createorbital.registry;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.AvionicsModuleBlock;
import dev.tigykalash.createorbital.block.CommandCapsuleBlock;
import dev.tigykalash.createorbital.block.PilotSeatBlock;
import dev.tigykalash.createorbital.item.OxygenCartridgeItem;
import dev.tigykalash.createorbital.item.PowerCellItem;
import dev.tigykalash.createorbital.block.CommandCapsulePartBlock;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registered blocks and their inventory items for Create: Orbital. */
public final class OrbitalBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CreateOrbital.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CreateOrbital.MOD_ID);

    public static final DeferredBlock<CommandCapsulePartBlock> COMMAND_CAPSULE_PART = BLOCKS.registerBlock(
            "command_capsule_part", CommandCapsulePartBlock::new,
            BlockBehaviour.Properties.of().strength(4.0F, 12.0F).sound(SoundType.METAL).noOcclusion());

    public static final DeferredBlock<CommandCapsuleBlock> COMMAND_CAPSULE = BLOCKS.registerBlock(
            "command_capsule", CommandCapsuleBlock::new,
            BlockBehaviour.Properties.of().strength(4.0F, 12.0F).sound(SoundType.METAL).noOcclusion());

    public static final DeferredBlock<PilotSeatBlock> PILOT_SEAT = BLOCKS.registerBlock(
            "pilot_seat", PilotSeatBlock::new,
            BlockBehaviour.Properties.of().strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion());

    public static final DeferredBlock<AvionicsModuleBlock> LIFE_SUPPORT_UNIT = BLOCKS.registerBlock(
            "life_support_unit", p -> new AvionicsModuleBlock(p, AvionicsModuleBlock.Kind.LIFE_SUPPORT), moduleProperties());
    public static final DeferredBlock<AvionicsModuleBlock> POWER_CELL = BLOCKS.registerBlock(
            "power_cell", p -> new AvionicsModuleBlock(p, AvionicsModuleBlock.Kind.POWER_CELL), moduleProperties());
    public static final DeferredBlock<AvionicsModuleBlock> ENGINE_CONTROL = BLOCKS.registerBlock(
            "engine_control", p -> new AvionicsModuleBlock(p, AvionicsModuleBlock.Kind.ENGINE_CONTROL), moduleProperties());
    public static final DeferredBlock<AvionicsModuleBlock> FLIGHT_COMPUTER = BLOCKS.registerBlock(
            "flight_computer", p -> new AvionicsModuleBlock(p, AvionicsModuleBlock.Kind.COMPUTER), moduleProperties());
    public static final DeferredBlock<AvionicsModuleBlock> MFD_DISPLAY = BLOCKS.registerBlock(
            "mfd_display", p -> new AvionicsModuleBlock(p, AvionicsModuleBlock.Kind.DISPLAY), moduleProperties());
    public static final DeferredBlock<AvionicsModuleBlock> FLIGHT_CONTROL_PANEL = BLOCKS.registerBlock(
            "flight_control_panel", p -> new AvionicsModuleBlock(p, AvionicsModuleBlock.Kind.CONTROL), moduleProperties());

    public static final DeferredItem<BlockItem> COMMAND_CAPSULE_ITEM = ITEMS.register(
            "command_capsule", () -> new BlockItem(COMMAND_CAPSULE.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BlockItem> PILOT_SEAT_ITEM = ITEMS.register(
            "pilot_seat", () -> new BlockItem(PILOT_SEAT.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> LIFE_SUPPORT_UNIT_ITEM = registerBlockItem("life_support_unit", LIFE_SUPPORT_UNIT);
    public static final DeferredItem<BlockItem> POWER_CELL_ITEM = registerBlockItem("power_cell", POWER_CELL);
    public static final DeferredItem<BlockItem> ENGINE_CONTROL_ITEM = registerBlockItem("engine_control", ENGINE_CONTROL);
    public static final DeferredItem<OxygenCartridgeItem> OXYGEN_CARTRIDGE = ITEMS.register(
            "oxygen_cartridge", () -> new OxygenCartridgeItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<PowerCellItem> POWER_CARTRIDGE = ITEMS.register(
            "power_cartridge", () -> new PowerCellItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<BlockItem> FLIGHT_COMPUTER_ITEM = registerBlockItem("flight_computer", FLIGHT_COMPUTER);
    public static final DeferredItem<BlockItem> MFD_DISPLAY_ITEM = registerBlockItem("mfd_display", MFD_DISPLAY);
    public static final DeferredItem<BlockItem> FLIGHT_CONTROL_PANEL_ITEM = registerBlockItem("flight_control_panel", FLIGHT_CONTROL_PANEL);

    private static BlockBehaviour.Properties moduleProperties() {
        return BlockBehaviour.Properties.of().strength(3.5F, 8.0F).sound(SoundType.METAL).noOcclusion();
    }

    private static DeferredItem<BlockItem> registerBlockItem(String name, DeferredBlock<AvionicsModuleBlock> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private OrbitalBlocks() { }
    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
