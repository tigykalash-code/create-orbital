package dev.tigykalash.createorbital.vehicle;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.tigykalash.createorbital.network.BlueprintSyncPayload;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.greedyString;
import static com.mojang.brigadier.arguments.StringArgumentType.word;

/**
 * Expanded server-authoritative blueprint editor commands. These are a
 * functional editing surface until the graphical Vehicle Assembly Building
 * screen is introduced.
 */
public final class VehicleBlueprintEditCommands {
    private VehicleBlueprintEditCommands() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VehicleBlueprintEditCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(final RegisterCommandsEvent event) {
        final var show = Commands.literal("show")
                .then(Commands.argument("id", word())
                        .executes(VehicleBlueprintEditCommands::show));

        final var remove = Commands.literal("remove")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .executes(VehicleBlueprintEditCommands::remove)))));

        final var removeGroup = Commands.literal("remove-group")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("positions", greedyString())
                                .executes(VehicleBlueprintEditCommands::removeGroup)));

        final var move = Commands.literal("move")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .then(Commands.argument("toX", integer(-64, 64))
                                                        .then(Commands.argument("toY", integer(-64, 64))
                                                                .then(Commands.argument("toZ", integer(-64, 64))
                                                                        .executes(VehicleBlueprintEditCommands::move))))))));

        final var translate = Commands.literal("translate")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("dx", integer(-128, 128))
                                .then(Commands.argument("dy", integer(-128, 128))
                                        .then(Commands.argument("dz", integer(-128, 128))
                                                .then(Commands.argument("positions", greedyString())
                                                        .executes(VehicleBlueprintEditCommands::translate))))));

        final var duplicateGroup = Commands.literal("duplicate-group")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("dx", integer(-128, 128))
                                .then(Commands.argument("dy", integer(-128, 128))
                                        .then(Commands.argument("dz", integer(-128, 128))
                                                .then(Commands.argument("positions", greedyString())
                                                        .executes(VehicleBlueprintEditCommands::duplicateGroup))))));

        final var mirrorGroup = Commands.literal("mirror-group")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("axis", word())
                                .then(Commands.argument("pivotX", integer(-64, 64))
                                        .then(Commands.argument("pivotY", integer(-64, 64))
                                                .then(Commands.argument("pivotZ", integer(-64, 64))
                                                        .then(Commands.argument("positions", greedyString())
                                                                .executes(VehicleBlueprintEditCommands::mirrorGroup)))))));

        final var facing = Commands.literal("facing")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .then(Commands.argument("direction", word())
                                                        .executes(VehicleBlueprintEditCommands::facing))))));

        final var roll = Commands.literal("roll")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .then(Commands.argument("degrees", integer(0, 270))
                                                        .executes(VehicleBlueprintEditCommands::roll))))));

        final var stage = Commands.literal("stage")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .then(Commands.argument("stage", integer(0, 7))
                                                        .executes(VehicleBlueprintEditCommands::stage))))));

        final var stageGroup = Commands.literal("stage-group")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("stage", integer(0, 7))
                                .then(Commands.argument("positions", greedyString())
                                        .executes(VehicleBlueprintEditCommands::stageGroup))));

        final var rotateGroup = Commands.literal("rotate-group")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("turns", integer(-3, 3))
                                .then(Commands.argument("pivotX", integer(-64, 64))
                                        .then(Commands.argument("pivotY", integer(-64, 64))
                                                .then(Commands.argument("pivotZ", integer(-64, 64))
                                                        .then(Commands.argument("positions", greedyString())
                                                                .executes(VehicleBlueprintEditCommands::rotateGroup)))))));

        final var thrustLimit = Commands.literal("thrust-limit")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .then(Commands.argument("percent", integer(0, 100))
                                                        .executes(VehicleBlueprintEditCommands::thrustLimit))))));

        final var fuelFill = Commands.literal("fuel-fill")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .then(Commands.argument("percent", integer(0, 100))
                                                        .executes(VehicleBlueprintEditCommands::fuelFill))))));

        final var separationDelay = Commands.literal("separation-delay")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .then(Commands.argument("ticks", integer(0, 200))
                                                        .executes(VehicleBlueprintEditCommands::separationDelay))))));

        final var rename = Commands.literal("rename")
                .then(Commands.argument("id", word())
                        .then(Commands.argument("name", greedyString())
                                .executes(VehicleBlueprintEditCommands::rename)));

        final var clear = Commands.literal("clear")
                .then(Commands.argument("id", word())
                        .executes(VehicleBlueprintEditCommands::clear));

        final var starterTemplate = Commands.literal("template")
                .then(Commands.literal("starter")
                        .then(Commands.argument("name", greedyString())
                                .executes(VehicleBlueprintEditCommands::starterTemplate)));

        final var blueprint = Commands.literal("blueprint")
                .then(show)
                .then(remove)
                .then(removeGroup)
                .then(duplicateGroup)
                .then(mirrorGroup)
                .then(move)
                .then(translate)
                .then(facing)
                .then(roll)
                .then(thrustLimit)
                .then(fuelFill)
                .then(separationDelay)
                .then(stage)
                .then(stageGroup)
                .then(rotateGroup)
                .then(rename)
                .then(clear)
                .then(starterTemplate);

        event.getDispatcher().register(Commands.literal("orbital").then(blueprint));
    }

    private static int show(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final VehicleBlueprint blueprint = ownedBlueprint(player, getString(context, "id"));
        if (blueprint == null) {
            return fail(context, "Чертёж не найден или принадлежит другому игроку.");
        }

        context.getSource().sendSuccess(
                () -> Component.literal("Конструкция: " + blueprint.name() + " (" + blueprint.parts().size() + " деталей)"),
                false
        );
        for (int i = 0; i < blueprint.parts().size(); i++) {
            final int index = i;
            final VehicleBlueprint.PartPlacement part = blueprint.parts().get(i);
            context.getSource().sendSuccess(
                    () -> Component.literal("#" + (index + 1) + " " + part.componentId()
                            + " @ " + part.localPosition().x() + " " + part.localPosition().y() + " "
                            + part.localPosition().z() + " | " + part.facing() + " | крен "
                            + part.rollDegrees() + "° | ступень " + part.stageIndex()
                            + " | тяга " + part.thrustLimitPercent() + "%"
                            + " | топливо " + part.fuelFillPercent() + "%"
                            + " | задержка " + part.separationDelayTicks() + " тиков"),
                    false
            );
        }
        return blueprint.parts().size();
    }

    private static int remove(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return edit(context, blueprint -> VehicleBlueprintEditor.remove(
                blueprint, position(context)
        ), "Компонент удалён.");
    }

    private static int removeGroup(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final List<BlueprintPosition> positions = new java.util.ArrayList<>();
        try {
            for (String entry : getString(context, "positions").split(";")) {
                String[] xyz = entry.trim().split(",");
                if (xyz.length != 3) throw new IllegalArgumentException("Positions must use x,y,z;x,y,z format.");
                positions.add(new BlueprintPosition(Integer.parseInt(xyz[0].trim()),
                        Integer.parseInt(xyz[1].trim()), Integer.parseInt(xyz[2].trim())));
            }
            if (positions.size() > VehicleBlueprintEditor.MAX_PARTS) {
                throw new IllegalArgumentException("Too many selected components.");
            }
        } catch (NumberFormatException exception) {
            return fail(context, "Invalid group position coordinates.");
        } catch (IllegalArgumentException exception) {
            return fail(context, exception.getMessage());
        }
        return edit(context, blueprint -> VehicleBlueprintEditor.removeGroup(blueprint, positions),
                "Выбранная группа компонентов удалена атомарно.");
    }

    private static int mirrorGroup(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final List<BlueprintPosition> positions = new java.util.ArrayList<>();
        try {
            for (String entry : getString(context, "positions").split(";")) {
                String[] xyz = entry.trim().split(",");
                if (xyz.length != 3) throw new IllegalArgumentException("Positions must use x,y,z;x,y,z format.");
                positions.add(new BlueprintPosition(Integer.parseInt(xyz[0].trim()),
                        Integer.parseInt(xyz[1].trim()), Integer.parseInt(xyz[2].trim())));
            }
            if (positions.size() > VehicleBlueprintEditor.MAX_PARTS) {
                throw new IllegalArgumentException("Too many selected components.");
            }
        } catch (NumberFormatException exception) {
            return fail(context, "Invalid group position coordinates.");
        } catch (IllegalArgumentException exception) {
            return fail(context, exception.getMessage());
        }
        final String axis = getString(context, "axis");
        final BlueprintPosition pivot = new BlueprintPosition(getInteger(context, "pivotX"),
                getInteger(context, "pivotY"), getInteger(context, "pivotZ"));
        return edit(context, blueprint -> VehicleBlueprintEditor.mirrorGroup(
                blueprint, positions, pivot, axis), "Группа деталей отражена относительно опоры.");
    }

    private static int duplicateGroup(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final List<BlueprintPosition> positions = new java.util.ArrayList<>();
        try {
            for (String entry : getString(context, "positions").split(";")) {
                String[] xyz = entry.trim().split(",");
                if (xyz.length != 3) throw new IllegalArgumentException("Positions must use x,y,z;x,y,z format.");
                positions.add(new BlueprintPosition(Integer.parseInt(xyz[0].trim()),
                        Integer.parseInt(xyz[1].trim()), Integer.parseInt(xyz[2].trim())));
            }
            if (positions.size() > VehicleBlueprintEditor.MAX_PARTS) {
                throw new IllegalArgumentException("Too many selected components.");
            }
        } catch (NumberFormatException exception) {
            return fail(context, "Invalid group position coordinates.");
        } catch (IllegalArgumentException exception) {
            return fail(context, exception.getMessage());
        }
        final int dx = getInteger(context, "dx");
        final int dy = getInteger(context, "dy");
        final int dz = getInteger(context, "dz");
        return edit(context, blueprint -> VehicleBlueprintEditor.duplicateGroup(
                blueprint, positions, dx, dy, dz), "Копия группы компонентов создана.");
    }

    private static int move(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final BlueprintPosition from = position(context);
        final BlueprintPosition to = new BlueprintPosition(
                getInteger(context, "toX"), getInteger(context, "toY"), getInteger(context, "toZ")
        );
        return edit(context, blueprint -> VehicleBlueprintEditor.move(blueprint, from, to), "Компонент перемещён.");
    }

    private static int translate(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final List<BlueprintPosition> positions = new java.util.ArrayList<>();
        try {
            for (String entry : getString(context, "positions").split(";")) {
                String[] xyz = entry.trim().split(",");
                if (xyz.length != 3) throw new IllegalArgumentException("Positions must use x,y,z;x,y,z format.");
                positions.add(new BlueprintPosition(Integer.parseInt(xyz[0].trim()),
                        Integer.parseInt(xyz[1].trim()), Integer.parseInt(xyz[2].trim())));
            }
            if (positions.size() > VehicleBlueprintEditor.MAX_PARTS) throw new IllegalArgumentException("Too many selected components.");
        } catch (NumberFormatException exception) { return fail(context, "Invalid group position coordinates."); }
        catch (IllegalArgumentException exception) { return fail(context, exception.getMessage()); }
        final int dx = getInteger(context, "dx"), dy = getInteger(context, "dy"), dz = getInteger(context, "dz");
        return edit(context, blueprint -> VehicleBlueprintEditor.translateGroup(blueprint, positions, dx, dy, dz),
                "Группа деталей перемещена атомарно.");
    }
    private static int facing(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final VehicleFacing direction;
        try {
            direction = VehicleFacing.valueOf(getString(context, "direction").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            return fail(context, "Неизвестное направление. Доступны north/south/east/west/up/down.");
        }
        return edit(context, blueprint -> VehicleBlueprintEditor.setFacing(
                blueprint, position(context), direction
        ), "Направление компонента изменено.");
    }

    private static int roll(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return edit(context, blueprint -> VehicleBlueprintEditor.setRoll(
                blueprint, position(context), getInteger(context, "degrees")
        ), "Крен компонента изменён.");
    }

    private static int thrustLimit(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final int percent = getInteger(context, "percent");
        return edit(context, blueprint -> VehicleBlueprintEditor.setThrustLimit(
                blueprint, position(context), percent), "Настройки компонента: предел тяги установлен на " + percent + "%.");
    }

    private static int fuelFill(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final int percent = getInteger(context, "percent");
        return edit(context, blueprint -> VehicleBlueprintEditor.setFuelFill(
                blueprint, position(context), percent), "Настройки компонента: заполнение бака установлено на " + percent + "%.");
    }

    private static int separationDelay(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final int ticks = getInteger(context, "ticks");
        return edit(context, blueprint -> VehicleBlueprintEditor.setSeparationDelay(
                blueprint, position(context), ticks), "Настройки компонента: задержка разделения установлена на " + ticks + " тиков.");
    }

    private static int stage(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return edit(context, blueprint -> VehicleBlueprintEditor.setStage(
                blueprint, position(context), getInteger(context, "stage")
        ), "Ступень компонента изменена.");
    }

    private static int stageGroup(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final List<BlueprintPosition> positions = new java.util.ArrayList<>();
        try {
            for (String entry : getString(context, "positions").split(";")) {
                String[] xyz = entry.trim().split(",");
                if (xyz.length != 3) throw new IllegalArgumentException("Positions must use x,y,z;x,y,z format.");
                positions.add(new BlueprintPosition(Integer.parseInt(xyz[0].trim()),
                        Integer.parseInt(xyz[1].trim()), Integer.parseInt(xyz[2].trim())));
            }
            if (positions.size() > VehicleBlueprintEditor.MAX_PARTS) {
                throw new IllegalArgumentException("Too many selected components.");
            }
        } catch (NumberFormatException exception) {
            return fail(context, "Invalid group position coordinates.");
        } catch (IllegalArgumentException exception) {
            return fail(context, exception.getMessage());
        }
        final int stageIndex = getInteger(context, "stage");
        return edit(context, blueprint -> VehicleBlueprintEditor.setStageGroup(blueprint, positions, stageIndex),
                "Ступень назначена выбранной группе деталей.");
    }

    private static int rotateGroup(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final List<BlueprintPosition> positions = new java.util.ArrayList<>();
        try {
            for (String entry : getString(context, "positions").split(";")) {
                String[] xyz = entry.trim().split(",");
                if (xyz.length != 3) throw new IllegalArgumentException("Positions must use x,y,z;x,y,z format.");
                positions.add(new BlueprintPosition(Integer.parseInt(xyz[0].trim()),
                        Integer.parseInt(xyz[1].trim()), Integer.parseInt(xyz[2].trim())));
            }
            if (positions.size() > VehicleBlueprintEditor.MAX_PARTS) {
                throw new IllegalArgumentException("Too many selected components.");
            }
        } catch (NumberFormatException exception) {
            return fail(context, "Invalid group position coordinates.");
        } catch (IllegalArgumentException exception) {
            return fail(context, exception.getMessage());
        }
        final int turns = getInteger(context, "turns");
        final BlueprintPosition pivot = new BlueprintPosition(getInteger(context, "pivotX"),
                getInteger(context, "pivotY"), getInteger(context, "pivotZ"));
        return edit(context, blueprint -> VehicleBlueprintEditor.rotateGroupAroundY(
                blueprint, positions, pivot, turns), "Группа деталей повёрнута вокруг опорной детали.");
    }

    private static int rename(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final String name = getString(context, "name").trim();
        return edit(context,
                blueprint -> new VehicleBlueprint(blueprint.id(), name, blueprint.parts()),
                "Название чертежа сохранено.");
    }

    private static int clear(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return edit(context, VehicleBlueprintEditor::clear, "Чертёж очищен.");
    }

    private static int starterTemplate(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final String name = getString(context, "name").trim();
        final VehicleBlueprint blueprint;
        try {
            blueprint = new VehicleBlueprint(UUID.randomUUID(), name, List.of(
                    part(VehiclePartCatalog.COMMAND_MODULE, 0, 5, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.PAYLOAD_BAY, 0, 4, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.FUSELAGE, 0, 3, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.CREATE_FLUID_TANK, 0, 2, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.CREATE_FLUID_TANK, 0, 1, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.PROPULSION_THRUSTER, 0, 0, 0, VehicleFacing.DOWN, 0),
                    part(VehiclePartCatalog.PROPULSION_RCS_THRUSTER, 1, 2, 0, VehicleFacing.EAST, 0),
                    part(VehiclePartCatalog.PROPULSION_RCS_THRUSTER, -1, 2, 0, VehicleFacing.WEST, 0)
            ));
        } catch (IllegalArgumentException exception) {
            return fail(context, exception.getMessage());
        }
        final VehicleBlueprintRegistry.SaveResult saved =
                VehicleBlueprintSavedData.get(player.serverLevel()).saveBlueprint(blueprint, player.getUUID());
        if (saved != VehicleBlueprintRegistry.SaveResult.CREATED) {
            return fail(context, "Не удалось создать шаблон: " + saved.name());
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Стартовый чертёж создан: " + blueprint.name() + " | ID: " + blueprint.id()
                        + ". Посмотреть: /orbital blueprint show " + blueprint.id()),
                false
        );
        return 1;
    }

    private static VehicleBlueprint.PartPlacement part(
            final ComponentId id, final int x, final int y, final int z,
            final VehicleFacing facing, final int stage
    ) {
        return new VehicleBlueprint.PartPlacement(id, new BlueprintPosition(x, y, z), facing, stage);
    }

    @FunctionalInterface
    private interface BlueprintChange {
        VehicleBlueprint apply(VehicleBlueprint blueprint);
    }

    private static int edit(
            final CommandContext<CommandSourceStack> context,
            final BlueprintChange change,
            final String successMessage
    ) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final VehicleBlueprint original = ownedBlueprint(player, getString(context, "id"));
        if (original == null) {
            return fail(context, "Чертёж не найден или принадлежит другому игроку.");
        }

        final VehicleBlueprint updated;
        try {
            updated = change.apply(original);
            final VehicleBlueprintRegistry.SaveResult saved =
                    VehicleBlueprintSavedData.get(player.serverLevel()).saveBlueprint(updated, player.getUUID());
            if (saved != VehicleBlueprintRegistry.SaveResult.UPDATED) {
                BlueprintSyncPayload.sendBlueprintToPlayer(player, original,
                        "Изменение не сохранено; восстановлена последняя серверная версия.");
                return fail(context, "Не удалось сохранить изменения: " + saved.name());
            }
        } catch (IllegalArgumentException exception) {
            BlueprintSyncPayload.sendBlueprintToPlayer(player, original,
                    "Изменение отменено; восстановлена последняя серверная версия.");
            return fail(context, exception.getMessage());
        }

        context.getSource().sendSuccess(() -> Component.literal(successMessage), false);
        BlueprintSyncPayload.sendBlueprintToPlayer(player, updated, successMessage);
        return 1;
    }

    private static VehicleBlueprint ownedBlueprint(final ServerPlayer player, final String rawId) {
        final UUID id;
        try {
            id = UUID.fromString(rawId);
        } catch (IllegalArgumentException exception) {
            return null;
        }
        final VehicleBlueprintRegistry.BlueprintRecord record =
                VehicleBlueprintSavedData.get(player.serverLevel()).find(id).orElse(null);
        return record != null && record.ownerId().equals(player.getUUID()) ? record.blueprint() : null;
    }

    private static BlueprintPosition position(final CommandContext<CommandSourceStack> context) {
        return new BlueprintPosition(
                getInteger(context, "x"),
                getInteger(context, "y"),
                getInteger(context, "z")
        );
    }

    private static int fail(final CommandContext<CommandSourceStack> context, final String message) {
        context.getSource().sendFailure(Component.literal(message));
        if (context.getSource().getEntity() instanceof ServerPlayer player) {
            VehicleBlueprint current = null;
            try {
                current = ownedBlueprint(player, getString(context, "id"));
            } catch (IllegalArgumentException ignored) {
                // Commands without an ID (for example template creation) only
                // update the editor's status line.
            }
            if (current != null) {
                BlueprintSyncPayload.sendBlueprintToPlayer(player, current, message);
            } else {
                BlueprintSyncPayload.sendEditorMessage(player, message);
            }
        }
        return 0;
    }
}
