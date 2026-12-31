package dev.tigykalash.createorbital.block;

import dev.tigykalash.createorbital.block.entity.CommandCapsuleBlockEntity;
import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** Controller/core block for the 3x3x3 Orbital command capsule. */
public final class CommandCapsuleBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = DirectionProperty.create("facing", Direction.Plane.HORIZONTAL);
    public static final BooleanProperty HATCH_OPEN = BooleanProperty.create("hatch_open");

    public CommandCapsuleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HATCH_OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HATCH_OPEN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 27; part++) {
            if (part == CommandCapsuleLayout.CORE_PART) continue;
            BlockPos target = CommandCapsuleLayout.partPosition(pos, part, facing);
            if (target.getY() < level.getMinBuildHeight() || target.getY() >= level.getMaxBuildHeight()) return false;
            if (!level.hasChunkAt(target)) return false;
            BlockState targetState = level.getBlockState(target);
            if (targetState.is(OrbitalBlocks.COMMAND_CAPSULE_PART.get())
                    && targetState.getValue(CommandCapsulePartBlock.PART) == part
                    && targetState.getValue(CommandCapsulePartBlock.FACING) == facing) {
                continue;
            }
            if (!targetState.canBeReplaced()) return false;
        }
        return true;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;

        Direction facing = state.getValue(FACING);
        for (int part = 0; part < 27; part++) {
            if (part == CommandCapsuleLayout.CORE_PART) continue;
            BlockPos target = CommandCapsuleLayout.partPosition(pos, part, facing);
            BlockState partState = OrbitalBlocks.COMMAND_CAPSULE_PART.get().defaultBlockState()
                    .setValue(CommandCapsulePartBlock.PART, part)
                    .setValue(CommandCapsulePartBlock.FACING, facing);
            if (!level.setBlock(target, partState, Block.UPDATE_ALL)) {
                for (int cleanup = 0; cleanup < 27; cleanup++) {
                    if (cleanup == CommandCapsuleLayout.CORE_PART) continue;
                    BlockPos cleanupPos = CommandCapsuleLayout.partPosition(pos, cleanup, facing);
                    if (level.getBlockState(cleanupPos).is(OrbitalBlocks.COMMAND_CAPSULE_PART.get())) {
                        level.setBlock(cleanupPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                if (placer instanceof Player player) {
                    player.displayClientMessage(Component.translatable("message.create_orbital.capsule_placement_failed"), true);
                }
                return;
            }
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            level.getEntitiesOfClass(ArmorStand.class, new AABB(pos).inflate(2.0D),
                    stand -> stand.getPersistentData().getBoolean("create_orbital_capsule_seat"))
                    .forEach(ArmorStand::discard);
            Direction facing = state.getValue(FACING);
            for (int part = 0; part < 27; part++) {
                if (part == CommandCapsuleLayout.CORE_PART) continue;
                BlockPos target = CommandCapsuleLayout.partPosition(pos, part, facing);
                BlockState targetState = level.getBlockState(target);
                if (targetState.is(OrbitalBlocks.COMMAND_CAPSULE_PART.get())
                        && targetState.getValue(CommandCapsulePartBlock.PART) == part) {
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) {
            Direction facing = state.getValue(FACING);
            for (int part = 0; part < 27; part++) {
                if (part == CommandCapsuleLayout.CORE_PART) continue;
                BlockPos target = CommandCapsuleLayout.partPosition(pos, part, facing);
                BlockState targetState = level.getBlockState(target);
                if (targetState.is(OrbitalBlocks.COMMAND_CAPSULE_PART.get())
                        && targetState.getValue(CommandCapsulePartBlock.PART) == part
                        && targetState.getValue(CommandCapsulePartBlock.FACING) == facing) {
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                            Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            if (level.getBlockEntity(pos) instanceof CommandCapsuleBlockEntity capsule) {
                // The seat cushion is part of the controller's model cell, not
                // helper part 13. Right-clicking the controller therefore seats
                // the player; Shift-right-click keeps the diagnostic readout.
                if (!player.isShiftKeyDown()) {
                    // The cockpit seat is usable from inside or outside, even
                    // while the hatch is sealed. Entry still requires the hatch.
                    CommandCapsulePartBlock.sitInCapsule(level, pos, state.getValue(FACING), player);
                    return InteractionResult.CONSUME;
                }
                String avionics = capsule.isAvionicsPowered() ? "ON" : "OFF";
                String vehicle = capsule.getVehicleId() == null ? "not assigned" : capsule.getVehicleId().toString();
                if (capsule.isTelemetryLinked()) {
                    player.displayClientMessage(Component.literal(String.format(java.util.Locale.ROOT,
                            "AVIONICS %s | ALT %.1f | SPD %.2f m/s | V/S %.2f m/s | P %.1f° Y %.1f° R %.1f°",
                            avionics, capsule.getAltitude(), capsule.getTotalSpeed(), capsule.getVerticalSpeed(),
                            capsule.getPitch(), capsule.getYaw(), capsule.getRoll())), true);
                } else {
                    player.displayClientMessage(Component.literal("AVIONICS " + avionics + " | NO LINK | Vehicle: " + vehicle), true);
                }
            } else {
                player.displayClientMessage(Component.translatable("message.create_orbital.capsule_damaged"), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CommandCapsuleShapeData.shape(CommandCapsuleLayout.CORE_PART,
                state.getValue(FACING), state.getValue(HATCH_OPEN));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CommandCapsuleShapeData.shape(CommandCapsuleLayout.CORE_PART,
                state.getValue(FACING), state.getValue(HATCH_OPEN));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // The central BlockEntityRenderer draws the complete 3x3x3 mesh.
        return RenderShape.INVISIBLE;
    }

    @Override
    public @Nullable net.minecraft.world.level.block.entity.BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CommandCapsuleBlockEntity(pos, state);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends net.minecraft.world.level.block.entity.BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != OrbitalBlockEntities.COMMAND_CAPSULE.get()) return null;
        return (world, pos, currentState, blockEntity) -> {
            if (blockEntity instanceof CommandCapsuleBlockEntity capsule) capsule.tick();
        };
    }
}