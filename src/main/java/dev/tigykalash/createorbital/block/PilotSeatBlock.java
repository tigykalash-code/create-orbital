package dev.tigykalash.createorbital.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Standalone pilot seat which can be placed anywhere on a player-built craft. */
public final class PilotSeatBlock extends Block {
    public static final DirectionProperty FACING = DirectionProperty.create("facing", Direction.Plane.HORIZONTAL);
    private static final String SEAT_MARKER = "create_orbital_modular_pilot_seat";
    private static final String SEAT_POSITION = "create_orbital_modular_pilot_seat_pos";
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 4, 13),
            Block.box(5, 4, 5, 11, 7, 11),
            Block.box(2, 7, 10, 14, 16, 14),
            Block.box(6, 4, 6, 10, 8, 10)
    );

    public PilotSeatBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                               BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                                        BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                            Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ArmorStand seat = findSeat(level, pos);
        boolean created = seat == null;
        if (created) {
            seat = EntityType.ARMOR_STAND.create(level);
            if (seat == null) {
                player.displayClientMessage(Component.literal("Не удалось создать точку посадки."), true);
                return InteractionResult.CONSUME;
            }
            seat.setInvisible(true);
            seat.setNoGravity(true);
            seat.noPhysics = true;
            seat.setInvulnerable(true);
            seat.setSilent(true);
            seat.getPersistentData().putBoolean(SEAT_MARKER, true);
            seat.getPersistentData().putLong(SEAT_POSITION, pos.asLong());
        }

        if (!seat.getPassengers().isEmpty() && !seat.hasPassenger(player)) {
            player.displayClientMessage(Component.literal("Кресло уже занято."), true);
            return InteractionResult.CONSUME;
        }

        Direction facing = state.getValue(FACING);
        Vec3 target = new Vec3(pos.getX() + 0.5D, pos.getY() + 0.72D, pos.getZ() + 0.5D);
        seat.moveTo(target.x, target.y, target.z, facing.toYRot(), 0.0F);
        Vec3 attachmentOffset = seat.getPassengerRidingPosition(player).subtract(seat.position());
        seat.moveTo(target.x - attachmentOffset.x, target.y - attachmentOffset.y,
                target.z - attachmentOffset.z, facing.toYRot(), 0.0F);

        if (created && !level.addFreshEntity(seat)) {
            player.displayClientMessage(Component.literal("Не удалось создать точку посадки."), true);
            return InteractionResult.CONSUME;
        }
        if (!player.startRiding(seat, true)) {
            player.displayClientMessage(Component.literal("Не удалось занять кресло."), true);
        }
        return InteractionResult.CONSUME;
    }

    private static ArmorStand findSeat(Level level, BlockPos pos) {
        return level.getEntitiesOfClass(ArmorStand.class, new AABB(pos).inflate(2.0D),
                stand -> stand.getPersistentData().getBoolean(SEAT_MARKER)
                        && stand.getPersistentData().getLong(SEAT_POSITION) == pos.asLong())
                .stream().findFirst().orElse(null);
    }

    private static void removeSeat(Level level, BlockPos pos) {
        ArmorStand stand = findSeat(level, pos);
        if (stand != null) stand.discard();
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) removeSeat(level, pos);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && !level.isClientSide) removeSeat(level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
