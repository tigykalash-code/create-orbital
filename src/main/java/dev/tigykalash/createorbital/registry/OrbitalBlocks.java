package dev.tigykalash.createorbital.registry;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.AvionicsModuleBlock;
import dev.tigykalash.createorbital.block.CommandCapsuleBlock;
import dev.tigykalash.createorbital.block.PilotSeatBlock;
import dev.tigykalash.createorbital.block.ParachuteBlock;
import dev.tigykalash.createorbital.block.StageSeparatorBlock;
import dev.tigykalash.createorbital.item.OxygenCartridgeItem;
import dev.tigykalash.createorbital.item.PowerCellItem;
import dev.tigykalash.createorbital.item.SpaceSuitHelmetItem;
import dev.tigykalash.createorbital.item.PlanetarySurveyScannerItem;
import dev.tigykalash.createorbital.item.PlanetarySampleItem;
import dev.tigykalash.createorbital.item.PlanetarySampleAnalyzerItem;
import dev.tigykalash.createorbital.item.SatelliteDeploymentKitItem;
import dev.tigykalash.createorbital.block.CommandCapsulePartBlock;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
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
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, CreateOrbital.MOD_ID);

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SPACE_SUIT_MATERIAL =
            ARMOR_MATERIALS.register("space_suit", () -> new ArmorMaterial(
                    java.util.Map.of(
                            ArmorItem.Type.HELMET, 2,
                            ArmorItem.Type.CHESTPLATE, 6,
                            ArmorItem.Type.LEGGINGS, 5,
                            ArmorItem.Type.BOOTS, 2,
                            ArmorItem.Type.BODY, 4),
                    12,
                    SoundEvents.ARMOR_EQUIP_IRON,
                    () -> Ingredient.of(Items.IRON_INGOT),
                    java.util.List.of(new ArmorMaterial.Layer(
                            ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "space_suit"))),
                    1.0F,
                    0.0F));

    public static final DeferredBlock<CommandCapsulePartBlock> COMMAND_CAPSULE_PART = BLOCKS.registerBlock(
            "command_capsule_part", CommandCapsulePartBlock::new,
            BlockBehaviour.Properties.of().strength(4.0F, 12.0F).sound(SoundType.METAL).noOcclusion());

    public static final DeferredBlock<CommandCapsuleBlock> COMMAND_CAPSULE = BLOCKS.registerBlock(
            "command_capsule", CommandCapsuleBlock::new,
            BlockBehaviour.Properties.of().strength(4.0F, 12.0F).sound(SoundType.METAL).noOcclusion());

    public static final DeferredBlock<PilotSeatBlock> PILOT_SEAT = BLOCKS.registerBlock(
            "pilot_seat", PilotSeatBlock::new,
            BlockBehaviour.Properties.of().strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion());

    public static final DeferredBlock<Block> THERMAL_SHIELD = BLOCKS.registerSimpleBlock(
            "thermal_shield", BlockBehaviour.Properties.of().strength(50.0F, 1200.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredBlock<StageSeparatorBlock> STAGE_SEPARATOR = BLOCKS.registerBlock(
            "stage_separator", StageSeparatorBlock::new,
            BlockBehaviour.Properties.of().strength(3.0F, 6.0F).sound(SoundType.METAL));
    public static final DeferredBlock<ParachuteBlock> PARACHUTE = BLOCKS.registerBlock(
            "parachute", ParachuteBlock::new,
            BlockBehaviour.Properties.of().strength(2.5F, 4.0F).sound(SoundType.WOOL).noOcclusion());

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
    public static final DeferredBlock<AvionicsModuleBlock> DOCKING_PORT = BLOCKS.registerBlock(
            "docking_port", p -> new AvionicsModuleBlock(p, AvionicsModuleBlock.Kind.DOCKING_PORT), moduleProperties());
    public static final DeferredBlock<AvionicsModuleBlock> ROVER_CONTROLLER = BLOCKS.registerBlock(
            "rover_controller", p -> new AvionicsModuleBlock(p, AvionicsModuleBlock.Kind.ROVER_CONTROLLER), moduleProperties());

    public static final DeferredItem<BlockItem> COMMAND_CAPSULE_ITEM = ITEMS.register(
            "command_capsule", () -> new BlockItem(COMMAND_CAPSULE.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BlockItem> PILOT_SEAT_ITEM = ITEMS.register(
            "pilot_seat", () -> new BlockItem(PILOT_SEAT.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> THERMAL_SHIELD_ITEM = ITEMS.register(
            "thermal_shield", () -> new BlockItem(THERMAL_SHIELD.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> STAGE_SEPARATOR_ITEM = ITEMS.register(
            "stage_separator", () -> new BlockItem(STAGE_SEPARATOR.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> PARACHUTE_ITEM = ITEMS.register(
            "parachute", () -> new BlockItem(PARACHUTE.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> LIFE_SUPPORT_UNIT_ITEM = registerBlockItem("life_support_unit", LIFE_SUPPORT_UNIT);
    public static final DeferredItem<BlockItem> POWER_CELL_ITEM = registerBlockItem("power_cell", POWER_CELL);
    public static final DeferredItem<BlockItem> ENGINE_CONTROL_ITEM = registerBlockItem("engine_control", ENGINE_CONTROL);
    public static final DeferredItem<OxygenCartridgeItem> OXYGEN_CARTRIDGE = ITEMS.register(
            "oxygen_cartridge", () -> new OxygenCartridgeItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<PowerCellItem> POWER_CARTRIDGE = ITEMS.register(
            "power_cartridge", () -> new PowerCellItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<PlanetarySurveyScannerItem> PLANETARY_SURVEY_SCANNER = ITEMS.register(
            "planetary_survey_scanner", () -> new PlanetarySurveyScannerItem(new Item.Properties()));
    public static final DeferredItem<PlanetarySampleItem> PLANETARY_SAMPLE = ITEMS.register(
            "planetary_sample", () -> new PlanetarySampleItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<PlanetarySampleAnalyzerItem> PLANETARY_SAMPLE_ANALYZER = ITEMS.register(
            "planetary_sample_analyzer", () -> new PlanetarySampleAnalyzerItem(new Item.Properties()));
    public static final DeferredItem<SatelliteDeploymentKitItem> SATELLITE_DEPLOYMENT_KIT = ITEMS.register(
            "satellite_deployment_kit", () -> new SatelliteDeploymentKitItem(new Item.Properties()));
    public static final DeferredItem<SpaceSuitHelmetItem> SPACE_SUIT_HELMET = ITEMS.register(
            "space_suit_helmet", () -> new SpaceSuitHelmetItem(SPACE_SUIT_MATERIAL));
    public static final DeferredItem<ArmorItem> SPACE_SUIT_CHESTPLATE = ITEMS.register(
            "space_suit_chestplate", () -> new ArmorItem(SPACE_SUIT_MATERIAL, ArmorItem.Type.CHESTPLATE,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(50))));
    public static final DeferredItem<ArmorItem> SPACE_SUIT_LEGGINGS = ITEMS.register(
            "space_suit_leggings", () -> new ArmorItem(SPACE_SUIT_MATERIAL, ArmorItem.Type.LEGGINGS,
                    new Item.Properties().durability(ArmorItem.Type.LEGGINGS.getDurability(50))));
    public static final DeferredItem<ArmorItem> SPACE_SUIT_BOOTS = ITEMS.register(
            "space_suit_boots", () -> new ArmorItem(SPACE_SUIT_MATERIAL, ArmorItem.Type.BOOTS,
                    new Item.Properties().durability(ArmorItem.Type.BOOTS.getDurability(50))));
    public static final DeferredItem<BlockItem> FLIGHT_COMPUTER_ITEM = registerBlockItem("flight_computer", FLIGHT_COMPUTER);
    public static final DeferredItem<BlockItem> MFD_DISPLAY_ITEM = registerBlockItem("mfd_display", MFD_DISPLAY);
    public static final DeferredItem<BlockItem> FLIGHT_CONTROL_PANEL_ITEM = registerBlockItem("flight_control_panel", FLIGHT_CONTROL_PANEL);
    public static final DeferredItem<BlockItem> DOCKING_PORT_ITEM = registerBlockItem("docking_port", DOCKING_PORT);
    public static final DeferredItem<BlockItem> ROVER_CONTROLLER_ITEM = registerBlockItem("rover_controller", ROVER_CONTROLLER);

    private static BlockBehaviour.Properties moduleProperties() {
        return BlockBehaviour.Properties.of().strength(3.5F, 8.0F).sound(SoundType.METAL).noOcclusion();
    }

    private static DeferredItem<BlockItem> registerBlockItem(String name, DeferredBlock<AvionicsModuleBlock> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
    }

    private OrbitalBlocks() { }
    public static void register(IEventBus modEventBus) {
        ARMOR_MATERIALS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
