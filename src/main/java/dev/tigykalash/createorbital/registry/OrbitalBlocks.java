package dev.tigykalash.createorbital.registry;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.CommandCapsuleBlock;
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
            "command_capsule_part",
            CommandCapsulePartBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(4.0F, 12.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
    );

    public static final DeferredBlock<CommandCapsuleBlock> COMMAND_CAPSULE = BLOCKS.registerBlock(
            "command_capsule",
            CommandCapsuleBlock::new,
            BlockBehaviour.Properties.of()
                    .strength(4.0F, 12.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
    );

    public static final DeferredItem<BlockItem> COMMAND_CAPSULE_ITEM = ITEMS.register(
            "command_capsule",
            () -> new BlockItem(COMMAND_CAPSULE.get(), new Item.Properties().stacksTo(1))
    );

    private OrbitalBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
