package dev.tigykalash.createorbital.block;

import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Invisible mesh/collision section used to build the 3x3x3 command capsule. */
public final class CommandCapsulePartBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 26);
    public static final DirectionProperty FACING = DirectionProperty.create("facing", Direction.Plane.HORIZONTAL);

    public CommandCapsulePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CommandCapsuleShapeData.shape(state.getValue(PART), state.getValue(FACING));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        // Only the central controller's renderer draws the visual mesh.
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            int clickedPart = state.getValue(PART);
            Direction facing = state.getValue(FACING);
            BlockPos corePos = CommandCapsuleLayout.corePosition(pos, clickedPart, facing);
            if (!player.isCreative()) {
                Block.popResource(level, corePos, new ItemStack(OrbitalBlocks.COMMAND_CAPSULE_ITEM.get()));
            }

            BlockState coreState = level.getBlockState(corePos);
            if (coreState.is(OrbitalBlocks.COMMAND_CAPSULE.get())) {
                level.setBlock(corePos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
            for (int part = 0; part < 27; part++) {
                if (part == clickedPart || part == CommandCapsuleLayout.CORE_PART) continue;
                BlockPos target = CommandCapsuleLayout.partPosition(corePos, part, facing);
                BlockState targetState = level.getBlockState(target);
                if (targetState.is(this) && targetState.getValue(PART) == part) {
                    level.setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}