package dev.tigykalash.createorbital.network;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.space.CockpitSeatAccess;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server-authoritative controls for the pilot's independent orbital map. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class CockpitMapPayload {
    private CockpitMapPayload() { }

    public record ActionRequest(int action, int amount) implements CustomPacketPayload {
        public static final Type<ActionRequest> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(CreateOrbital.MOD_ID, "cockpit_map_action"));
        public static final StreamCodec<io.netty.buffer.ByteBuf, ActionRequest> STREAM_CODEC =
                StreamCodec.of(
                        (buffer, value) -> {
                            ByteBufCodecs.VAR_INT.encode(buffer, value.action());
                            ByteBufCodecs.VAR_INT.encode(buffer, value.amount());
                        },
                        buffer -> new ActionRequest(
                                ByteBufCodecs.VAR_INT.decode(buffer),
                                ByteBufCodecs.VAR_INT.decode(buffer)));

        public ActionRequest {
            if (action < 0 || action > 13 || amount < -1 || amount > 63) {
                throw new IllegalArgumentException("Invalid cockpit map action.");
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("6").playToServer(
                ActionRequest.TYPE, ActionRequest.STREAM_CODEC, CockpitMapPayload::handle);
    }

    private static void handle(ActionRequest request, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) return;
        if (!CockpitSeatAccess.isSeatedInPilotSeat(player)) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal("Карта доступна только с места пилота."), true);
            return;
        }
        AvionicsModuleBlockEntity computer = CockpitSeatAccess.findComputer(player);
        if (computer == null) {
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal("На этой ракете не найден бортовой компьютер."), true);
            return;
        }
        computer.applyCockpitMapAction(request.action(), request.amount());
    }

    public static void sendAction(int action, int amount) {
        PacketDistributor.sendToServer(new ActionRequest(action, amount));
    }
}
