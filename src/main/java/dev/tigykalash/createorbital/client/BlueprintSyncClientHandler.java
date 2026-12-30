package dev.tigykalash.createorbital.client;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.network.BlueprintSyncPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Client-only registration keeps dedicated servers free of client GUI classes. */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class BlueprintSyncClientHandler {
    private BlueprintSyncClientHandler() {
    }

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(
                BlueprintSyncPayload.Snapshot.TYPE,
                BlueprintSyncPayload.Snapshot.STREAM_CODEC,
                (payload, context) -> VehicleAssemblyScreen.acceptSnapshot(payload));
        registrar.playToClient(
                BlueprintSyncPayload.ListSnapshot.TYPE,
                BlueprintSyncPayload.ListSnapshot.STREAM_CODEC,
                (payload, context) -> VehicleAssemblyScreen.acceptListSnapshot(payload));
    }
}
