package dev.tigykalash.createorbital.space;

import com.mojang.brigadier.context.CommandContext;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.function.Function;

/** In-cockpit and command access to the server-authoritative orbital flight sequence. */
public final class OrbitalFlightCommands {
    private static final int SEARCH_HORIZONTAL = 24;
    private static final int SEARCH_VERTICAL = 12;

    private OrbitalFlightCommands() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(OrbitalFlightCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("orbital")
                .then(Commands.literal("flight")
                        .then(Commands.literal("status")
                                .executes(context -> execute(context, AvionicsModuleBlockEntity::getFlightStatusMessage)))
                        .then(Commands.literal("action")
                                .executes(context -> execute(context, AvionicsModuleBlockEntity::activateFlightAction)))
                        .then(Commands.literal("launch")
                                .executes(context -> execute(context, AvionicsModuleBlockEntity::launchFlight)))
                        .then(Commands.literal("transfer")
                                .executes(context -> execute(context, AvionicsModuleBlockEntity::beginFlightTransfer)))
                        .then(Commands.literal("land")
                                .executes(context -> execute(context, AvionicsModuleBlockEntity::beginFlightLanding)))
                        .then(Commands.literal("abort")
                                .executes(context -> execute(context, AvionicsModuleBlockEntity::abortFlight)))));
    }

    private static int execute(CommandContext<CommandSourceStack> context,
                               Function<AvionicsModuleBlockEntity, String> action) {
        if (!(context.getSource().getEntity() instanceof ServerPlayer player)) {
            context.getSource().sendFailure(Component.literal("Команду нужно выполнять из кабины корабля."));
            return 0;
        }
        AvionicsModuleBlockEntity computer = findComputer(player);
        if (computer == null) {
            context.getSource().sendFailure(Component.literal(
                    "В радиусе 24 блоков не найден бортовой компьютер этого корабля."));
            return 0;
        }
        String message = action.apply(computer);
        context.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static AvionicsModuleBlockEntity findComputer(ServerPlayer player) {
        Level level = player.level();
        BlockPos origin = player.blockPosition();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        AvionicsModuleBlockEntity nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (int dx = -SEARCH_HORIZONTAL; dx <= SEARCH_HORIZONTAL; dx++) {
            for (int dy = -SEARCH_VERTICAL; dy <= SEARCH_VERTICAL; dy++) {
                for (int dz = -SEARCH_HORIZONTAL; dz <= SEARCH_HORIZONTAL; dz++) {
                    double distance = (double) dx * dx + (double) dy * dy + (double) dz * dz;
                    if (distance > SEARCH_HORIZONTAL * SEARCH_HORIZONTAL) continue;
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    if (!level.hasChunkAt(cursor)) continue;
                    if (!(level.getBlockEntity(cursor) instanceof AvionicsModuleBlockEntity module)
                            || !module.isComputerModule()) continue;
                    if (distance < nearestDistance) {
                        nearest = module;
                        nearestDistance = distance;
                    }
                }
            }
        }
        return nearest;
    }
}
