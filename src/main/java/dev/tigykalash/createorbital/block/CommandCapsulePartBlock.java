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
        // The internal hatch pads are invisible helper cells, so give them a
        // full-cell selection box. This is selection only: getCollisionShape()
        // below still uses the real hull collision, so players do not collide
        // with an extra invisible cube while walking through the cabin.
        if (part == 12 || part == 13 || part == 14) return Shapes.block();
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
            capsule.requestHatchToggle(player);
            return InteractionResult.CONSUME;
        }
        if (part == 12 || part == 14) {
            // Left and right inner wall panels are directly reachable from
            // the cockpit and operate the hatch with an ordinary right-click.
            // This also works while the player is seated (Shift is not needed).
            capsule.requestHatchToggle(player);
            return InteractionResult.CONSUME;
        }
        if (part == 13) {
            // The centre panel is the seat: normal click sits down, while
            // Shift-click offers a second internal hatch-control target.
            if (player.isShiftKeyDown()) {
                capsule.requestHatchToggle(player);
            } else {
                sitInCapsule(level, corePos, state.getValue(FACING), player);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    public static void sitInCapsule(Level level, BlockPos corePos, Direction facing, Player player) {
        // The Gemini / Seat_Cushion mesh spans X=18.4..29.6, Y=13.1..15.5,
        // Z=23.7..34.75. Lower the rider anchor slightly into the cushion so
        // the player sits down in the chair instead of hovering above it.
        double centerX = corePos.getX() + 0.5;
        double centerY = corePos.getY() + 14.0 / 16.0;
        double centerZ = corePos.getZ() + 0.5 + (29.2 - 24.0) / 16.0;
        double targetX = centerX;
        double targetZ = centerZ;
        switch (facing) {
            case EAST -> {
                targetX = centerX - (centerZ - (corePos.getZ() + 0.5));
                targetZ = corePos.getZ() + 0.5;
            }
            case SOUTH -> {
                targetX = centerX;
                targetZ = corePos.getZ() + 0.5 - (centerZ - (corePos.getZ() + 0.5));
            }
            case WEST -> {
                targetX = centerX + (centerZ - (corePos.getZ() + 0.5));
                targetZ = corePos.getZ() + 0.5;
            }
            default -> { }
        }

        ArmorStand seat = level.getEntitiesOfClass(ArmorStand.class, new AABB(corePos).inflate(3.0D),
                stand -> stand.getPersistentData().getBoolean("create_orbital_capsule_seat"))
                .stream().findFirst().orElse(null);
        boolean created = seat == null;
        if (created) {
            seat = EntityType.ARMOR_STAND.create(level);
            if (seat == null) {
                player.displayClientMessage(Component.literal("Не удалось создать точку кресла"), true);
                return;
            }
            seat.setInvisible(true);
            seat.setNoGravity(true);
            seat.noPhysics = true;
            seat.setInvulnerable(true);
            seat.setSilent(true);
            seat.getPersistentData().putBoolean("create_orbital_capsule_seat", true);
        }

        // 1.21.1 exposes the real passenger attachment position. Use it to
        // compensate for the tall ArmorStand mount instead of placing the
        // entire stand at seat height (that put the player on the cabin roof).
        seat.moveTo(targetX, centerY, targetZ, facing.toYRot(), 0.0F);
        net.minecraft.world.phys.Vec3 attachment = seat.getPassengerRidingPosition(player);
        net.minecraft.world.phys.Vec3 offset = attachment.subtract(seat.position());
        seat.moveTo(targetX - offset.x, centerY - offset.y, targetZ - offset.z, facing.toYRot(), 0.0F);

        if (created && !level.addFreshEntity(seat)) {
            player.displayClientMessage(Component.literal("Не удалось создать точку кресла"), true);
            return;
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
