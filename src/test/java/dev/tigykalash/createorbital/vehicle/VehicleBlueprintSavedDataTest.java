package dev.tigykalash.createorbital.vehicle;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VehicleBlueprintSavedDataTest {
    private static final ComponentId COMMAND_ID = ComponentId.parse("create_orbital:command_module");
    private static final ComponentId TANK_ID = ComponentId.parse("create_orbital:fuel_tank");
    private static final ComponentId ENGINE_ID = ComponentId.parse("create_orbital:engine");

    @Test
    void roundTripsBlueprintAndOwnerMetadataThroughNbt() {
        final UUID ownerId = UUID.randomUUID();
        final VehicleBlueprint blueprint = sampleBlueprint("Orbital test craft");
        final VehicleBlueprintSavedData data = new VehicleBlueprintSavedData();

        assertEquals(
                VehicleBlueprintSavedData.SaveResult.CREATED,
                data.saveBlueprint(blueprint, ownerId)
        );

        final CompoundTag serialized = data.save(new CompoundTag(), null);
        final VehicleBlueprintSavedData loaded = VehicleBlueprintSavedData.load(serialized, null);

        final VehicleBlueprintSavedData.BlueprintRecord restored =
                loaded.find(blueprint.id()).orElseThrow();

        assertEquals(blueprint, restored.blueprint());
        assertEquals(ownerId, restored.ownerId());
        assertEquals(1, loaded.listOwnedBy(ownerId).size());
    }

    @Test
    void anotherPlayerCannotOverwriteOrDeleteBlueprint() {
        final UUID ownerId = UUID.randomUUID();
        final UUID otherPlayerId = UUID.randomUUID();
        final VehicleBlueprint blueprint = sampleBlueprint("Owner design");
        final VehicleBlueprintSavedData data = new VehicleBlueprintSavedData();

        assertEquals(
                VehicleBlueprintSavedData.SaveResult.CREATED,
                data.saveBlueprint(blueprint, ownerId)
        );

        final VehicleBlueprint replacement = new VehicleBlueprint(
                blueprint.id(),
                "Hijacked design",
                List.of()
        );

        assertEquals(
                VehicleBlueprintSavedData.SaveResult.NOT_OWNER,
                data.saveBlueprint(replacement, otherPlayerId)
        );
        assertFalse(data.deleteBlueprint(blueprint.id(), otherPlayerId));
        assertEquals("Owner design", data.find(blueprint.id()).orElseThrow().blueprint().name());
    }

    @Test
    void ownerCanUpdateAndDeleteTheirBlueprint() {
        final UUID ownerId = UUID.randomUUID();
        final VehicleBlueprint initial = sampleBlueprint("Initial design");
        final VehicleBlueprintSavedData data = new VehicleBlueprintSavedData();
        data.saveBlueprint(initial, ownerId);

        final VehicleBlueprint renamed = new VehicleBlueprint(initial.id(), "Renamed design", initial.parts());

        assertEquals(
                VehicleBlueprintSavedData.SaveResult.UPDATED,
                data.saveBlueprint(renamed, ownerId)
        );
        assertTrue(data.deleteBlueprint(initial.id(), ownerId));
        assertTrue(data.find(initial.id()).isEmpty());
    }

    private static VehicleBlueprint sampleBlueprint(final String name) {
        return new VehicleBlueprint(
                UUID.randomUUID(),
                name,
                List.of(
                        new VehicleBlueprint.PartPlacement(
                                COMMAND_ID,
                                new BlueprintPosition(0, 0, 0),
                                VehicleFacing.UP,
                                0
                        ),
                        new VehicleBlueprint.PartPlacement(
                                TANK_ID,
                                new BlueprintPosition(0, 1, 0),
                                VehicleFacing.UP,
                                0
                        ),
                        new VehicleBlueprint.PartPlacement(
                                ENGINE_ID,
                                new BlueprintPosition(0, -1, 0),
                                VehicleFacing.DOWN,
                                0
                        )
                )
        );
    }
}
