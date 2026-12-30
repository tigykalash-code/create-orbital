package dev.tigykalash.createorbital.vehicle;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.UUID;

/**
 * Temporary command interface for managing saved blueprint drafts.
 * A graphical Vehicle Assembly Building screen will replace this interface
 * later, while using the same server-side storage API.
 */
public final class VehicleBlueprintCommands {
    private VehicleBlueprintCommands() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VehicleBlueprintCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(final RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("orbital")
                .then(Commands.literal("blueprint")
                        .then(Commands.literal("create")
                                .then(Commands.argument("name", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                        .executes(VehicleBlueprintCommands::create)))
                        .then(Commands.literal("list")
                                .executes(VehicleBlueprintCommands::list))
                        .then(Commands.literal("info")
                                .then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .executes(VehicleBlueprintCommands::info)))
                        .then(Commands.literal("delete")
                                .then(Commands.argument("id", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .executes(VehicleBlueprintCommands::delete)))));
    }

    private static int create(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final String name = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "name").trim();

        final VehicleBlueprint blueprint;
        try {
            blueprint = new VehicleBlueprint(UUID.randomUUID(), name, List.of());
        } catch (IllegalArgumentException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }

        final VehicleBlueprintSavedData data = VehicleBlueprintSavedData.get(player.serverLevel());
        final VehicleBlueprintRegistry.SaveResult result = data.saveBlueprint(blueprint, player.getUUID());
        if (result != VehicleBlueprintRegistry.SaveResult.CREATED) {
            context.getSource().sendFailure(Component.literal("Не удалось сохранить чертёж: " + result.name()));
            return 0;
        }

        context.getSource().sendSuccess(
                () -> Component.literal("Чертёж создан: " + blueprint.name() + " (ID: " + blueprint.id() + ")"),
                false
        );
        return 1;
    }

    private static int list(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final List<VehicleBlueprintRegistry.BlueprintRecord> records =
                VehicleBlueprintSavedData.get(player.serverLevel()).listOwnedBy(player.getUUID());

        if (records.isEmpty()) {
            context.getSource().sendSuccess(
                    () -> Component.literal("У тебя пока нет сохранённых чертежей. Создай первый: /orbital blueprint create Starter Rocket"),
                    false
            );
            return 0;
        }

        context.getSource().sendSuccess(
                () -> Component.literal("Твои чертежи (" + records.size() + "):"),
                false
        );
        for (final VehicleBlueprintRegistry.BlueprintRecord record : records) {
            context.getSource().sendSuccess(
                    () -> Component.literal(record.blueprint().name()
                            + " — " + record.blueprint().parts().size()
                            + " деталей — ID: " + record.blueprint().id()),
                    false
            );
        }
        return records.size();
    }

    private static int info(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final UUID id = parseId(context);
        if (id == null) {
            context.getSource().sendFailure(Component.literal("Неверный UUID чертежа."));
            return 0;
        }

        final VehicleBlueprintRegistry.BlueprintRecord record =
                VehicleBlueprintSavedData.get(player.serverLevel()).find(id).orElse(null);
        if (record == null || !record.ownerId().equals(player.getUUID())) {
            context.getSource().sendFailure(Component.literal("Чертёж не найден или принадлежит другому игроку."));
            return 0;
        }

        context.getSource().sendSuccess(
                () -> Component.literal("Чертёж: " + record.blueprint().name()
                        + " | Деталей: " + record.blueprint().parts().size()
                        + " | ID: " + record.blueprint().id()),
                false
        );
        return 1;
    }

    private static int delete(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final UUID id = parseId(context);
        if (id == null) {
            context.getSource().sendFailure(Component.literal("Неверный UUID чертежа."));
            return 0;
        }

        final boolean deleted = VehicleBlueprintSavedData.get(player.serverLevel())
                .deleteBlueprint(id, player.getUUID());
        if (!deleted) {
            context.getSource().sendFailure(Component.literal("Чертёж не найден или принадлежит другому игроку."));
            return 0;
        }

        context.getSource().sendSuccess(() -> Component.literal("Чертёж удалён."), false);
        return 1;
    }

    private static UUID parseId(final CommandContext<CommandSourceStack> context) {
        final String value = com.mojang.brigadier.arguments.StringArgumentType.getString(context, "id");
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
