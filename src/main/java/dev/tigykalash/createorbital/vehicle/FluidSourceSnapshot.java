package dev.tigykalash.createorbital.vehicle;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Immutable snapshot of a single fluid-handler capability.
 *
 * A Create multiblock tank exposes its combined storage through the controller
 * capability. Read one representative block position per physical tank;
 * do not add snapshots from every block in the same multiblock structure.
 */
public record FluidSourceSnapshot(List<TankCompartment> compartments) {
    public FluidSourceSnapshot {
        Objects.requireNonNull(compartments, "compartments");
        compartments = List.copyOf(compartments);
        if (compartments.isEmpty()) {
            throw new IllegalArgumentException("A fluid source snapshot must contain at least one tank.");
        }
        if (compartments.size() > FluidTankCapabilityReader.MAX_TANK_COMPARTMENTS) {
            throw new IllegalArgumentException("Fluid source exposes too many tank compartments.");
        }
    }

    public long totalAmountMb() {
        return compartments.stream().mapToLong(TankCompartment::amountMb).sum();
    }

    public long totalCapacityMb() {
        return compartments.stream().mapToLong(TankCompartment::capacityMb).sum();
    }

    public long amountOf(final String fluidId) {
        Objects.requireNonNull(fluidId, "fluidId");
        return compartments.stream()
                .filter(compartment -> compartment.fluidId().equals(fluidId))
                .mapToLong(TankCompartment::amountMb)
                .sum();
    }

    public long capacityFor(final String fluidId) {
        Objects.requireNonNull(fluidId, "fluidId");
        return compartments.stream()
                .filter(compartment -> compartment.isEmpty() || compartment.fluidId().equals(fluidId))
                .mapToLong(TankCompartment::capacityMb)
                .sum();
    }

    public Set<String> storedFluidIds() {
        return compartments.stream()
                .filter(compartment -> !compartment.isEmpty())
                .map(TankCompartment::fluidId)
                .collect(Collectors.toUnmodifiableSet());
    }

    public Map<String, Long> amountsByFluid() {
        final Map<String, Long> amounts = new LinkedHashMap<>();
        for (final TankCompartment compartment : compartments) {
            if (!compartment.isEmpty()) {
                amounts.merge(compartment.fluidId(), (long) compartment.amountMb(), Long::sum);
            }
        }
        return Map.copyOf(amounts);
    }

    public record TankCompartment(String fluidId, int amountMb, int capacityMb) {
        public TankCompartment {
            Objects.requireNonNull(fluidId, "fluidId");
            if (amountMb < 0 || capacityMb < 0 || amountMb > capacityMb) {
                throw new IllegalArgumentException("Fluid amount and capacity must be non-negative and amount cannot exceed capacity.");
            }
            if (amountMb > 0 && fluidId.isBlank()) {
                throw new IllegalArgumentException("A non-empty tank must identify its fluid.");
            }
        }

        public boolean isEmpty() {
            return amountMb == 0;
        }
    }
}
