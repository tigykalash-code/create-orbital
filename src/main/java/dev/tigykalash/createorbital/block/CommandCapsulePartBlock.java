package dev.tigykalash.createorbital.block;

import dev.tigykalash.createorbital.block.entity.CommandCapsuleBlockEntity;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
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
        BlockPos corePos = CommandCapsuleLayout.corePosition(pos, state.getValue(PART), state.getValue(FACING));
        boolean hatchOpen = level.getBlockEntity(corePos) instanceof CommandCapsuleBlockEntity capsule && capsule.isHatchOpen();
        return CommandCapsuleShapeData.shape(state.getValue(PART), state.getValue(FACING), hatchOpen);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                            Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int part = state.getValue(PART);
        BlockPos corePos = CommandCapsuleLayout.corePosition(pos, part, state.getValue(FACING));
        if (!(level.getBlockEntity(corePos) instanceof CommandCapsuleBlockEntity capsule)) {
            return InteractionResult.PASS;
        }
        if (part == 16) {
            capsule.toggleHatch();
            player.displayClientMessage(Component.literal(capsule.isHatchOpen() ? "Люк открыт" : "Люк закрыт"), true);
            return InteractionResult.CONSUME;
        }
        if (part == 13) {
            if (!capsule.isHatchOpen()) {
                player.displayClientMessage(Component.literal("Сначала откройте люк кабины"), true);
                return InteractionResult.CONSUME;
            }
            sitInCapsule(level, corePos, state.getValue(FACING), player);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    private static void sitInCapsule(Level level, BlockPos corePos, Direction facing, Player player) {
        double dx = 0.0, dz = 0.3125;
        switch (facing) {
            case EAST -> { dx = -0.3125; dz = 0.0; }
            case SOUTH -> { dx = 0.0; dz = -0.3125; }
            case WEST -> { dx = 0.3125; dz = 0.0; }
            default -> { }
        }
        double x = corePos.getX() + 0.5 + dx;
        // ArmorStand passenger offset is added by Minecraft. Place its origin
        // below the cushion so the player's feet settle onto the seat rather
        // than floating above the cockpit geometry.
        double y = corePos.getY() + 0.58;
        double z = corePos.getZ() + 0.5 + dz;
        AABB search = new AABB(x - 0.5, y - 0.5, z - 0.5, x + 0.5, y + 1.0, z + 0.5);
        ArmorStand seat = level.getEntitiesOfClass(ArmorStand.class, search,
                stand -> stand.getPersistentData().getBoolean("create_orbital_capsule_seat"))
                .stream().findFirst().orElse(null);
        if (seat == null) {
            seat = EntityType.ARMOR_STAND.create(level);
            if (seat == null) return;
            seat.moveTo(x, y, z, facing.toYRot(), 0.0F);
            seat.setInvisible(true);
            seat.setNoGravity(true);
            seat.setInvulnerable(true);
            seat.setSilent(true);
            seat.getPersistentData().putBoolean("create_orbital_capsule_seat", true);
            if (!level.addFreshEntity(seat)) return;
        }
        if (!seat.getPassengers().isEmpty() || !player.startRiding(seat, true)) {
            player.displayClientMessage(Component.literal("Кресло уже занято"), true);
        }
    }

    private static void removeCapsuleSeats(Level level, BlockPos pos) {
        AABB bounds = new AABB(pos).inflate(2.0D);
        level.getEntitiesOfClass(ArmorStand.class, bounds,
                stand -> stand.getPersistentData().getBoolean("create_orbital_capsule_seat"))
                .forEach(ArmorStand::discard);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            removeCapsuleSeats(level, pos);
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
