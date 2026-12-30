package dev.tigykalash.createorbital.network;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprint;
import dev.tigykalash.createorbital.vehicle.VehicleBlueprintRegistry;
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
 * Server-authoritative transfer of saved VAB blueprints to the client editor.
 * The request contains only an ID; ownership is always checked on the server.
 */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class BlueprintSyncPayload {
    private static final int MAX_PARTS = 4096;

    private BlueprintSyncPayload() {
    }

    public record Request(String blueprintId) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "blueprint_request"));
        public static final StreamCodec<ByteBuf, Request> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Request::blueprintId, Request::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public record PartData(String component, int x, int y, int z, String facing, int stage) {
    }

    public record Snapshot(String blueprintId, String blueprintName, List<PartData> parts)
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
                    }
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
                                ByteBufCodecs.VAR_INT.decode(buffer)));
                    }
                    return new Snapshot(id, name, parts);
                });

        public Snapshot {
            parts = List.copyOf(parts);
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
        var registrar = event.registrar("1");
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, BlueprintSyncPayload::handleRequest);
    }

    private static void handleRequest(final Request request, final IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }

        VehicleBlueprintSavedData savedData = VehicleBlueprintSavedData.get(player.serverLevel());
        VehicleBlueprintRegistry.BlueprintRecord record;
        if (request.blueprintId().isBlank()) {
            // Empty ID means "load my most recently updated blueprint".
            record = savedData.listOwnedBy(player.getUUID()).stream().findFirst().orElse(null);
        } else {
            final UUID blueprintId;
            try {
                blueprintId = UUID.fromString(request.blueprintId());
            } catch (IllegalArgumentException exception) {
                PacketDistributor.sendToPlayer(player, new Snapshot(request.blueprintId(), "", List.of()));
                return;
            }
            record = savedData.find(blueprintId).orElse(null);
        }

        if (record == null || !record.ownerId().equals(player.getUUID())) {
            PacketDistributor.sendToPlayer(player, new Snapshot(request.blueprintId(), "", List.of()));
            return;
        }

        VehicleBlueprint blueprint = record.blueprint();
        List<PartData> parts = blueprint.parts().stream()
                .map(part -> new PartData(
                        part.componentId().toString(),
                        part.localPosition().x(),
                        part.localPosition().y(),
                        part.localPosition().z(),
                        part.facing().name().toLowerCase(java.util.Locale.ROOT),
                        part.stageIndex()))
                .toList();

        PacketDistributor.sendToPlayer(player,
                new Snapshot(blueprint.id().toString(), blueprint.name(), parts));
    }
}
