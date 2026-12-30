package dev.tigykalash.createorbital.vehicle;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FluidSourceSnapshotTest {
    @Test
    void aggregatesAmountsAndCapacitiesAcrossHandlerCompartments() {
        final FluidSourceSnapshot snapshot = new FluidSourceSnapshot(List.of(
                new FluidSourceSnapshot.TankCompartment("minecraft:water", 250, 1000),
                new FluidSourceSnapshot.TankCompartment("minecraft:water", 500, 1000),
                new FluidSourceSnapshot.TankCompartment("minecraft:lava", 125, 500),
                new FluidSourceSnapshot.TankCompartment("", 0, 750)
        ));

        assertEquals(875L, snapshot.totalAmountMb());
        assertEquals(3250L, snapshot.totalCapacityMb());
        assertEquals(750L, snapshot.amountOf("minecraft:water"));
        assertEquals(125L, snapshot.amountOf("minecraft:lava"));
        assertEquals(2750L, snapshot.capacityFor("minecraft:water"));
        assertEquals(Map.of("minecraft:water", 750L, "minecraft:lava", 125L), snapshot.amountsByFluid());
    }

    @Test
    void exposesTheSetOfStoredFluidIdsWithoutEmptyCompartments() {
        final FluidSourceSnapshot snapshot = new FluidSourceSnapshot(List.of(
                new FluidSourceSnapshot.TankCompartment("", 0, 1000),
                new FluidSourceSnapshot.TankCompartment("createpropulsion:hydrazine", 350, 1000)
        ));

        assertEquals(java.util.Set.of("createpropulsion:hydrazine"), snapshot.storedFluidIds());
    }

    @Test
    void rejectsInvalidFluidCompartmentValues() {
        assertThrows(IllegalArgumentException.class,
                () -> new FluidSourceSnapshot.TankCompartment("minecraft:water", -1, 100));
        assertThrows(IllegalArgumentException.class,
                () -> new FluidSourceSnapshot.TankCompartment("minecraft:water", 101, 100));
        assertThrows(IllegalArgumentException.class,
                () -> new FluidSourceSnapshot.TankCompartment("", 1, 100));
    }

    @Test
    void rejectsAnEmptySourceSnapshot() {
        assertThrows(IllegalArgumentException.class, () -> new FluidSourceSnapshot(List.of()));
    }
}
