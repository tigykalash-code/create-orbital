package dev.tigykalash.createorbital.block.entity;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;
import java.util.function.Predicate;

/**
 * Shared server state for modular rocket avionics. Modules only discover
 * blocks in their current Level, preventing accidental cross-craft links.
 */
public final class AvionicsModuleBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    private static final int SCAN_INTERVAL = 20;
    private static final int RANGE = 12;
    private boolean powered = true;
    private int displayPage;
    private int scanTicks;
    private long lastTick = Long.MIN_VALUE;
    private BlockPos linkedComputerPos;
    private BlockPos linkedCapsulePos;
    private boolean networkPowered;

    public AvionicsModuleBlockEntity(BlockPos pos, BlockState state) {
        super(OrbitalBlockEntities.AVIONICS_MODULE.get(), pos, state);
    }

    public boolean isComputerModule() { return getBlockState().is(OrbitalBlocks.FLIGHT_COMPUTER.get()); }
    public boolean isDisplayModule() { return getBlockState().is(OrbitalBlocks.MFD_DISPLAY.get()); }
    public boolean isControlModule() { return getBlockState().is(OrbitalBlocks.FLIGHT_CONTROL_PANEL.get()); }
    public boolean isPowered() { return powered; }
    public boolean isNetworkPowered() { return isComputerModule() ? powered : networkPowered; }
    public boolean hasComputerLink() { return isComputerModule() || linkedComputerPos != null; }
    public boolean hasTelemetrySource() { return findTelemetrySource() != null; }

    public void interact(Player player) {
        if (isComputerModule()) {
            powered = !powered;
            syncClient();
            player.displayClientMessage(Component.literal(
                    powered ? "Бортовой компьютер включён." : "Бортовой компьютер выключен."), true);
            return;
        }
        if (isDisplayModule()) {
            displayPage = (displayPage + 1) % 4;
            syncClient();
            player.displayClientMessage(Component.literal(
                    "MFD: " + pageName(displayPage) + " (" + (displayPage + 1) + "/4)"), true);
            return;
        }

        CommandCapsuleBlockEntity capsule = findTelemetrySource();
        if (capsule != null) {
            capsule.setAvionicsPowered(!capsule.isAvionicsPowered());
            player.displayClientMessage(Component.literal(
                    capsule.isAvionicsPowered() ? "Бортовая электроника включена." : "Бортовая электроника отключена."), true);
        } else {
            powered = !powered;
            syncClient();
            player.displayClientMessage(Component.literal(
                    powered ? "Панель управления активирована." : "Панель управления отключена."), true);
        }
    }

    public void serverTick() {
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        long now = level.getGameTime();
        if (now == lastTick) return;
        lastTick = now;
        if (++scanTicks < SCAN_INTERVAL) return;
        scanTicks = 0;

        BlockPos oldComputer = linkedComputerPos;
        BlockPos oldCapsule = linkedCapsulePos;
        boolean oldPower = networkPowered;
        if (isComputerModule()) {
            linkedComputerPos = null;
            linkedCapsulePos = findNearest(worldPosition, RANGE, 5,
                    be -> be instanceof CommandCapsuleBlockEntity);
            networkPowered = powered;
        } else {
            linkedComputerPos = findNearest(worldPosition, RANGE, 5,
                    be -> be instanceof AvionicsModuleBlockEntity module
                            && module != this && module.isComputerModule());
            AvionicsModuleBlockEntity computer = linkedComputerPos != null
                    && level.getBlockEntity(linkedComputerPos) instanceof AvionicsModuleBlockEntity module
                    ? module : null;
            networkPowered = computer != null && computer.isPowered();
            linkedCapsulePos = computer == null ? null : computer.getLinkedCapsulePos();
        }
        if (!samePos(oldComputer, linkedComputerPos) || !samePos(oldCapsule, linkedCapsulePos)
                || oldPower != networkPowered) syncClient();
    }

    @Override
    public void sable$tick(ServerSubLevel subLevel) { serverTick(); }

    private BlockPos getLinkedCapsulePos() { return linkedCapsulePos; }

    private CommandCapsuleBlockEntity findTelemetrySource() {
        Level level = getLevel();
        if (level == null) return null;
        if (isComputerModule()) {
            return linkedCapsulePos != null
                    && level.getBlockEntity(linkedCapsulePos) instanceof CommandCapsuleBlockEntity capsule
                    ? capsule : null;
        }
        if (linkedComputerPos != null
                && level.getBlockEntity(linkedComputerPos) instanceof AvionicsModuleBlockEntity computer
                && computer.isPowered()) {
            BlockPos source = computer.getLinkedCapsulePos();
            return source != null && level.getBlockEntity(source) instanceof CommandCapsuleBlockEntity capsule
                    ? capsule : null;
        }
        return null;
    }

    private BlockPos findNearest(BlockPos origin, int horizontalRange, int verticalRange,
                                 Predicate<BlockEntity> predicate) {
        Level level = getLevel();
        if (level == null) return null;
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dx = -horizontalRange; dx <= horizontalRange; dx++) {
            for (int dy = -verticalRange; dy <= verticalRange; dy++) {
                for (int dz = -horizontalRange; dz <= horizontalRange; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > horizontalRange + verticalRange) continue;
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos candidate = origin.offset(dx, dy, dz);
                    if (!level.hasChunkAt(candidate)) continue;
                    BlockEntity be = level.getBlockEntity(candidate);
                    if (be == null || !predicate.test(be)) continue;
                    double distance = dx * dx + dy * dy + dz * dz;
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = candidate.immutable();
                    }
                }
            }
        }
        return best;
    }

    private static boolean samePos(BlockPos a, BlockPos b) { return a == null ? b == null : a.equals(b); }

    public String[] getDisplayRows() {
        if (!hasComputerLink())
            return new String[]{"ORBITAL MFD", "NO COMPUTER", "LINK SEARCH...", "", "", "", "", "R-CLICK: PAGE"};
        if (!isNetworkPowered())
            return new String[]{"ORBITAL MFD", "COMPUTER OFF", "CHECK AVIONICS", "", "", "", "", "R-CLICK: PAGE"};
        CommandCapsuleBlockEntity c = findTelemetrySource();
        if (c == null)
            return new String[]{"ORBITAL MFD", "COMPUTER ONLINE", "NO TELEMETRY", "SOURCE FOUND", "", "", "", "R-CLICK: PAGE"};

        return switch (displayPage) {
            case 1 -> new String[]{
                    "-- LIFE SUPPORT --",
                    String.format(Locale.ROOT, "O2  %5.1f%%", c.getOxygenReserve()),
                    String.format(Locale.ROOT, "PRS %5.1f kPa", c.getCabinPressure()),
                    "CREW " + c.getLifeSupportOccupants(),
                    "LIFE " + c.getLifeSupportStatusLabel(),
                    "AIR " + (c.isOxygenFlowActive() ? "FLOW" : "OFF"),
                    "HATCH " + (c.isHatchOpen() ? "OPEN" : "SEALED"),
                    "R-CLICK: PAGE"
            };
            case 2 -> new String[]{
                    "-- ATTITUDE --",
                    String.format(Locale.ROOT, "PITCH %+6.1f", c.getPitch()),
                    String.format(Locale.ROOT, "ROLL  %+6.1f", c.getRoll()),
                    String.format(Locale.ROOT, "HDG   %6.1f", c.getYaw()),
                    String.format(Locale.ROOT, "ANG   %6.1f", c.getAngularSpeed()),
                    c.isTelemetryLinked() ? "PHYSICS LINK OK" : "NO PHYSICS LINK",
                    "CRAFT ORIENTATION",
                    "R-CLICK: PAGE"
            };
            case 3 -> new String[]{
                    "-- SYSTEM STATUS --",
                    "COMPUTER ONLINE",
                    "AVIONICS " + (c.isAvionicsPowered() ? "ON" : "OFF"),
                    "TELEMETRY " + (c.isTelemetryLinked() ? "OK" : "NO LINK"),
                    "ALT " + String.format(Locale.ROOT, "%.0fm", c.getAltitude()),
                    "SPD " + String.format(Locale.ROOT, "%.1fm/s", c.getTotalSpeed()),
                    "AIRLOCK " + (c.isHatchOpen() ? "OPEN" : "SEALED"),
                    "R-CLICK: PAGE"
            };
            default -> new String[]{
                    "-- NAV / FLIGHT --",
                    String.format(Locale.ROOT, "ALT  %7.0fm", c.getAltitude()),
                    String.format(Locale.ROOT, "VSPD %+6.1fm/s", c.getVerticalSpeed()),
                    String.format(Locale.ROOT, "HSPD %6.1fm/s", c.getHorizontalSpeed()),
                    String.format(Locale.ROOT, "HDG  %03.0f", c.getYaw()),
                    c.hasGroundTrack() ? String.format(Locale.ROOT, "TRK  %03.0f", c.getGroundTrack()) : "TRK  ---",
                    c.isTelemetryLinked() ? "NAV DATA VALID" : "NO TELEMETRY",
                    "R-CLICK: PAGE"
            };
        };
    }

    private static String pageName(int page) {
        return switch (page) {
            case 1 -> "LIFE SUPPORT";
            case 2 -> "ATTITUDE";
            case 3 -> "SYSTEM STATUS";
            default -> "NAV / FLIGHT";
        };
    }

    private void syncClient() {
        setChanged();
        Level level = getLevel();
        if (level != null && !level.isClientSide)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("ModulePowered", powered);
        tag.putInt("DisplayPage", displayPage);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        powered = !tag.contains("ModulePowered") || tag.getBoolean("ModulePowered");
        displayPage = Math.floorMod(tag.getInt("DisplayPage"), 4);
        linkedComputerPos = null;
        linkedCapsulePos = null;
        networkPowered = false;
        scanTicks = SCAN_INTERVAL - 1;
        lastTick = Long.MIN_VALUE;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
