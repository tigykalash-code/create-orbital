package dev.tigykalash.createorbital.vehicle;

import dev.tigykalash.createorbital.vehicle.VehicleBlueprintRegistry.SaveResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class VehicleBlueprintRegistryTest {
    private static final ComponentId COMMAND_ID = ComponentId.parse("create_orbital:command_module");
    private static final ComponentId TANK_ID = ComponentId.parse("create_orbital:fuel_tank");
    private static final ComponentId ENGINE_ID = ComponentId.parse("create_orbital:engine");

    @Test
    void storesAndListsBlueprintsByOwner() {
        final UUID owner = UUID.randomUUID();
        final VehicleBlueprint blueprint = sampleBlueprint("Starter craft");
        final VehicleBlueprintRegistry registry = new VehicleBlueprintRegistry();

        assertEquals(SaveResult.CREATED, registry.saveBlueprint(blueprint, owner));
        assertEquals(blueprint, registry.find(blueprint.id()).orElseThrow().blueprint());
        assertEquals(1, registry.listOwnedBy(owner).size());
        assertTrue(registry.listOwnedBy(UUID.randomUUID()).isEmpty());
    }

    @Test
    void anotherPlayerCannotOverwriteOrDeleteBlueprint() {
        final UUID owner = UUID.randomUUID();
        final UUID otherPlayer = UUID.randomUUID();
        final VehicleBlueprint original = sampleBlueprint("Owner design");
        final VehicleBlueprintRegistry registry = new VehicleBlueprintRegistry();
        registry.saveBlueprint(original, owner);

        final VehicleBlueprint replacement = new VehicleBlueprint(original.id(), "Hijacked", List.of());

        assertEquals(SaveResult.NOT_OWNER, registry.saveBlueprint(replacement, otherPlayer));
        assertFalse(registry.deleteBlueprint(original.id(), otherPlayer));
        assertEquals("Owner design", registry.find(original.id()).orElseThrow().blueprint().name());
    }

    @Test
    void ownerCanDuplicateBlueprintWithNewIdAndSameParts() {
        final UUID owner = UUID.randomUUID();
        final VehicleBlueprint source = sampleBlueprint("Original");
        final VehicleBlueprintRegistry registry = new VehicleBlueprintRegistry();
        registry.saveBlueprint(source, owner);

        assertEquals(SaveResult.CREATED, registry.duplicateBlueprint(source.id(), owner, "Original copy"));
        final List<VehicleBlueprintRegistry.BlueprintRecord> owned = registry.listOwnedBy(owner);
        assertEquals(2, owned.size());
        final VehicleBlueprint copy = owned.stream()
                .map(VehicleBlueprintRegistry.BlueprintRecord::blueprint)
                .filter(blueprint -> !blueprint.id().equals(source.id()))
                .findFirst().orElseThrow();
        assertEquals("Original copy", copy.name());
        assertEquals(source.parts(), copy.parts());
        assertNotEquals(source.id(), copy.id());
    }

    @Test
    void anotherPlayerCannotDuplicateSomeoneElsesBlueprint() {
        final UUID owner = UUID.randomUUID();
        final VehicleBlueprint source = sampleBlueprint("Private original");
        final VehicleBlueprintRegistry registry = new VehicleBlueprintRegistry();
        registry.saveBlueprint(source, owner);

        assertEquals(SaveResult.NOT_OWNER,
                registry.duplicateBlueprint(source.id(), UUID.randomUUID(), "Unauthorized copy"));
        assertEquals(1, registry.listOwnedBy(owner).size());
    }

    @Test
    void ownerCanUpdateAndDeleteTheirBlueprint() {
        final UUID owner = UUID.randomUUID();
        final VehicleBlueprint original = sampleBlueprint("Initial design");
        final VehicleBlueprintRegistry registry = new VehicleBlueprintRegistry();
        registry.saveBlueprint(original, owner);

        final VehicleBlueprint renamed = new VehicleBlueprint(
                original.id(),
                "Renamed design",
                original.parts()
        );

        assertEquals(SaveResult.UPDATED, registry.saveBlueprint(renamed, owner));
        assertTrue(registry.deleteBlueprint(original.id(), owner));
        assertTrue(registry.find(original.id()).isEmpty());
    }

    @Test
    void rejectsBlueprintsThatExceedPartLimit() {
        final UUID owner = UUID.randomUUID();
        final VehicleBlueprint.PartPlacement part = new VehicleBlueprint.PartPlacement(
                COMMAND_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0
        );
        final VehicleBlueprint oversized = new VehicleBlueprint(
                UUID.randomUUID(),
                "Oversized",
                java.util.Collections.nCopies(4097, part)
        );

        assertEquals(SaveResult.TOO_MANY_PARTS,
                new VehicleBlueprintRegistry().saveBlueprint(oversized, owner));
    }

    private static VehicleBlueprint sampleBlueprint(final String name) {
        return new VehicleBlueprint(
                UUID.randomUUID(),
                name,
                List.of(
                        new VehicleBlueprint.PartPlacement(
                                COMMAND_ID, new BlueprintPosition(0, 0, 0), VehicleFacing.UP, 0
                        ),
                        new VehicleBlueprint.PartPlacement(
                                TANK_ID, new BlueprintPosition(0, 1, 0), VehicleFacing.UP, 0
                        ),
                        new VehicleBlueprint.PartPlacement(
                                ENGINE_ID, new BlueprintPosition(0, -1, 0), VehicleFacing.DOWN, 0
                        )
                )
        );
    }
}
