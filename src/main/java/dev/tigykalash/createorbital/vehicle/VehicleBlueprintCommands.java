package dev.tigykalash.createorbital.vehicle;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.tigykalash.createorbital.network.BlueprintSyncPayload;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.greedyString;
import static com.mojang.brigadier.arguments.StringArgumentType.word;

/** Temporary command interface for testing the server-side blueprint workflow and external capabilities. */
public final class VehicleBlueprintCommands {
    private VehicleBlueprintCommands() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(VehicleBlueprintCommands::onRegisterCommands);
    }

    private static void onRegisterCommands(final RegisterCommandsEvent event) {
        final var addArguments = Commands.argument("id", word())
                .then(Commands.argument("component", word())
                        .then(Commands.argument("x", integer(-64, 64))
                                .then(Commands.argument("y", integer(-64, 64))
                                        .then(Commands.argument("z", integer(-64, 64))
                                                .then(Commands.argument("facing", word())
                                                        .then(Commands.argument("stage", integer(0, 7))
                                                                .executes(VehicleBlueprintCommands::addPart)))))));

        final var blueprintCommands = Commands.literal("blueprint")
                .then(Commands.literal("create")
                        .then(Commands.argument("name", greedyString())
                                .executes(VehicleBlueprintCommands::create)))
                .then(Commands.literal("list").executes(VehicleBlueprintCommands::list))
                .then(Commands.literal("info")
                        .then(Commands.argument("id", word()).executes(VehicleBlueprintCommands::info)))
                .then(Commands.literal("delete")
                        .then(Commands.argument("id", word()).executes(VehicleBlueprintCommands::delete)))
                .then(Commands.literal("copy")
                        .then(Commands.argument("id", word())
                                .then(Commands.argument("name", greedyString())
                                        .executes(VehicleBlueprintCommands::copy))))
                .then(Commands.literal("add").then(addArguments))
                .then(Commands.literal("validate")
                        .then(Commands.argument("id", word()).executes(VehicleBlueprintCommands::validate)))
                .then(Commands.literal("stages")
                        .then(Commands.argument("id", word()).executes(VehicleBlueprintCommands::stages)))
                .then(Commands.literal("structure")
                        .then(Commands.argument("id", word()).executes(VehicleBlueprintCommands::structure)))
                .then(Commands.literal("connections")
                        .then(Commands.argument("id", word()).executes(VehicleBlueprintCommands::connections)));

        event.getDispatcher().register(Commands.literal("orbital")
                .then(Commands.literal("parts").executes(VehicleBlueprintCommands::listParts))
                .then(Commands.literal("tank")
                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .executes(VehicleBlueprintCommands::inspectTank)))
                .then(blueprintCommands));
    }

    private static int listParts(final CommandContext<CommandSourceStack> context) {
        context.getSource().sendSuccess(() -> Component.literal("Каталог деталей Create: Orbital:"), false);
        for (final VehiclePartDefinition definition : VehiclePartCatalog.sortedDefinitions()) {
            final String fuelText = definition.category() == VehiclePartCategory.FUEL_TANK
                    ? (definition.hasDynamicFuelCapacity()
                            ? " | ёмкость: считывается из бака"
                            : " | топливо: " + definition.fuelCapacityUnits())
                    : "";
            context.getSource().sendSuccess(
                    () -> Component.literal(definition.id()
                            + " | " + definition.category()
                            + " | масса: " + definition.dryMassUnits()
                            + fuelText),
                    false
            );
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Внешние блоки используют свои модели и текстуры; Orbital не создаёт им копии."),
                false
        );
        return VehiclePartCatalog.definitions().size();
    }

    private static int inspectTank(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final BlockPos position = BlockPosArgument.getLoadedBlockPos(context, "pos");
        final var snapshot = FluidTankCapabilityReader.read(player.level(), position, null);
        if (snapshot.isEmpty()) {
            context.getSource().sendFailure(Component.literal(
                    "По этой позиции не найден доступный FluidHandler. Проверь, что бак загружен и имеет Fluid capability."
            ));
            return 0;
        }

        final FluidSourceSnapshot fluidSource = snapshot.orElseThrow();
        context.getSource().sendSuccess(
                () -> Component.literal("Жидкостная система на " + position.toShortString()
                        + ": " + fluidSource.totalAmountMb() + " / "
                        + fluidSource.totalCapacityMb() + " mB; отсеков: "
                        + fluidSource.compartments().size()),
                false
        );
        for (final FluidSourceSnapshot.TankCompartment compartment : fluidSource.compartments()) {
            final String fluidName = compartment.isEmpty() ? "пусто" : compartment.fluidId();
            context.getSource().sendSuccess(
                    () -> Component.literal(fluidName + " — " + compartment.amountMb()
                            + " / " + compartment.capacityMb() + " mB"),
                    false
            );
        }
        return 1;
    }

    private static int create(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final String name = getString(context, "name").trim();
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
                    () -> Component.literal("Пока нет чертежей. Создай первый: /orbital blueprint create Starter Rocket"),
                    false
            );
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Твои чертежи (" + records.size() + "):"), false);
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
        final VehicleBlueprintRegistry.BlueprintRecord record = getOwnedRecord(player, id);
        if (record == null) {
            context.getSource().sendFailure(Component.literal("Чертёж не найден или принадлежит другому игроку."));
            return 0;
        }

        final VehicleBlueprintValidator.Report report =
                VehicleBlueprintValidator.validate(record.blueprint(), VehiclePartCatalog.definitions());
        context.getSource().sendSuccess(
                () -> Component.literal("Чертёж: " + record.blueprint().name()
                        + " | Деталей: " + record.blueprint().parts().size()
                        + " | Сухая масса: " + report.dryMassUnits()
                        + " | Статическая ёмкость топлива: " + report.fuelCapacityUnits()
                        + " | Внешние баки читаются отдельно | ID: " + record.blueprint().id()),
                false
        );
        return 1;
    }

    private static int addPart(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final UUID id = parseId(context);
        if (id == null) {
            context.getSource().sendFailure(Component.literal("Неверный UUID чертежа."));
            BlueprintSyncPayload.sendEditorMessage(player, "Неверный UUID чертежа.");
            return 0;
        }

        final VehicleBlueprintSavedData data = VehicleBlueprintSavedData.get(player.serverLevel());
        final VehicleBlueprintRegistry.BlueprintRecord record = getOwnedRecord(player, id);
        if (record == null) {
            context.getSource().sendFailure(Component.literal("Чертёж не найден или принадлежит другому игроку."));
            BlueprintSyncPayload.sendEditorMessage(player, "Чертёж не найден или нет доступа.");
            return 0;
        }

        final VehiclePartDefinition definition = VehiclePartCatalog.findByAlias(getString(context, "component"))
                .orElse(null);
        final VehicleFacing facing;
        try {
            facing = VehicleFacing.valueOf(getString(context, "facing").toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            context.getSource().sendFailure(Component.literal("Неизвестное направление. Используй north/south/east/west/up/down."));
            BlueprintSyncPayload.sendBlueprintToPlayer(player, record.blueprint(), "Некорректное направление; восстановлена серверная версия.");
            return 0;
        }

        if (definition == null) {
            context.getSource().sendFailure(Component.literal("Неизвестная деталь. Используй /orbital parts для списка коротких имён."));
            BlueprintSyncPayload.sendBlueprintToPlayer(player, record.blueprint(), "Компонент не найден в каталоге.");
            return 0;
        }

        final List<VehicleBlueprint.PartPlacement> updatedParts = new ArrayList<>(record.blueprint().parts());
        updatedParts.add(new VehicleBlueprint.PartPlacement(
                definition.id(),
                new BlueprintPosition(
                        getInteger(context, "x"),
                        getInteger(context, "y"),
                        getInteger(context, "z")
                ),
                facing,
                getInteger(context, "stage")
        ));

        final VehicleBlueprint updated = new VehicleBlueprint(
                record.blueprint().id(),
                record.blueprint().name(),
                updatedParts
        );
        final VehicleBlueprintRegistry.SaveResult result = data.saveBlueprint(updated, player.getUUID());
        if (result != VehicleBlueprintRegistry.SaveResult.UPDATED) {
            context.getSource().sendFailure(Component.literal("Не удалось добавить деталь: " + result.name()));
            BlueprintSyncPayload.sendBlueprintToPlayer(player, record.blueprint(),
                    "Деталь не добавлена; восстановлена последняя серверная версия.");
            return 0;
        }

        context.getSource().sendSuccess(
                () -> Component.literal("Добавлена " + definition.id()
                        + " в чертёж " + updated.name()
                        + " на координаты " + getInteger(context, "x") + ", "
                        + getInteger(context, "y") + ", " + getInteger(context, "z")
                        + "; ступень " + getInteger(context, "stage") + "."),
                false
        );
        BlueprintSyncPayload.sendBlueprintToPlayer(player, updated, "Компонент добавлен и сохранён.");
        return 1;
    }

    private static int validate(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final UUID id = parseId(context);
        if (id == null) {
            context.getSource().sendFailure(Component.literal("Неверный UUID чертежа."));
            return 0;
        }
        final VehicleBlueprintRegistry.BlueprintRecord record = getOwnedRecord(player, id);
        if (record == null) {
            context.getSource().sendFailure(Component.literal("Чертёж не найден или принадлежит другому игроку."));
            return 0;
        }

        final VehicleBlueprintValidator.Report report =
                VehicleBlueprintValidator.validate(record.blueprint(), VehiclePartCatalog.definitions());
        context.getSource().sendSuccess(
                () -> Component.literal((report.valid() ? "Чертёж прошёл проверку." : "В чертеже найдены проблемы.")
                        + " Деталей: " + report.partCount()
                        + "; ступеней: " + report.stageCount()
                        + "; сухая масса: " + report.dryMassUnits()
                        + "; статическая ёмкость: " + report.fuelCapacityUnits()
                        + "; внешние баки читаются через /orbital tank <x y z>."),
                false
        );
        for (final String error : report.errors()) {
            context.getSource().sendFailure(Component.literal("• " + error));
        }
        return report.valid() ? 1 : 0;
    }

    private static int stages(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final UUID id = parseId(context);
        if (id == null) {
            context.getSource().sendFailure(Component.literal("Неверный UUID чертежа."));
            return 0;
        }
        final VehicleBlueprintRegistry.BlueprintRecord record = getOwnedRecord(player, id);
        if (record == null) {
            context.getSource().sendFailure(Component.literal("Чертёж не найден или принадлежит другому игроку."));
            return 0;
        }

        final List<VehicleBlueprintStageAnalyzer.StageSummary> summaries =
                VehicleBlueprintStageAnalyzer.analyze(record.blueprint(), VehiclePartCatalog.definitions());
        if (summaries.isEmpty()) {
            context.getSource().sendFailure(Component.literal("В чертеже пока нет ступеней."));
            return 0;
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Состав ступеней ракеты «" + record.blueprint().name() + "»:"),
                false
        );
        for (final VehicleBlueprintStageAnalyzer.StageSummary summary : summaries) {
            final String dynamicTankText = summary.hasDynamicTank() ? " | есть бак с динамической ёмкостью" : "";
            context.getSource().sendSuccess(
                    () -> Component.literal("Ступень " + summary.stageIndex()
                            + ": деталей " + summary.partCount()
                            + ", двигателей " + summary.engineCount()
                            + ", баков " + summary.tankCount()
                            + ", разделителей " + summary.decouplerCount()
                            + ", сухая масса " + summary.dryMassUnits()
                            + ", статическая ёмкость " + summary.fuelCapacityUnits()
                            + dynamicTankText),
                    false
            );
        }
        return summaries.size();
    }

    private static int structure(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final UUID id = parseId(context);
        if (id == null) {
            context.getSource().sendFailure(Component.literal("Неверный UUID чертежа."));
            return 0;
        }
        final VehicleBlueprintRegistry.BlueprintRecord record = getOwnedRecord(player, id);
        if (record == null) {
            context.getSource().sendFailure(Component.literal("Чертёж не найден или принадлежит другому игроку."));
            return 0;
        }

        final VehicleBlueprintStructureAnalyzer.Report report =
                VehicleBlueprintStructureAnalyzer.analyze(record.blueprint());
        context.getSource().sendSuccess(
                () -> Component.literal("Структурный анализ «" + record.blueprint().name() + "»: "
                        + report.connectedGroupCount() + " связных групп; деталей вне главной группы: "
                        + report.detachedPartCount() + "."),
                false
        );
        if (report.connectedGroupCount() > 1) {
            context.getSource().sendFailure(Component.literal(
                    "Найдены отдельные группы деталей. Проверь координаты и соединения по граням блоков."));
            for (final VehicleBlueprintStructureAnalyzer.GroupSummary group : report.groups()) {
                context.getSource().sendSuccess(
                        () -> Component.literal("Группа " + group.groupIndex() + ": "
                                + group.partCount() + " деталей; пример координаты "
                                + group.examplePosition().x() + ", "
                                + group.examplePosition().y() + ", "
                                + group.examplePosition().z()),
                        false
                );
            }
        } else {
            context.getSource().sendSuccess(
                    () -> Component.literal("Все детали образуют одну группу по соседству граней."),
                    false
            );
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Это предварительная проверка координатной связности, не физическая проверка форм и креплений."),
                false
        );
        return report.connectedGroupCount();
    }

    private static int connections(final CommandContext<CommandSourceStack> context)
            throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final UUID id = parseId(context);
        if (id == null) {
            context.getSource().sendFailure(Component.literal("Неверный UUID чертежа."));
            return 0;
        }
        final VehicleBlueprintRegistry.BlueprintRecord record = getOwnedRecord(player, id);
        if (record == null) {
            context.getSource().sendFailure(Component.literal(
                    "Чертёж не найден или принадлежит другому игроку."));
            return 0;
        }

        final VehicleBlueprintConnectionAnalyzer.Report report =
                VehicleBlueprintConnectionAnalyzer.analyze(record.blueprint());
        context.getSource().sendSuccess(() -> Component.literal(
                "Проверка стыков «" + record.blueprint().name() + "»: "
                        + report.structuralConnectionCount() + " структурных соединений, "
                        + report.propellantConnectionCount() + " топливных интерфейсов, "
                        + report.connectedGroupCount() + " групп, "
                        + report.unmatchedContacts().size() + " несовпадающих контактов."),
                false);

        for (final VehicleBlueprintConnectionAnalyzer.UnmatchedContact contact
                : report.unmatchedContacts().stream().limit(12).toList()) {
            final VehicleBlueprint.PartPlacement first =
                    record.blueprint().parts().get(contact.firstPartIndex());
            final VehicleBlueprint.PartPlacement second =
                    record.blueprint().parts().get(contact.secondPartIndex());
            context.getSource().sendFailure(Component.literal(
                    "Нет общего структурного стыка: " + first.componentId()
                            + " " + first.localPosition() + " (" + contact.directionFromFirst() + ") ↔ "
                            + second.componentId() + " " + second.localPosition() + "."));
        }
        if (report.unmatchedContacts().size() > 12) {
            context.getSource().sendSuccess(() -> Component.literal(
                    "И ещё " + (report.unmatchedContacts().size() - 12)
                            + " несовпадающих контактов; подробности доступны в отчёте редактора."),
                    false);
        }
        if (report.duplicatePositionCount() > 0) {
            context.getSource().sendFailure(Component.literal(
                    "Занято несколько одинаковых координат: " + report.duplicatePositionCount() + "."));
        }
        context.getSource().sendSuccess(() -> Component.literal(
                "Порты — логическая модель конструктора на сетке 1×1; реальные формы блоков "
                        + "и возможности физической сборки здесь пока не проверяются."),
                false);
        return report.structuralConnectionCount();
    }

    private static VehicleBlueprintRegistry.BlueprintRecord getOwnedRecord(
            final ServerPlayer player,
            final UUID blueprintId
    ) {
        final VehicleBlueprintRegistry.BlueprintRecord record =
                VehicleBlueprintSavedData.get(player.serverLevel()).find(blueprintId).orElse(null);
        return record != null && record.ownerId().equals(player.getUUID()) ? record : null;
    }

    private static int copy(final CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        final ServerPlayer player = context.getSource().getPlayerOrException();
        final UUID sourceId = parseId(context);
        if (sourceId == null) {
            context.getSource().sendFailure(Component.literal("Неверный UUID исходного чертежа."));
            return 0;
        }
        String rawCopyName = getString(context, "name").trim()
                .replaceAll("[^\\p{L}\\p{N} _-]", "");
        if (rawCopyName.length() > 64) rawCopyName = rawCopyName.substring(0, 64).trim();
        if (rawCopyName.isBlank()) {
            context.getSource().sendFailure(Component.literal("Укажи имя копии чертежа."));
            return 0;
        }
        final String copyName = rawCopyName;
        final VehicleBlueprintRegistry.SaveResult result =
                VehicleBlueprintSavedData.get(player.serverLevel())
                        .duplicateBlueprint(sourceId, player.getUUID(), copyName);
        if (result != VehicleBlueprintRegistry.SaveResult.CREATED) {
            final String message = switch (result) {
                case NOT_OWNER -> "Исходный чертёж не найден или принадлежит другому игроку.";
                case WORLD_LIMIT_REACHED -> "В мире достигнут лимит сохранённых чертежей.";
                case TOO_MANY_PARTS -> "В исходном чертеже слишком много деталей.";
                default -> "Не удалось создать копию чертежа: " + result.name();
            };
            context.getSource().sendFailure(Component.literal(message));
            return 0;
        }
        context.getSource().sendSuccess(
                () -> Component.literal("Создана независимая копия чертежа: " + copyName), false);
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
        try {
            return UUID.fromString(getString(context, "id"));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
