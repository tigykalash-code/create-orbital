package dev.tigykalash.createorbital.registry;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.block.entity.CommandCapsuleBlockEntity;
import dev.tigykalash.createorbital.block.entity.ParachuteBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

/** Block entity registrations for stateful Orbital control components. */
public final class OrbitalBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, CreateOrbital.MOD_ID);

    public static final Supplier<BlockEntityType<CommandCapsuleBlockEntity>> COMMAND_CAPSULE =
            BLOCK_ENTITY_TYPES.register("command_capsule", () -> BlockEntityType.Builder.of(
                    CommandCapsuleBlockEntity::new, OrbitalBlocks.COMMAND_CAPSULE.get()).build(null));

    public static final Supplier<BlockEntityType<ParachuteBlockEntity>> PARACHUTE =
            BLOCK_ENTITY_TYPES.register("parachute", () -> BlockEntityType.Builder.of(
                    ParachuteBlockEntity::new, OrbitalBlocks.PARACHUTE.get()).build(null));

    public static final Supplier<BlockEntityType<AvionicsModuleBlockEntity>> AVIONICS_MODULE =
            BLOCK_ENTITY_TYPES.register("avionics_module", () -> BlockEntityType.Builder.of(
                    AvionicsModuleBlockEntity::new,
                    OrbitalBlocks.FLIGHT_COMPUTER.get(),
                    OrbitalBlocks.MFD_DISPLAY.get(),
                    OrbitalBlocks.FLIGHT_CONTROL_PANEL.get(),
                    OrbitalBlocks.LIFE_SUPPORT_UNIT.get(),
                    OrbitalBlocks.POWER_CELL.get(),
                    OrbitalBlocks.ENGINE_CONTROL.get(),
                    OrbitalBlocks.DOCKING_PORT.get(),
                    OrbitalBlocks.ROVER_CONTROLLER.get()).build(null));

    private OrbitalBlockEntities() { }
    public static void register(IEventBus modEventBus) { BLOCK_ENTITY_TYPES.register(modEventBus); }
}
