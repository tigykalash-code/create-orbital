package dev.tigykalash.createorbital.network;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprint;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintRegistry;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintEditor;
import dev.tigykalash.createorbital.vehicle.BlueprintPosition;
import dev.tigykalash.createorbital.vehicle.ComponentId;
import dev.tigykalash.createorbital.vehicle.VehicleFacing;
import dev.tigykalash.createorbital.vehicle.VehiclePartCatalog;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintSavedData;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Server-authoritative create/load and transfer of saved VAB blueprints.
 * Ownership is checked on the server for every load and edit operation.
 */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class BlueprintSyncPayload {
    private static final int MAX_PARTS = 4096;

    private BlueprintSyncPayload() {
    }

    /**
     * A blank createMode requests an existing blueprint. Supported create modes
     * are "empty" and "starter"; the server creates, saves and returns the new
     * blueprint in one round trip so the editor immediately receives its UUID.
     */
    public record Request(String blueprintId, String createMode, String blueprintName)
            implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "blueprint_request"));
        public static final StreamCodec<ByteBuf, Request> STREAM_CODEC = StreamCodec.of(
                (buffer, request) -> {
                    ByteBufCodecs.STRING_UTF8.encode(buffer, request.blueprintId());
                    ByteBufCodecs.STRING_UTF8.encode(buffer, request.createMode());
                    ByteBufCodecs.STRING_UTF8.encode(buffer, request.blueprintName());
                },
                buffer -> new Request(
                        ByteBufCodecs.STRING_UTF8.decode(buffer),
                        ByteBufCodecs.STRING_UTF8.decode(buffer),
                        ByteBufCodecs.STRING_UTF8.decode(buffer)));
        public Request {
            blueprintId = blueprintId == null ? "" : blueprintId;
            createMode = createMode == null ? "" : createMode;
            blueprintName = blueprintName == null ? "" : blueprintName;
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Imports a shareable blueprint document as a new server-owned blueprint.
     * The server always assigns a fresh UUID; imported IDs cannot overwrite existing designs.
     */
    public record ImportRequest(String blueprintName, List<PartData> parts) implements CustomPacketPayload {
        public static final Type<ImportRequest> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "blueprint_import_request"));
        public static final StreamCodec<ByteBuf, ImportRequest> STREAM_CODEC = StreamCodec.of(
                (buffer, request) -> {
                    ByteBufCodecs.STRING_UTF8.encode(buffer, request.blueprintName());
                    ByteBufCodecs.VAR_INT.encode(buffer, request.parts().size());
                    for (PartData part : request.parts()) {
                        ByteBufCodecs.STRING_UTF8.encode(buffer, part.component());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.x());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.y());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.z());
                        ByteBufCodecs.STRING_UTF8.encode(buffer, part.facing());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.stage());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.rollDegrees());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.thrustLimitPercent());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.fuelFillPercent());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.separationDelayTicks());
                    }
                },
                buffer -> {
                    String name = ByteBufCodecs.STRING_UTF8.decode(buffer);
                    int count = ByteBufCodecs.VAR_INT.decode(buffer);
                    if (count < 0 || count > MAX_PARTS) {
                        throw new DecoderException("Invalid imported blueprint part count: " + count);
                    }
                    List<PartData> parts = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        parts.add(new PartData(
                                ByteBufCodecs.STRING_UTF8.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.STRING_UTF8.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer)));
                    }
                    return new ImportRequest(name, parts);
                });

        public ImportRequest {
            blueprintName = blueprintName == null ? "" : blueprintName;
            parts = List.copyOf(parts);
            if (blueprintName.length() > 64 || parts.size() > MAX_PARTS) {
                throw new IllegalArgumentException("Imported blueprint exceeds the allowed limits.");
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Replaces all components of an owned blueprint in one server transaction.
     * Used by editor undo/redo so large designs do not generate command floods.
     */
    public record ReplaceRequest(String blueprintId, List<PartData> parts) implements CustomPacketPayload {
        public static final Type<ReplaceRequest> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "blueprint_replace_request"));
        public static final StreamCodec<ByteBuf, ReplaceRequest> STREAM_CODEC = StreamCodec.of(
                (buffer, request) -> {
                    ByteBufCodecs.STRING_UTF8.encode(buffer, request.blueprintId());
                    ByteBufCodecs.VAR_INT.encode(buffer, request.parts().size());
                    for (PartData part : request.parts()) {
                        ByteBufCodecs.STRING_UTF8.encode(buffer, part.component());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.x());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.y());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.z());
                        ByteBufCodecs.STRING_UTF8.encode(buffer, part.facing());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.stage());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.rollDegrees());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.thrustLimitPercent());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.fuelFillPercent());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.separationDelayTicks());
                    }
                },
                buffer -> {
                    String id = ByteBufCodecs.STRING_UTF8.decode(buffer);
                    int count = ByteBufCodecs.VAR_INT.decode(buffer);
                    if (count < 0 || count > MAX_PARTS) {
                        throw new DecoderException("Invalid replacement blueprint part count: " + count);
                    }
                    List<PartData> parts = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        parts.add(new PartData(
                                ByteBufCodecs.STRING_UTF8.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.STRING_UTF8.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer)));
                    }
                    return new ReplaceRequest(id, parts);
                });

        public ReplaceRequest {
            blueprintId = blueprintId == null ? "" : blueprintId;
            parts = List.copyOf(parts);
            if (parts.size() > MAX_PARTS) {
                throw new IllegalArgumentException("Replacement blueprint exceeds the part limit.");
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record ListRequest() implements CustomPacketPayload {
        public static final Type<ListRequest> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "blueprint_list_request"));
        public static final StreamCodec<ByteBuf, ListRequest> STREAM_CODEC =
                StreamCodec.of((buffer, request) -> { }, buffer -> new ListRequest());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record BlueprintEntry(String id, String name, int partCount) {
    }

    public record ListSnapshot(List<BlueprintEntry> entries, String message)
            implements CustomPacketPayload {
        public static final Type<ListSnapshot> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "blueprint_list_snapshot"));
        public static final StreamCodec<ByteBuf, ListSnapshot> STREAM_CODEC = StreamCodec.of(
                (buffer, snapshot) -> {
                    ByteBufCodecs.VAR_INT.encode(buffer, snapshot.entries().size());
                    for (BlueprintEntry entry : snapshot.entries()) {
                        ByteBufCodecs.STRING_UTF8.encode(buffer, entry.id());
                        ByteBufCodecs.STRING_UTF8.encode(buffer, entry.name());
                        ByteBufCodecs.VAR_INT.encode(buffer, entry.partCount());
                    }
                    ByteBufCodecs.STRING_UTF8.encode(buffer, snapshot.message());
                },
                buffer -> {
                    int count = ByteBufCodecs.VAR_INT.decode(buffer);
                    if (count < 0 || count > 256) {
                        throw new DecoderException("Invalid blueprint list size: " + count);
                    }
                    List<BlueprintEntry> entries = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        entries.add(new BlueprintEntry(
                                ByteBufCodecs.STRING_UTF8.decode(buffer),
                                ByteBufCodecs.STRING_UTF8.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer)));
                    }
                    return new ListSnapshot(entries, ByteBufCodecs.STRING_UTF8.decode(buffer));
                });

        public ListSnapshot {
            entries = List.copyOf(entries);
            message = message == null ? "" : message;
            if (entries.size() > 256) {
                throw new IllegalArgumentException("Blueprint list exceeds the world limit.");
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record PartData(String component, int x, int y, int z, String facing, int stage, int rollDegrees,
                           int thrustLimitPercent, int fuelFillPercent, int separationDelayTicks) {
        public PartData(String component, int x, int y, int z, String facing, int stage) {
            this(component, x, y, z, facing, stage, 0, 100, 100, 0);
        }
        public PartData(String component, int x, int y, int z, String facing, int stage, int rollDegrees) {
            this(component, x, y, z, facing, stage, rollDegrees, 100, 100, 0);
        }
        public PartData {
            if (thrustLimitPercent < 0 || thrustLimitPercent > 100
                    || fuelFillPercent < 0 || fuelFillPercent > 100
                    || separationDelayTicks < 0 || separationDelayTicks > 200) {
                throw new IllegalArgumentException("Invalid component setting values in blueprint payload.");
            }
        }
    }

    public record Snapshot(String blueprintId, String blueprintName, List<PartData> parts, String message)
            implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "blueprint_snapshot"));
        public static final StreamCodec<ByteBuf, Snapshot> STREAM_CODEC = StreamCodec.of(
                (buffer, snapshot) -> {
                    ByteBufCodecs.STRING_UTF8.encode(buffer, snapshot.blueprintId());
                    ByteBufCodecs.STRING_UTF8.encode(buffer, snapshot.blueprintName());
                    ByteBufCodecs.VAR_INT.encode(buffer, snapshot.parts().size());
                    for (PartData part : snapshot.parts()) {
                        ByteBufCodecs.STRING_UTF8.encode(buffer, part.component());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.x());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.y());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.z());
                        ByteBufCodecs.STRING_UTF8.encode(buffer, part.facing());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.stage());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.rollDegrees());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.thrustLimitPercent());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.fuelFillPercent());
                        ByteBufCodecs.VAR_INT.encode(buffer, part.separationDelayTicks());
                    }
                    ByteBufCodecs.STRING_UTF8.encode(buffer, snapshot.message());
                },
                buffer -> {
                    String id = ByteBufCodecs.STRING_UTF8.decode(buffer);
                    String name = ByteBufCodecs.STRING_UTF8.decode(buffer);
                    int count = ByteBufCodecs.VAR_INT.decode(buffer);
                    if (count < 0 || count > MAX_PARTS) {
                        throw new DecoderException("Invalid blueprint part count: " + count);
                    }
                    List<PartData> parts = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        parts.add(new PartData(
                                ByteBufCodecs.STRING_UTF8.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.STRING_UTF8.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer)));
                    }
                    return new Snapshot(id, name, parts, ByteBufCodecs.STRING_UTF8.decode(buffer));
                });

        public Snapshot {
            parts = List.copyOf(parts);
            message = message == null ? "" : message;
            if (parts.size() > MAX_PARTS) {
                throw new IllegalArgumentException("Blueprint snapshot exceeds the part limit.");
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("5");
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, BlueprintSyncPayload::handleRequest);
        registrar.playToServer(ListRequest.TYPE, ListRequest.STREAM_CODEC, BlueprintSyncPayload::handleListRequest);
        registrar.playToServer(ReplaceRequest.TYPE, ReplaceRequest.STREAM_CODEC, BlueprintSyncPayload::handleReplaceRequest);
        registrar.playToServer(ImportRequest.TYPE, ImportRequest.STREAM_CODEC, BlueprintSyncPayload::handleImportRequest);
    }

    private static void handleListRequest(final ListRequest request, final IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        final List<BlueprintEntry> entries = VehicleBlueprintSavedData.get(player.serverLevel())
                .listOwnedBy(player.getUUID()).stream()
                .map(record -> new BlueprintEntry(
                        record.blueprint().id().toString(),
                        record.blueprint().name(),
                        record.blueprint().parts().size()))
                .toList();
        final String message = entries.isEmpty()
                ? "У тебя пока нет сохранённых чертежей."
                : "Выбери чертёж, чтобы загрузить его в редактор.";
        PacketDistributor.sendToPlayer(player, new ListSnapshot(entries, message));
    }

    private static void handleImportRequest(final ImportRequest request, final IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        try {
            final String name = request.blueprintName().trim();
            if (name.isBlank() || name.length() > 64
                    || name.chars().anyMatch(Character::isISOControl)) {
                throw new IllegalArgumentException("Имя должно содержать от 1 до 64 печатных символов.");
            }
            final List<VehicleBlueprint.PartPlacement> placements = decodePartData(request.parts());
            final VehicleBlueprint shell = new VehicleBlueprint(UUID.randomUUID(), name, List.of());
            final VehicleBlueprint imported = VehicleBlueprintEditor.replaceAll(shell, placements);
            final VehicleBlueprintRegistry.SaveResult result =
                    VehicleBlueprintSavedData.get(player.serverLevel()).saveBlueprint(imported, player.getUUID());
            if (result != VehicleBlueprintRegistry.SaveResult.CREATED) {
                final String reason = switch (result) {
                    case WORLD_LIMIT_REACHED -> "В мире достигнут лимит сохранённых чертежей.";
                    case TOO_MANY_PARTS -> "В чертеже слишком много деталей.";
                    default -> "Сервер не смог сохранить импортированный чертёж: " + result.name();
                };
                throw new IllegalArgumentException(reason);
            }
            sendBlueprintToPlayer(player, imported, "Чертёж импортирован. Создан новый UUID.");
        } catch (IllegalArgumentException exception) {
            sendEditorMessage(player, "Импорт чертежа отклонён: " + exception.getMessage());
        }
    }

    private static List<VehicleBlueprint.PartPlacement> decodePartData(final List<PartData> parts) {
        if (parts.size() > MAX_PARTS) {
            throw new IllegalArgumentException("Слишком много деталей.");
        }
        final List<VehicleBlueprint.PartPlacement> placements = new ArrayList<>(parts.size());
        for (PartData part : parts) {
            final ComponentId componentId = ComponentId.parse(part.component());
            if (VehiclePartCatalog.find(componentId).isEmpty()) {
                throw new IllegalArgumentException("Неизвестный компонент: " + part.component());
            }
            if (part.stage() < 0 || part.stage() > VehicleBlueprintEditor.MAX_STAGE) {
                throw new IllegalArgumentException("Ступень должна быть от 0 до 7.");
            }
            final VehicleFacing facing = VehicleFacing.valueOf(
                    part.facing().toUpperCase(java.util.Locale.ROOT));
            placements.add(new VehicleBlueprint.PartPlacement(
                    componentId,
                    new BlueprintPosition(part.x(), part.y(), part.z()),
                    facing,
                    part.stage(),
                    part.rollDegrees(),
                    part.thrustLimitPercent(),
                    part.fuelFillPercent(),
                    part.separationDelayTicks()));
        }
        return placements;
    }

    private static void handleReplaceRequest(final ReplaceRequest request, final IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        final VehicleBlueprintSavedData savedData = VehicleBlueprintSavedData.get(player.serverLevel());
        final UUID blueprintId;
        try {
            blueprintId = UUID.fromString(request.blueprintId());
        } catch (IllegalArgumentException exception) {
            sendEditorMessage(player, "Отмена/повтор отклонены: неверный UUID чертежа.");
            return;
        }

        final VehicleBlueprintRegistry.BlueprintRecord record =
                savedData.find(blueprintId).orElse(null);
        if (record == null || !record.ownerId().equals(player.getUUID())) {
            sendEditorMessage(player, "Отмена/повтор отклонены: чертёж не найден или нет доступа.");
            return;
        }

        try {
            final List<VehicleBlueprint.PartPlacement> placements = new ArrayList<>(request.parts().size());
            for (PartData part : request.parts()) {
                final ComponentId componentId = ComponentId.parse(part.component());
                if (VehiclePartCatalog.find(componentId).isEmpty()) {
                    throw new IllegalArgumentException("Неизвестный компонент: " + part.component());
                }
                if (part.stage() < 0 || part.stage() > VehicleBlueprintEditor.MAX_STAGE) {
                    throw new IllegalArgumentException("Ступень должна быть от 0 до 7.");
                }
                final VehicleFacing facing = VehicleFacing.valueOf(
                        part.facing().toUpperCase(java.util.Locale.ROOT));
                placements.add(new VehicleBlueprint.PartPlacement(
                        componentId,
                        new BlueprintPosition(part.x(), part.y(), part.z()),
                        facing,
                        part.stage(),
                        part.rollDegrees(),
                        part.thrustLimitPercent(),
                        part.fuelFillPercent(),
                        part.separationDelayTicks()));
            }
            final VehicleBlueprint updated = VehicleBlueprintEditor.replaceAll(record.blueprint(), placements);
            final VehicleBlueprintRegistry.SaveResult saveResult =
                    savedData.saveBlueprint(updated, player.getUUID());
            if (saveResult != VehicleBlueprintRegistry.SaveResult.UPDATED) {
                throw new IllegalArgumentException("Сервер не смог сохранить чертёж: " + saveResult.name());
            }
            sendBlueprintToPlayer(player, updated, "История редактора: восстановлена атомарно.");
        } catch (IllegalArgumentException exception) {
            sendBlueprintToPlayer(player, record.blueprint(),
                    "История редактора: сервер отклонил снимок — " + exception.getMessage());
        }
    }

    private static void handleRequest(final Request request, final IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        VehicleBlueprintSavedData savedData = VehicleBlueprintSavedData.get(player.serverLevel());

        // Create operations are server-authoritative and return the new UUID and
        // complete component list directly to the screen.
        if (!request.createMode().isBlank()) {
            final VehicleBlueprint blueprint;
            try {
                blueprint = createBlueprint(request.createMode(), request.blueprintName());
            } catch (IllegalArgumentException exception) {
                PacketDistributor.sendToPlayer(player,
                        new Snapshot("", "", List.of(), exception.getMessage()));
                return;
            }

            final VehicleBlueprintRegistry.SaveResult saveResult =
                    savedData.saveBlueprint(blueprint, player.getUUID());
            if (saveResult != VehicleBlueprintRegistry.SaveResult.CREATED) {
                PacketDistributor.sendToPlayer(player, new Snapshot("", "", List.of(),
                        "Не удалось сохранить чертёж: " + saveResult.name()));
                return;
            }

            sendBlueprintToPlayer(player, blueprint,
                    request.createMode().equals("starter")
                            ? "Шаблон создан и загружен в редактор."
                            : "Пустой чертёж создан и загружен в редактор.");
            return;
        }

        VehicleBlueprintRegistry.BlueprintRecord record;
        if (request.blueprintId().isBlank()) {
            // Empty ID means "load my most recently updated blueprint".
            record = savedData.listOwnedBy(player.getUUID()).stream().findFirst().orElse(null);
        } else {
            final UUID blueprintId;
            try {
                blueprintId = UUID.fromString(request.blueprintId());
            } catch (IllegalArgumentException exception) {
                PacketDistributor.sendToPlayer(player,
                        new Snapshot(request.blueprintId(), "", List.of(), "Неверный UUID чертежа."));
                return;
            }
            record = savedData.find(blueprintId).orElse(null);
        }

        if (record == null || !record.ownerId().equals(player.getUUID())) {
            PacketDistributor.sendToPlayer(player,
                    new Snapshot(request.blueprintId(), "", List.of(), "Чертёж не найден или нет доступа."));
            return;
        }

        sendBlueprintToPlayer(player, record.blueprint(), "Чертёж загружен с сервера.");
    }

    private static VehicleBlueprint createBlueprint(final String mode, final String rawName) {
        final String name = rawName == null || rawName.isBlank() ? "Rocket" : rawName.trim();
        final List<VehicleBlueprint.PartPlacement> parts;
        if ("empty".equals(mode)) {
            parts = List.of();
        } else if ("starter".equals(mode)) {
            parts = List.of(
                    part(VehiclePartCatalog.COMMAND_MODULE, 0, 5, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.PAYLOAD_BAY, 0, 4, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.FUSELAGE, 0, 3, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.CREATE_FLUID_TANK, 0, 2, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.CREATE_FLUID_TANK, 0, 1, 0, VehicleFacing.UP, 0),
                    part(VehiclePartCatalog.PROPULSION_THRUSTER, 0, 0, 0, VehicleFacing.DOWN, 0),
                    part(VehiclePartCatalog.PROPULSION_RCS_THRUSTER, 1, 2, 0, VehicleFacing.EAST, 0),
                    part(VehiclePartCatalog.PROPULSION_RCS_THRUSTER, -1, 2, 0, VehicleFacing.WEST, 0)
            );
        } else {
            throw new IllegalArgumentException("Неизвестный тип чертежа. Используй шаблон или пустой.");
        }
        return new VehicleBlueprint(UUID.randomUUID(), name, parts);
    }

    private static VehicleBlueprint.PartPlacement part(
            final ComponentId id, final int x, final int y, final int z,
            final VehicleFacing facing, final int stage) {
        return new VehicleBlueprint.PartPlacement(id, new BlueprintPosition(x, y, z), facing, stage);
    }

    public static void sendBlueprintToPlayer(
            final ServerPlayer player, final VehicleBlueprint blueprint, final String message) {
        List<PartData> parts = blueprint.parts().stream()
                .map(part -> new PartData(
                        part.componentId().toString(),
                        part.localPosition().x(),
                        part.localPosition().y(),
                        part.localPosition().z(),
                        part.facing().name().toLowerCase(java.util.Locale.ROOT),
                        part.stageIndex(),
                        part.rollDegrees(),
                        part.thrustLimitPercent(),
                        part.fuelFillPercent(),
                        part.separationDelayTicks()))
                .toList();
        PacketDistributor.sendToPlayer(player,
                new Snapshot(blueprint.id().toString(), blueprint.name(), parts, message));
    }

    public static void sendEditorMessage(final ServerPlayer player, final String message) {
        PacketDistributor.sendToPlayer(player, new Snapshot("", "", List.of(), message));
    }

}
