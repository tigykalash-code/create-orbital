package dev.tigykalash.createorbital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** One-shot mechanical separator destroyed by a redstone signal. */
public final class StageSeparatorBlock extends Block {
    public StageSeparatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        breakOnSignal(level, pos);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos,
                                Block neighborBlock, BlockPos fromPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, fromPos, movedByPiston);
        breakOnSignal(level, pos);
    }

    private void breakOnSignal(Level level, BlockPos pos) {
        if (!level.isClientSide && level.hasNeighborSignal(pos) && level.getBlockState(pos).is(this)) {
            level.destroyBlock(pos, true);
        }
    }
}
