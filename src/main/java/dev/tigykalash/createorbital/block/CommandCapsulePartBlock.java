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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Invisible mesh/collision section used to build the 3x3x3 command capsule. */
public final class CommandCapsulePartBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 26);
    public static final DirectionProperty FACING = DirectionProperty.create("facing", Direction.Plane.HORIZONTAL);
    public static final BooleanProperty HATCH_OPEN = BooleanProperty.create("hatch_open");

    public CommandCapsulePartBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(FACING, Direction.NORTH)
                .setValue(HATCH_OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING, HATCH_OPEN);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int part = state.getValue(PART);
        boolean hatchOpen = state.getValue(HATCH_OPEN);
        // The seat cushion is tiny in the model. Give its helper cell a reliable
        // selection target while keeping the real collision shape below.
        if (part == 13) return Shapes.block();
        // The closed hatch panel must be easy to target; when open, keep the
        // cut-out selection shape so the player can aim through the aperture.
        if (part == 16 && !hatchOpen) return Shapes.block();
        return CommandCapsuleShapeData.shape(part, state.getValue(FACING), hatchOpen);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return CommandCapsuleShapeData.shape(state.getValue(PART), state.getValue(FACING), state.getValue(HATCH_OPEN));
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

    public static void sitInCapsule(Level level, BlockPos corePos, Direction facing, Player player) {
        // Coordinates come from Gemini / Seat_Cushion in the Blockbench model.
        // The cushion's upper face is at Y=15.5/16 and its centre is at Z=29.2/16.
        // The passenger attachment is calculated by Minecraft itself, not guessed
        // from the ArmorStand's full body height (which previously put the rider
        // on the capsule roof).
        double targetX = corePos.getX() + 0.5;
        double targetY = corePos.getY() + 15.5 / 16.0;
        double targetZ = corePos.getZ() + 0.5 + (29.2 - 24.0) / 16.0;
        switch (facing) {
            case EAST -> { double old = targetX; targetX = corePos.getX() + 0.5 - (targetZ - (corePos.getZ() + 0.5)); targetZ = corePos.getZ() + 0.5 + (old - (corePos.getX() + 0.5)); }
            case SOUTH -> { targetX = corePos.getX() + 0.5 - (targetX - (corePos.getX() + 0.5)); targetZ = corePos.getZ() + 0.5 - (targetZ - (corePos.getZ() + 0.5)); }
            case WEST -> { double old = targetX; targetX = corePos.getX() + 0.5 + (targetZ - (corePos.getZ() + 0.5)); targetZ = corePos.getZ() + 0.5 - (old - (corePos.getX() + 0.5)); }
            default -> { }
        }

        AABB search = new AABB(corePos).inflate(3.0D);
        ArmorStand seat = level.getEntitiesOfClass(ArmorStand.class, search,
                stand -> stand.getPersistentData().getBoolean("create_orbital_capsule_seat"))
                .stream().findFirst().orElse(null);
        if (seat == null) {
            seat = EntityType.ARMOR_STAND.create(level);
            if (seat == null) {
                player.displayClientMessage(Component.literal("Не удалось создать точку кресла"), true);
                return;
            }
            seat.setInvisible(true);
            seat.setNoGravity(true);
            seat.setNoPhysics(true);
            seat.setInvulnerable(true);
            seat.setSilent(true);
            seat.getPersistentData().putBoolean("create_orbital_capsule_seat", true);
        }

        seat.moveTo(targetX, targetY, targetZ, facing.toYRot(), 0.0F);
        net.minecraft.world.phys.Vec3 riderOffset = seat.getPassengerRidingPosition(player).subtract(seat.position());
        seat.moveTo(targetX - riderOffset.x, targetY - riderOffset.y, targetZ - riderOffset.z, facing.toYRot(), 0.0F);
        if (seat.getPassengers().isEmpty()) {
            if (seat.getType() != EntityType.ARMOR_STAND || seat.getId() == 0) {
                if (!level.addFreshEntity(seat)) {
                    player.displayClientMessage(Component.literal("Не удалось создать точку кресла"), true);
                    return;
                }
            } else if (seat.level() != level) {
                if (!level.addFreshEntity(seat)) return;
            }
        }
        if (!seat.getPassengers().isEmpty() && !seat.hasPassenger(player)) {
            player.displayClientMessage(Component.literal("Кресло уже занято"), true);
            return;
        }
        if (!player.startRiding(seat, true)) {
            player.displayClientMessage(Component.literal("Не удалось занять кресло"), true);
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
