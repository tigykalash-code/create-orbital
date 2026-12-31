package dev.tigykalash.createorbital.registry;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.entity.CommandCapsuleBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Block entity registrations for Orbital's stateful control components. */
public final class OrbitalBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateOrbital.MOD_ID);

    public static final Supplier<BlockEntityType<CommandCapsuleBlockEntity>> COMMAND_CAPSULE =
            BLOCK_ENTITY_TYPES.register("command_capsule", () -> BlockEntityType.Builder.of(
                    CommandCapsuleBlockEntity::new,
                    OrbitalBlocks.COMMAND_CAPSULE.get()
            ).build(null));

    private OrbitalBlockEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITY_TYPES.register(modEventBus);
    }
}
