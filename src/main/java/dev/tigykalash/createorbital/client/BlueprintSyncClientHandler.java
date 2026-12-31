package dev.tigykalash.createorbital.client;

import dev.tigykalash.createorbital.CreateOrbital;
import dev.tigykalash.createorbital.network.BlueprintSyncPayload;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Registers legacy blueprint response payloads so older diagnostic commands
 * can be decoded safely. The VAB GUI has been removed; responses are ignored.
 * Future cockpit telemetry uses a separate vehicle-state protocol.
 */
@EventBusSubscriber(modid = CreateOrbital.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class BlueprintSyncClientHandler {
    private BlueprintSyncClientHandler() {
    }

    @SubscribeEvent
    public static void register(final RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("6");
        registrar.playToClient(
                BlueprintSyncPayload.Snapshot.TYPE,
                BlueprintSyncPayload.Snapshot.STREAM_CODEC,
                (payload, context) -> {
                    // Legacy VAB snapshot: intentionally ignored after Dev.62.
                });
        registrar.playToClient(
                BlueprintSyncPayload.ListSnapshot.TYPE,
                BlueprintSyncPayload.ListSnapshot.STREAM_CODEC,
                (payload, context) -> {
                    // Legacy VAB list: intentionally ignored after Dev.62.
                });
    }
}
