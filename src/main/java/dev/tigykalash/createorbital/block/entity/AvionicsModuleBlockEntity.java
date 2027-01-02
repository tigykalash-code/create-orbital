package dev.tigykalash.createorbital.block.entity;

import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.FixedConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import dev.tigykalash.createorbital.registry.OrbitalBlockEntities;
import dev.tigykalash.createorbital.block.AvionicsModuleBlock;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import dev.tigykalash.createorbital.space.CelestialSystem;
import dev.tigykalash.createorbital.space.CelestialEnvironmentSimulation;
import dev.tigykalash.createorbital.space.AtmosphericHeatingSimulation;
import dev.tigykalash.createorbital.space.ThermalProtectionSimulation;
import dev.tigykalash.createorbital.block.entity.ParachuteBlockEntity;
import dev.tigykalash.createorbital.space.EngineControlSimulation;
import dev.tigykalash.createorbital.space.LifeSupportSimulation;
import dev.tigykalash.createorbital.space.OrbitalFlightSimulation;
import dev.tigykalash.createorbital.space.OrbitalMechanicsSimulation;
import dev.tigykalash.createorbital.space.OrbitalDimensions;
import dev.tigykalash.createorbital.space.OrbitalSpaceTransitionHandler;
import dev.tigykalash.createorbital.space.OrbitalMotionSimulation;
import dev.tigykalash.createorbital.space.OrbitalNavigationSimulation;
import dev.tigykalash.createorbital.space.OrbitalPhysicsSimulation;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.tigykalash.createorbital.space.PlanetSurfaceGenerator;
import dev.tigykalash.createorbital.space.PowerStorageSimulation;
import dev.tigykalash.createorbital.space.SolarSystemSavedData;
import dev.tigykalash.createorbital.space.OrbitalSatelliteSavedData;
import dev.tigykalash.createorbital.space.SatelliteDeploymentSimulation;
import dev.tigykalash.createorbital.space.SatelliteStructureGenerator;
import dev.tigykalash.createorbital.space.PlanetaryResearchSavedData;
import dev.tigykalash.createorbital.space.PlanetaryResearchSimulation;
import dev.tigykalash.createorbital.space.RoverDriveSimulation;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.propulsionteam.propulsionsimulated.content.thruster.thruster.ThrusterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.Locale;
import java.util.ArrayList;
import java.util.List;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

/**
 * Shared server state for modular rocket avionics. Modules only discover
 * blocks in their current Level, preventing accidental cross-craft links.
 */
public final class AvionicsModuleBlockEntity extends BlockEntity implements BlockEntitySubLevelActor {
    /** Client snapshot used by the vector solar-system navigation display. */
    /** Shared client snapshot for the Solar Map and celestial sky renderer. */
    public record ManeuverNodeSnapshot(
            int id, int node, double progradeDeltaV, double normalDeltaV, double radialDeltaV,
            boolean queued, long burnTick
    ) {
        public ManeuverNodeSnapshot {
            node = Math.floorMod(node, 2);
            if (!Double.isFinite(progradeDeltaV)) progradeDeltaV = 0.0D;
            if (!Double.isFinite(normalDeltaV)) normalDeltaV = 0.0D;
            if (!Double.isFinite(radialDeltaV)) radialDeltaV = 0.0D;
        }
    }

    public record SolarMapRenderData(
            String selectedBodyId, String currentBodyId, String targetBodyId,
            long gameTime, int zoomLevel, CelestialSystem.Position shipPosition,
            OrbitalFlightSimulation.Phase phase,
            OrbitalMechanicsSimulation.OrbitElements orbitElements,
            OrbitalNavigationSimulation.ManeuverNodes maneuverNodes,
            double systemOriginX, double systemOriginZ,
            boolean anchorValid, boolean inertialFrame, boolean showMapPage,
            double maneuverProgradeDeltaV, double maneuverNormalDeltaV, double maneuverRadialDeltaV,
            int maneuverNode, boolean maneuverPlanned, boolean maneuverBurnActive, long maneuverBurnTick,
            double maneuverBurnAlignment,
            List<ManeuverNodeSnapshot> maneuverPlans, int selectedManeuverId, int activeManeuverId
    ) {
        public SolarMapRenderData {
            maneuverPlans = maneuverPlans == null ? List.of() : List.copyOf(maneuverPlans);
        }
    }


    private static final int SCAN_INTERVAL = 20;
    private static final int RANGE = 12;
    private boolean powered = true;
    private int displayPage;
    private int solarMapZoomLevel;
    private double maneuverProgradeDeltaV;
    private double maneuverNormalDeltaV;
    private double maneuverRadialDeltaV;
    private int maneuverNode;
    private static final int MAX_MANEUVER_PLANS = 8;
    private final List<ManeuverNodeSnapshot> maneuverPlans = new ArrayList<>();
    private int selectedManeuverId = -1;
    private int activeManeuverId = -1;
    private int nextManeuverId = 1;
    private double activeManeuverProgradeDeltaV;
    private double activeManeuverNormalDeltaV;
    private double activeManeuverRadialDeltaV;
    private boolean manualManeuverPlanned;
    private boolean manualManeuverBurnActive;
    private long manualManeuverBurnTick = Long.MIN_VALUE;
    private int scanTicks;
    private long lastTick = Long.MIN_VALUE;
    private BlockPos linkedComputerPos;
    private BlockPos linkedCapsulePos;
    private BlockPos linkedLifeSupportPos;
    private BlockPos linkedPowerUnitPos;
    private boolean networkPowered;
    private boolean externalPowerAvailable = true;
    private PowerStorageSimulation.State powerState = PowerStorageSimulation.State.initial();
    private int lastPowerDisplayPercent = 100;
    private BlockPos linkedEngineControlPos;
    private EngineControlSimulation.State engineControlState = EngineControlSimulation.State.safe();
    private int engineScanTicks;
    private long lastEngineScanGameTime = Long.MIN_VALUE;
    private int engineCount;
    private int activeEngineCount;
    private double currentEngineThrust;
    private double maximumEngineThrust;
    private double engineThrustDirectionLocalX;
    private double engineThrustDirectionLocalY;
    private double engineThrustDirectionLocalZ;
    private boolean transferBurnActive;
    private boolean transferCaptureBurnPlanned;
    private boolean descentBurnPlanned;
    private double transferBurnProgress;
    private UUID dockingPartnerSubLevelId;
    private BlockPos dockingPartnerComputerPos;
    private FixedConstraintHandle dockingConstraint;
    private boolean dockingTelemetryValid;
    private String dockingTargetLabel = "--";
    private String dockingStatus = "NO TARGET";
    private double dockingDistance = Double.POSITIVE_INFINITY;
    private double dockingRelativeSpeed = Double.POSITIVE_INFINITY;
    private double dockingClosestApproachDistance = Double.POSITIVE_INFINITY;
    private double dockingTimeToClosestApproach = Double.POSITIVE_INFINITY;
    private double dockingAlignmentDegrees = 180.0D;
    private long lastDockingTelemetryTick = Long.MIN_VALUE;
    private double roverThrottle;
    private double roverSteering;
    private long lastRoverInputTick = Long.MIN_VALUE;
    private double transferBurnRequiredDeltaV;
    private double transferBurnDirectionX;
    private double transferBurnDirectionY;
    private double transferBurnDirectionZ;
    private double transferBurnAlignment;
    private int engineFuelAmountMb;
    private int engineFuelCapacityMb;
    private boolean engineControlWasLinked;
    private LifeSupportSimulation.State lifeSupportState = LifeSupportSimulation.State.initial();
    private int lastLifeSupportOxygen = 100;
    private int lastLifeSupportPressure = 100;
    private int lastLifeSupportCrew;
    private int lastLifeSupportAlert = 0;
    private boolean telemetryLinked;
    private int physicsTicks;
    private long lastPhysicsTick = Long.MIN_VALUE;
    private double altitude, worldX, worldZ, horizontalSpeed, verticalSpeed, totalSpeed;
    private double pitch, yaw, roll, angularSpeed, groundTrack;
    private boolean groundTrackValid;
    private boolean craftOrbitTelemetryValid;
    private boolean craftOrbitBound;
    private double craftOrbitPeriapsis;
    private double craftOrbitApoapsis;
    private double craftOrbitEccentricity;
    private double craftOrbitPeriodSeconds;
    private double craftOrbitRadialVelocity;
    private double craftOrbitInclinationDegrees;
    private double craftOrbitAscendingNodeLongitudeDegrees;
    private double craftOrbitArgumentOfPeriapsisDegrees;
    private double craftOrbitTrueAnomalyDegrees;
    private AtmosphericHeatingSimulation.State atmosphericHeatingState = AtmosphericHeatingSimulation.State.initial();
    private long lastAtmosphericHeatSyncTick = Long.MIN_VALUE;
    private double currentAtmosphericDensityRatio;
    private double currentAtmosphericAltitude;
    private long lastHullDamageScanTick = Long.MIN_VALUE;
    private long lastAtmosphericEffectsTick = Long.MIN_VALUE;
    private long lastSonicBoomTick = Long.MIN_VALUE;
    private boolean supersonicActive;
    private final Map<Long, Double> hullExposureSeconds = new HashMap<>();
    private final Map<Long, Double> shieldWearSeconds = new HashMap<>();
    private int totalShieldTilesFailed;
    private int lastShieldedHullBlocks;
    private int lastExposedHullBlocks;
    private int lastDeployedParachutes;
    private static final TagKey<Block> THERMAL_SHIELD_BLOCKS = TagKey.create(
            Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("create_orbital", "thermal_shield_blocks"));
    private static final TagKey<Block> THERMAL_SHIELD_MATERIALS = TagKey.create(
            Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("create_orbital", "thermal_shield_materials"));
    private OrbitalFlightSimulation.State flightState = OrbitalFlightSimulation.State.initial();
    private long lastFlightTick = Long.MIN_VALUE;
    private int flightSyncTicks;
    private boolean solarSystemAnchored;
    private boolean solarVisualReady;
    private boolean solarSystemEpochValid;
    private long solarSystemEpochGameTime;
    private double solarSystemOffsetX;
    private double solarSystemOffsetZ;
    private boolean descentTargetReady;
    private String descentTargetBodyId = "";
    private double descentStartX, descentStartY, descentStartZ;
    private double descentTargetX, descentTargetY, descentTargetZ;
    private boolean transferMotionReady;
    private boolean transferStabilized;
    private String transferTargetBodyId = "";
    private boolean landingActionSelected;
    private long lastSatelliteTelemetryTick = Long.MIN_VALUE;
    private int satelliteTelemetryTotal;
    private int satelliteTelemetryLocal;
    private int estimatedTransferTicks;
    private int estimatedTransferFuelMb;
    private int scienceVisitedBodies;
    private int scienceDiscoveredLandmarks;
    private int scienceAnalyzedLandmarks;
    private int scienceTotalBodies;
    private int scienceTotalLandmarks;
    private String satelliteTelemetryBody = "terra";
    private String[] satelliteTelemetryIds = new String[]{"", "", "", ""};
    private double transferStartX, transferStartY, transferStartZ;
    private double transferEndX, transferEndY, transferEndZ;
    private double transferArcHeight = 48.0D;

    private record DockingSnapshot(
            ServerSubLevel otherSubLevel,
            AvionicsModuleBlockEntity otherComputer,
            Vector3d ownAnchorLocal,
            Vector3d otherAnchorLocal,
            Quaterniond relativeOrientation,
            double distance,
            double relativeSpeed,
            double closestApproachDistance,
            double timeToClosestApproach,
            double alignmentDegrees,
            OrbitalMechanicsSimulation.RendezvousStatus status
    ) {
    }

    public AvionicsModuleBlockEntity(BlockPos pos, BlockState state) {
        super(OrbitalBlockEntities.AVIONICS_MODULE.get(), pos, state);
    }

    public boolean isComputerModule() { return getBlockState().is(OrbitalBlocks.FLIGHT_COMPUTER.get()); }
    public boolean isDisplayModule() { return getBlockState().is(OrbitalBlocks.MFD_DISPLAY.get()); }
    public boolean isControlModule() { return getBlockState().is(OrbitalBlocks.FLIGHT_CONTROL_PANEL.get()); }
    public boolean isLifeSupportModule() { return getBlockState().is(OrbitalBlocks.LIFE_SUPPORT_UNIT.get()); }
    public boolean isPowerModule() { return getBlockState().is(OrbitalBlocks.POWER_CELL.get()); }
    public boolean isEngineControlModule() { return getBlockState().is(OrbitalBlocks.ENGINE_CONTROL.get()); }
    public boolean isDockingPortModule() { return getBlockState().is(OrbitalBlocks.DOCKING_PORT.get()); }
    public boolean isRoverControllerModule() { return getBlockState().is(OrbitalBlocks.ROVER_CONTROLLER.get()); }
    private boolean isDockingNode() { return isComputerModule() || isDockingPortModule(); }
    public boolean isPowered() {
        return isPowerModule() ? powered && !powerState.isDepleted()
                : powered && (linkedPowerUnitPos == null || externalPowerAvailable);
    }
    public double getPowerCharge() { return powerState.charge(); }
    public double getPowerPercentage() { return powerState.percentage(); }
    public boolean isPowerOutputEnabled() { return powerState.outputEnabled(); }
    public String[] getPowerRows() {
        return new String[]{
                "-- POWER CELL --",
                String.format(Locale.ROOT, "CHARGE %5.1f%%", powerState.percentage()),
                String.format(Locale.ROOT, "ENERGY %6.1f", powerState.charge()),
                "OUTPUT " + (isPowered() ? "ONLINE" : "OFFLINE"),
                powerState.isDepleted() ? "CELL DEPLETED" : "STORAGE READY",
                "CAPACITY 1000",
                "POWER STATUS",
                "RCLICK: OUTPUT"
        };
    }

    public String[] getEngineControlRows() {
        AvionicsModuleBlockEntity computer = getLinkedComputer();
        if (computer == null) {
            return new String[]{"ENGINE CONTROL", "NO COMPUTER", "LINK SEARCH...", "", "", "", "", "SHIFT: ARM"};
        }
        return computer.getEngineStatusRows();
    }

    private String[] getEngineStatusRows() {
        return new String[]{
                "-- ENGINE CONTROL --",
                "MASTER " + (engineControlState.armed() ? "ARMED" : "SAFE"),
                String.format(Locale.ROOT, "THROTTLE %3.0f%%", engineControlState.throttle() * 100.0F),
                "ENGINES " + activeEngineCount + "/" + engineCount,
                String.format(Locale.ROOT, "THRUST %.0f/%.0f", currentEngineThrust, maximumEngineThrust),
                String.format(Locale.ROOT, "FUEL %d/%dmB", engineFuelAmountMb, engineFuelCapacityMb),
                engineControlCapacityWarning(),
                "R: THROTTLE SHIFT: ARM"
        };
    }

    private String engineControlCapacityWarning() {
        if (!engineControlWasLinked) return "CONTROL LINK OFF";
        if (engineFuelCapacityMb > 0 && engineFuelAmountMb <= 0) return "FUEL EMPTY / NO START";
        return "CONTROL LINK OK";
    }

    private void cycleEngineThrottle() {
        engineControlState = engineControlState.nextThrottle();
        updateEngineControlState();
    }

    private void toggleEngineMaster() {
        engineControlState = engineControlState.toggleArm();
        updateEngineControlState();
    }

    private void updateEngineControlState() {
        Level level = getLevel();
        if (level != null && !level.isClientSide && isComputerModule()) {
            scanAndControlEngines(level, true);
        } else {
            syncClient();
        }
    }

    private boolean drawPower(double amount) {
        if (!isPowerModule() || !isPowered() || !powerState.canSupply(amount)) return false;
        int oldPercent = (int) Math.floor(powerState.percentage());
        powerState = powerState.consume(amount);
        int newPercent = (int) Math.floor(powerState.percentage());
        if (newPercent != oldPercent) syncClient();
        return true;
    }

    public boolean refillPower(double amount) {
        if (!isPowerModule() || amount <= 0.0D || powerState.charge() >= PowerStorageSimulation.CAPACITY) {
            return false;
        }
        powerState = powerState.recharge(amount);
        lastPowerDisplayPercent = (int) Math.floor(powerState.percentage());
        syncClient();
        return true;
    }
    public double getLifeSupportOxygen() { return lifeSupportState.oxygen(); }
    public double getLifeSupportPressure() { return lifeSupportState.pressure(); }
    public int getLifeSupportCrew() { return lifeSupportState.crew(); }
    public boolean isVentOpen() { return lifeSupportState.ventOpen(); }
    public boolean isOxygenFlowActive() { return lifeSupportState.oxygenFlowActive(); }
    public int getLifeSupportAlertLevel() { return lifeSupportState.alertLevel(); }
    public String getLifeSupportStatusLabel() { return lifeSupportState.statusLabel(); }

    public boolean refillOxygen(double amount) {
        if (!isLifeSupportModule() || amount <= 0.0D
                || lifeSupportState.oxygen() >= LifeSupportSimulation.MAX_OXYGEN) return false;
        lifeSupportState = lifeSupportState.withOxygenAdded(amount);
        lastLifeSupportOxygen = (int) Math.floor(lifeSupportState.oxygen());
        syncClient();
        return true;
    }


    public boolean isNetworkPowered() { return isComputerModule() ? powered : networkPowered; }
    public boolean hasComputerLink() { return isComputerModule() || linkedComputerPos != null; }
    public boolean isTelemetryLinked() { return telemetryLinked; }
    public double getAtmosphericDensityRatio() { return currentAtmosphericDensityRatio; }
    public double getAltitude() { return altitude; }
    public OrbitalFlightSimulation.Phase getFlightPhase() { return flightState.phase(); }
    public String getFlightCurrentBodyId() { return flightState.currentBodyId(); }
    public String getFlightTargetBodyId() { return flightState.targetBodyId(); }

    public void onOrbitalSpaceFrameTransition(
            ServerSubLevel movedSubLevel, String bodyId, boolean toDeepSpace, long gameTime) {
        if (toDeepSpace) {
            descentTargetReady = false;
            descentTargetBodyId = "";
        } else if (flightState.phase() == OrbitalFlightSimulation.Phase.DESCENT) {
            prepareDescentMotion(movedSubLevel, bodyId, gameTime);
        }
        syncClient();
    }
    public double getHorizontalSpeed() { return horizontalSpeed; }
    public double getVerticalSpeed() { return verticalSpeed; }
    public double getTotalSpeed() { return totalSpeed; }
    public double getPitch() { return pitch; }
    public double getYaw() { return yaw; }
    public double getRoll() { return roll; }
    public double getAngularSpeed() { return angularSpeed; }
    public double getGroundTrack() { return groundTrack; }
    public boolean hasGroundTrack() { return groundTrackValid; }
    public boolean hasTelemetrySource() {
        AvionicsModuleBlockEntity computer = getLinkedComputer();
        return computer != null && computer.isPowered() && computer.isTelemetryLinked();
    }

    public void interact(Player player) {
        if (isPowerModule()) {
            powered = !powered;
            powerState = powerState.withOutput(powered);
            syncClient();
            player.displayClientMessage(Component.literal(
                    powered ? "Выход аккумулятора включён." : "Выход аккумулятора отключён."), true);
            return;
        }
        if (isDockingPortModule()) {
            player.displayClientMessage(Component.literal(
                    isPowered() ? activateDockingAction() : "Стыковочный порт обесточен."), false);
            return;
        }
        if (isRoverControllerModule()) {
            player.displayClientMessage(Component.literal(
                    "РОВЕР: займи кресло пилота. W/S — движение, A/D — поворот."), true);
            return;
        }
        if (isComputerModule()) {
            powered = !powered;
            syncClient();
            player.displayClientMessage(Component.literal(
                    powered ? "Бортовой компьютер включён." : "Бортовой компьютер выключен."), true);
            return;
        }
        if (isDisplayModule()) {
            if (player.isShiftKeyDown()) {
                AvionicsModuleBlockEntity computer = getLinkedComputer();
                String message = computer == null
                        ? "Бортовой компьютер не найден."
                        : displayPage == 13
                                ? computer.activateDockingAction()
                                : displayPage == 5
                                        ? cycleSolarMapZoom()
                                        : computer.activateFlightAction();
                player.displayClientMessage(Component.literal(message), true);
            } else if (displayPage == 7) {
                AvionicsModuleBlockEntity computer = getLinkedComputer();
                if (computer != null && computer.canChooseOrbitalAction()
                        && !computer.landingActionSelected) {
                    computer.landingActionSelected = true;
                    computer.syncClient();
                    player.displayClientMessage(Component.literal(
                            "Действие: LAND | SHIFT+ПКМ — выполнить | ПКМ ещё раз — ENVIRONMENT"), true);
                } else {
                    if (computer != null && computer.landingActionSelected) {
                        computer.landingActionSelected = false;
                        computer.syncClient();
                    }
                    displayPage = 8;
                    syncClient();
                    player.displayClientMessage(Component.literal("MFD: ENVIRONMENT (9/15)"), true);
                }
            } else {
                displayPage = (displayPage + 1) % 15;
                syncClient();
                player.displayClientMessage(Component.literal(
                        "MFD: " + pageName(displayPage) + " (" + (displayPage + 1) + "/14)"), true);
            }
            return;
        }
        if (isEngineControlModule()) {
            AvionicsModuleBlockEntity computer = getLinkedComputer();
            if (computer == null || !computer.isPowered()) {
                player.displayClientMessage(Component.literal("Бортовой компьютер не найден или обесточен."), true);
            } else if (player.isShiftKeyDown()) {
                computer.toggleEngineMaster();
                player.displayClientMessage(Component.literal(
                        computer.engineControlState.armed() ? "Главный контур двигателей ARM." : "Двигатели заблокированы SAFE."), true);
            } else {
                computer.cycleEngineThrottle();
                player.displayClientMessage(Component.literal(
                        String.format(Locale.ROOT, "Заданный газ: %.0f%%", computer.engineControlState.throttle() * 100.0F)), true);
            }
            syncClient();
            return;
        }
        if (isLifeSupportModule()) {
            if (player.isShiftKeyDown()) {
                powered = !powered;
                lifeSupportState = lifeSupportState.withPower(isPowered());
                player.displayClientMessage(Component.literal(
                        powered ? "Система жизнеобеспечения включена." : "Система жизнеобеспечения выключена."), true);
            } else {
                lifeSupportState = lifeSupportState.withVent(!lifeSupportState.ventOpen());
                player.displayClientMessage(Component.literal(
                        lifeSupportState.ventOpen() ? "Клапан вентиляции открыт." : "Клапан вентиляции закрыт."), true);
            }
            syncClient();
            return;
        }
        if (isControlModule() && player.isShiftKeyDown()) {
            AvionicsModuleBlockEntity computer = getLinkedComputer();
            if (computer == null) {
                player.displayClientMessage(Component.literal("Бортовой компьютер не найден."), true);
            } else {
                computer.cycleTarget();
                player.displayClientMessage(Component.literal(
                        "Цель навигации: " + CelestialSystem.findBody(computer.flightState.targetBodyId())
                                .map(CelestialSystem.Body::nameRu).orElse(computer.flightState.targetBodyId())), true);
            }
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
        if (!isPowerModule()) tickPowerConsumer();
        if (isLifeSupportModule()) tickLifeSupport();
        if (isComputerModule()) tickEngineSystems();
        if (++scanTicks < SCAN_INTERVAL) return;
        scanTicks = 0;

        BlockPos oldComputer = linkedComputerPos;
        BlockPos oldCapsule = linkedCapsulePos;
        BlockPos oldLifeSupport = linkedLifeSupportPos;
        BlockPos oldPowerUnit = linkedPowerUnitPos;
        BlockPos oldEngineControl = linkedEngineControlPos;
        boolean oldPower = networkPowered;
        if (isPowerModule()) {
            linkedComputerPos = null;
            linkedCapsulePos = null;
            linkedLifeSupportPos = null;
            linkedPowerUnitPos = null;
            linkedEngineControlPos = null;
            networkPowered = powered && !powerState.isDepleted();
        } else if (isComputerModule()) {
            linkedComputerPos = null;
            linkedCapsulePos = findNearest(worldPosition, RANGE, 5,
                    be -> be instanceof CommandCapsuleBlockEntity);
            linkedLifeSupportPos = findNearest(worldPosition, RANGE, 5,
                    be -> be instanceof AvionicsModuleBlockEntity module
                            && module != this && module.isLifeSupportModule());
            linkedPowerUnitPos = findNearest(worldPosition, RANGE, 5,
                    be -> be instanceof AvionicsModuleBlockEntity module
                            && module != this && module.isPowerModule());
            linkedEngineControlPos = findNearest(worldPosition, RANGE, 5,
                    be -> be instanceof AvionicsModuleBlockEntity module
                            && module != this && module.isEngineControlModule());
            externalPowerAvailable = true;
            networkPowered = isPowered();
        } else {
            linkedComputerPos = findNearest(worldPosition, RANGE, 5,
                    be -> be instanceof AvionicsModuleBlockEntity module
                            && module != this && module.isComputerModule());
            AvionicsModuleBlockEntity computer = linkedComputerPos != null
                    && level.getBlockEntity(linkedComputerPos) instanceof AvionicsModuleBlockEntity module
                    ? module : null;
            networkPowered = computer != null && computer.isPowered();
            linkedCapsulePos = computer == null ? null : computer.getLinkedCapsulePos();
            linkedLifeSupportPos = computer == null ? null : computer.getLinkedLifeSupportPos();
            linkedPowerUnitPos = computer == null ? null : computer.getLinkedPowerUnitPos();
            linkedEngineControlPos = computer == null ? null : computer.getLinkedEngineControlPos();
            externalPowerAvailable = computer == null || computer.isPowered();
        }
        if (!samePos(oldComputer, linkedComputerPos) || !samePos(oldCapsule, linkedCapsulePos)
                || !samePos(oldLifeSupport, linkedLifeSupportPos)
                || !samePos(oldPowerUnit, linkedPowerUnitPos)
                || !samePos(oldEngineControl, linkedEngineControlPos)
                || oldPower != networkPowered) syncClient();
    }

    private void tickPowerConsumer() {
        if (isPowerModule()) return;
        boolean previousAvailability = externalPowerAvailable;
        if (linkedPowerUnitPos == null) {
            externalPowerAvailable = true;
        } else {
            Level level = getLevel();
            AvionicsModuleBlockEntity source = level != null
                    && level.getBlockEntity(linkedPowerUnitPos) instanceof AvionicsModuleBlockEntity module
                    && module.isPowerModule() ? module : null;
            double demand = isComputerModule() ? 0.0002D
                    : isLifeSupportModule() ? 0.001D
                    : isDisplayModule() ? 0.00005D : 0.0001D;
            externalPowerAvailable = source != null && source.drawPower(demand);
        }
        if (previousAvailability != externalPowerAvailable) syncClient();
    }

    private void tickEngineSystems() {
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        long now = level.getGameTime();
        if (now == lastEngineScanGameTime) return;
        lastEngineScanGameTime = now;
        if (++engineScanTicks < 40) return;
        engineScanTicks = 0;
        scanAndControlEngines(level, false);
    }

    private void scanAndControlEngines(Level level, boolean forceSync) {
        boolean controlLinked = isPowered() && linkedEngineControlPos != null
                && level.getBlockEntity(linkedEngineControlPos) instanceof AvionicsModuleBlockEntity panel
                && panel.isEngineControlModule() && panel.isPowered();
        boolean previousLink = engineControlWasLinked;
        int previousCount = engineCount;
        int previousActive = activeEngineCount;
        int previousFuel = engineFuelAmountMb;
        int previousFuelCapacity = engineFuelCapacityMb;
        double previousThrust = currentEngineThrust;
        double previousMaximum = maximumEngineThrust;

        int engines = 0;
        int active = 0;
        int fuel = 0;
        int fuelCapacity = 0;
        double thrust = 0.0D;
        double maxThrust = 0.0D;
        Vector3d thrustDirectionLocal = new Vector3d();
        for (int dx = -24; dx <= 24; dx++) {
            for (int dy = -8; dy <= 8; dy++) {
                for (int dz = -24; dz <= 24; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 32) continue;
                    BlockPos candidate = worldPosition.offset(dx, dy, dz);
                    if (!level.hasChunkAt(candidate)) continue;
                    if (!(level.getBlockEntity(candidate) instanceof AbstractThrusterBlockEntity thruster)
                            || !thruster.isController()) continue;
                    engines++;
                    double engineThrust = Math.max(0.0D, thruster.getCurrentThrust());
                    if (engineThrust > 0.01D) active++;
                    thrust += engineThrust;
                    double engineMaximum = Math.max(0.0D, thruster.getMaxThrustPn());
                    maxThrust += engineMaximum;
                    if (engineMaximum > 0.01D) {
                        Vector3d direction = new Vector3d(thruster.getThrustDirectionLocal());
                        if (finite(direction) && direction.lengthSquared() > 1.0E-8D) {
                            thrustDirectionLocal.fma(engineMaximum, direction.normalize());
                        }
                    }
                    if (thruster instanceof ThrusterBlockEntity liquidThruster) {
                        fuel += Math.max(0, liquidThruster.getFuelAmountMb());
                        fuelCapacity += Math.max(0, liquidThruster.getFuelCapacityMb());
                    }

                    // The engine-control unit deliberately takes ownership of
                    // Propulsion's digital input. Without that panel, manual
                    // redstone/peripheral behaviour is left untouched.
                    if (controlLinked) {
                        thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.PERIPHERAL);
                        thruster.setDigitalInput(engineControlState.output(isPowered(), controlLinked));
                    } else if (previousLink) {
                        thruster.setDigitalInput(0.0F);
                        thruster.setControlMode(AbstractThrusterBlockEntity.ControlMode.NORMAL);
                    }
                }
            }
        }

        engineControlWasLinked = controlLinked;
        engineCount = engines;
        activeEngineCount = active;
        currentEngineThrust = thrust;
        maximumEngineThrust = maxThrust;
        engineThrustDirectionLocalX = thrustDirectionLocal.x;
        engineThrustDirectionLocalY = thrustDirectionLocal.y;
        engineThrustDirectionLocalZ = thrustDirectionLocal.z;
        engineFuelAmountMb = fuel;
        engineFuelCapacityMb = fuelCapacity;

        if (forceSync || previousLink != engineControlWasLinked || previousCount != engines
                || previousActive != active || previousFuel != fuel || previousFuelCapacity != fuelCapacity
                || Math.abs(previousThrust - thrust) > 0.01D
                || Math.abs(previousMaximum - maxThrust) > 0.01D) {
            syncClient();
        }
    }

    private void tickLifeSupport() {
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        int previousOxygen = (int) Math.floor(lifeSupportState.oxygen());
        int previousPressure = (int) Math.round(lifeSupportState.pressure());
        int previousCrew = lifeSupportState.crew();
        int previousAlert = lifeSupportState.alertLevel();

        AABB bounds = new AABB(worldPosition).inflate(8.0D);
        int crew = level.getEntitiesOfClass(Player.class, bounds,
                player -> player.isAlive() && !player.isSpectator()).size();
        lifeSupportState = lifeSupportState.withPower(isPowered()).tick(crew);

        int oxygen = (int) Math.floor(lifeSupportState.oxygen());
        int pressure = (int) Math.round(lifeSupportState.pressure());
        int alert = lifeSupportState.alertLevel();
        if (alert != previousAlert) {
            String message = alert == 2
                    ? (lifeSupportState.pressure() <= 20.0D
                            ? "КРИТИЧЕСКОЕ ДАВЛЕНИЕ В КАБИНЕ!"
                            : "КРИТИЧЕСКИЙ ЗАПАС КИСЛОРОДА!")
                    : alert == 1
                            ? (lifeSupportState.pressure() <= 70.0D
                                    ? "НИЗКОЕ ДАВЛЕНИЕ В КАБИНЕ."
                                    : "ЗАПАС КИСЛОРОДА НИЗКИЙ.")
                            : "СИСТЕМА ЖИЗНЕОБЕСПЕЧЕНИЯ В НОРМЕ.";
            level.getEntitiesOfClass(Player.class, bounds,
                    player -> player.isAlive() && !player.isSpectator())
                    .forEach(player -> player.displayClientMessage(Component.literal(message), true));
        }

        if (oxygen != lastLifeSupportOxygen || pressure != lastLifeSupportPressure
                || crew != previousCrew || alert != lastLifeSupportAlert) {
            lastLifeSupportOxygen = oxygen;
            lastLifeSupportPressure = pressure;
            lastLifeSupportCrew = crew;
            lastLifeSupportAlert = alert;
            syncClient();
        }
    }

    public String[] getLifeSupportRows() {
        AvionicsModuleBlockEntity battery = findLinkedPowerModule();
        return new String[]{
                "-- LIFE SUPPORT --",
                String.format(Locale.ROOT, "O2  %5.1f%%", lifeSupportState.oxygen()),
                String.format(Locale.ROOT, "PRS %5.1f kPa", lifeSupportState.pressure()),
                "CREW " + lifeSupportState.crew(),
                "FLOW " + (lifeSupportState.oxygenFlowActive() ? "ON" : "OFF"),
                "VENT " + (lifeSupportState.ventOpen() ? "OPEN" : "SEALED"),
                "POWER " + (isPowered() ? "ONLINE" : "OFFLINE"),
                battery == null ? "RCLICK: VENT SHIFT: POWER"
                        : String.format(Locale.ROOT, "CELL %3.0f%%", battery.getPowerPercentage())
        };
    }

    @Override
    public void sable$tick(ServerSubLevel subLevel) {
        serverTick();
        if (isComputerModule()) {
            tickPhysicsTelemetry(subLevel);
            captureSolarSystemAnchor(subLevel);
            tickFlightSimulation(subLevel);
            OrbitalSpaceTransitionHandler.checkIfNeeded(this, subLevel);
        }
        if (isDockingNode()) {
            tickDockingTelemetry(subLevel);
        }
    }

    @Override
    public void sable$physicsTick(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep) {
        if ((!isComputerModule() && !isRoverControllerModule())
                || handle == null || !handle.isValid()) return;
        if (isRoverControllerModule()) {
            tickRoverDrive(subLevel, handle, timeStep);
            return;
        }
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel) || level.isClientSide) return;
        if (!Double.isFinite(timeStep) || timeStep <= 0.0D || timeStep > 0.25D) return;

        long now = level.getGameTime();
        boolean inertialFrame = serverLevel.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        Vector3d ship = new Vector3d(subLevel.logicalPose().position());
        if (!finite(ship)) return;
        SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
        if (!system.isInitialized()) {
            if (inertialFrame) return;
            system.initializeIfAbsent(flightState.currentBodyId(), ship.x, ship.z, now);
        }
        if (system.isInitialized() && !solarSystemAnchored) {
            solarSystemOffsetX = system.originX();
            solarSystemOffsetZ = system.originZ();
            solarSystemAnchored = true;
        }
        if (!system.isInitialized()) return;

        Vector3d velocity = handle.getLinearVelocity(new Vector3d());
        if (!finite(velocity)) return;
        OrbitalMechanicsSimulation.Vector3 craftPosition =
                new OrbitalMechanicsSimulation.Vector3(ship.x, ship.y, ship.z);
        OrbitalMechanicsSimulation.Vector3 craftVelocity =
                new OrbitalMechanicsSimulation.Vector3(velocity.x, velocity.y, velocity.z);
        String atmosphericBodyId = switch (flightState.phase()) {
            case TRANSFER, DESCENT -> flightState.targetBodyId();
            default -> flightState.currentBodyId();
        };
        String gravityBodyId = atmosphericBodyId;
        if (flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER) {
            CelestialSystem.Position targetCentre = OrbitalPhysicsSimulation.centre(
                    flightState.targetBodyId(), system, now, inertialFrame);
            double targetDistance = craftPosition.subtract(new OrbitalMechanicsSimulation.Vector3(
                    targetCentre.x(), targetCentre.y(), targetCentre.z())).length();
            double targetSoi = OrbitalPhysicsSimulation.sphereOfInfluenceRadius(
                    flightState.targetBodyId(), system, now, inertialFrame);
            gravityBodyId = targetSoi > 0.0D && targetDistance <= targetSoi
                    ? flightState.targetBodyId() : "sol";
        }
        OrbitalMechanicsSimulation.Vector3 gravity = OrbitalPhysicsSimulation.gravityAt(
                gravityBodyId, craftPosition, system, now, inertialFrame);
        boolean deepSpaceTransit = flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER
                && "sol".equals(gravityBodyId);
        double atmosphericAltitude = deepSpaceTransit ? 0.0D
                : OrbitalPhysicsSimulation.altitudeAboveSurface(
                        atmosphericBodyId, craftPosition, system, now, inertialFrame);
        CelestialEnvironmentSimulation.Conditions atmosphericConditions = deepSpaceTransit
                ? CelestialEnvironmentSimulation.deepSpace()
                : CelestialEnvironmentSimulation.conditionsAt(atmosphericBodyId, atmosphericAltitude);
        double densityRatio = deepSpaceTransit ? 0.0D
                : CelestialEnvironmentSimulation.densityRatioAt(atmosphericBodyId, atmosphericAltitude);
        currentAtmosphericDensityRatio = densityRatio;
        currentAtmosphericAltitude = atmosphericAltitude;
        OrbitalMechanicsSimulation.Vector3 localAirVelocity = deepSpaceTransit
                ? craftVelocity : craftVelocity.subtract(
                        OrbitalPhysicsSimulation.orbitalVelocity(atmosphericBodyId, now, inertialFrame));
        Vector3d airVelocity = new Vector3d(
                localAirVelocity.x(), localAirVelocity.y(), localAirVelocity.z());
        AtmosphericHeatingSimulation.State previousThermalState = atmosphericHeatingState;
        double countedSurface = lastShieldedHullBlocks + lastExposedHullBlocks;
        double shieldCoverage = countedSurface <= 0.0D ? 0.0D
                : lastShieldedHullBlocks / countedSurface;
        atmosphericHeatingState = AtmosphericHeatingSimulation.tick(
                previousThermalState, densityRatio, atmosphericConditions.temperatureC(),
                localAirVelocity.length(), timeStep, shieldCoverage);
        if (atmosphericHeatingState.alertLevel() != previousThermalState.alertLevel()
                || lastAtmosphericHeatSyncTick == Long.MIN_VALUE
                || now - lastAtmosphericHeatSyncTick >= 10L) {
            lastAtmosphericHeatSyncTick = now;
            syncClient();
        }
        if (!deepSpaceTransit) {
            gravity = gravity.add(OrbitalPhysicsSimulation.atmosphericDrag(
                    atmosphericBodyId, craftPosition, craftVelocity, system, now, inertialFrame));
        }

        Vector3d worldGravity = new Vector3d(DimensionPhysicsData.getGravity(level));
        if (!finite(worldGravity)) worldGravity.set(0.0D, -OrbitalMechanicsSimulation.STANDARD_GRAVITY, 0.0D);
        Vector3d worldCorrection = new Vector3d(gravity.x(), gravity.y(), gravity.z()).sub(worldGravity);
        double mass = subLevel.getMassTracker().getMass();
        if (!Double.isFinite(mass) || mass <= 0.0D) return;

        worldCorrection.mul(mass * timeStep);
        Quaterniond orientation = new Quaterniond(subLevel.logicalPose().orientation());
        if (!Double.isFinite(orientation.x) || !Double.isFinite(orientation.y)
                || !Double.isFinite(orientation.z) || !Double.isFinite(orientation.w)
                || orientation.lengthSquared() < 1.0E-8D) return;
        orientation.normalize();
        tickPlannedManeuver(serverLevel, subLevel, handle, orientation, ship, velocity,
                mass, now, inertialFrame, system);
        tickTransferDepartureBurn(serverLevel, orientation, mass, timeStep);
        tickAtmosphericEntryEffects(serverLevel, ship, airVelocity, densityRatio, now);
        tickSonicShockwave(serverLevel, ship, airVelocity, densityRatio, now);
        tickExposedHullDamage(serverLevel, subLevel, airVelocity, orientation, densityRatio, now);
        Vector3d localImpulse = orientation.transformInverse(worldCorrection, new Vector3d());
        if (finite(localImpulse) && localImpulse.lengthSquared() > 1.0E-12D
                && !tryApplyLinearImpulse(handle, localImpulse)) {
            return;
        }
    }

    /** Receives bounded pilot input. A missing keep-alive automatically releases the drive. */
    public void setRoverInput(int throttle, int steering) {
        Level level = getLevel();
        if (!(level instanceof ServerLevel) || !isRoverControllerModule()) return;
        if (!isPowered()) {
            roverThrottle = 0.0D;
            roverSteering = 0.0D;
            return;
        }
        roverThrottle = Math.max(-1.0D, Math.min(1.0D, throttle));
        roverSteering = Math.max(-1.0D, Math.min(1.0D, steering));
        lastRoverInputTick = level.getGameTime();
    }

    private void tickRoverDrive(ServerSubLevel subLevel, RigidBodyHandle handle, double timeStep) {
        Level level = getLevel();
        if (!(level instanceof ServerLevel) || !isPowered()
                || !Double.isFinite(timeStep) || timeStep <= 0.0D || timeStep > 0.25D) return;
        long now = level.getGameTime();
        if (lastRoverInputTick == Long.MIN_VALUE || now - lastRoverInputTick > 9L) {
            roverThrottle = 0.0D;
            roverSteering = 0.0D;
            return;
        }
        double mass = subLevel.getMassTracker().getMass();
        if (!Double.isFinite(mass) || mass <= 0.0D) return;

        Quaterniond orientation = new Quaterniond(subLevel.logicalPose().orientation());
        if (!Double.isFinite(orientation.x) || !Double.isFinite(orientation.y)
                || !Double.isFinite(orientation.z) || !Double.isFinite(orientation.w)
                || orientation.lengthSquared() < 1.0E-8D) return;
        orientation.normalize();

        Direction facing = getBlockState().getValue(AvionicsModuleBlock.FACING);
        Vector3d forward = new Vector3d(facing.getStepX(), 0.0D, facing.getStepZ());
        if (forward.lengthSquared() < 1.0E-8D) return;
        forward.normalize();

        Vector3d worldVelocity = handle.getLinearVelocity(new Vector3d());
        Vector3d localVelocity = orientation.transformInverse(worldVelocity, new Vector3d());
        Vector3d localAngularVelocity = orientation.transformInverse(
                handle.getAngularVelocity(new Vector3d()), new Vector3d());
        if (!finite(localVelocity) || !finite(localAngularVelocity)) return;

        double forwardSpeed = localVelocity.dot(forward);
        RoverDriveSimulation.Impulse impulse = RoverDriveSimulation.calculate(
                roverThrottle, roverSteering, forwardSpeed, localAngularVelocity.y, mass, timeStep);
        if (!impulse.isFinite()) return;

        Vector3d linearImpulse = new Vector3d(forward).mul(impulse.linear());
        if (finite(linearImpulse) && linearImpulse.lengthSquared() > 1.0E-10D
                && !tryApplyLinearImpulse(handle, linearImpulse)) {
            roverThrottle = 0.0D;
            roverSteering = 0.0D;
            return;
        }
        if (Math.abs(impulse.yaw()) > 1.0E-10D
                && !tryApplyAngularImpulse(handle, new Vector3d(0.0D, impulse.yaw(), 0.0D))) {
            roverThrottle = 0.0D;
            roverSteering = 0.0D;
        }
    }

    private void tickAtmosphericEntryEffects(ServerLevel level, Vector3d ship,
                                              Vector3d velocity, double densityRatio, long now) {
        if (!ThermalProtectionSimulation.shouldRenderEntryEffects(densityRatio, velocity.length())) return;
        if (lastAtmosphericEffectsTick != Long.MIN_VALUE && now - lastAtmosphericEffectsTick < 3L) return;
        lastAtmosphericEffectsTick = now;
        Vector3d flow = new Vector3d(velocity).normalize();
        Vector3d front = new Vector3d(ship).fma(3.0D, flow);
        int intensity = (int) Math.max(2.0D, Math.min(14.0D,
                2.0D + densityRatio * velocity.length() * 0.12D));
        level.sendParticles(ParticleTypes.FLAME, front.x, front.y, front.z,
                intensity, 1.2D, 1.2D, 1.2D, 0.025D);
        level.sendParticles(ParticleTypes.SMOKE, front.x, front.y, front.z,
                Math.max(1, intensity / 2), 1.6D, 1.4D, 1.6D, 0.012D);
    }

    private void tickSonicShockwave(ServerLevel level, Vector3d ship,
                                     Vector3d velocity, double densityRatio, long now) {
        double speed = velocity.length();
        if (!ThermalProtectionSimulation.shouldCreateSonicShockwave(densityRatio, speed)) {
            if (speed < 76.5D || densityRatio < 0.05D) supersonicActive = false;
            return;
        }
        if (supersonicActive || (lastSonicBoomTick != Long.MIN_VALUE
                && now - lastSonicBoomTick < 40L)) return;
        supersonicActive = true;
        lastSonicBoomTick = now;

        Vector3d axis = new Vector3d(velocity).normalize();
        Vector3d reference = Math.abs(axis.y) < 0.9D
                ? new Vector3d(0.0D, 1.0D, 0.0D) : new Vector3d(1.0D, 0.0D, 0.0D);
        Vector3d u = axis.cross(reference, new Vector3d()).normalize();
        Vector3d v = axis.cross(u, new Vector3d()).normalize();
        for (int ring = 0; ring < 3; ring++) {
            double radius = 2.0D + ring * 1.7D;
            int points = 20 + ring * 12;
            for (int i = 0; i < points; i++) {
                double angle = Math.PI * 2.0D * i / points;
                double dx = radius * (u.x * Math.cos(angle) + v.x * Math.sin(angle));
                double dy = radius * (u.y * Math.cos(angle) + v.y * Math.sin(angle));
                double dz = radius * (u.z * Math.cos(angle) + v.z * Math.sin(angle));
                level.sendParticles(ParticleTypes.CLOUD,
                        ship.x + dx, ship.y + dy, ship.z + dz,
                        1, 0.08D, 0.08D, 0.08D, 0.015D);
            }
        }
        level.sendParticles(ParticleTypes.POOF, ship.x, ship.y, ship.z,
                8, 0.6D, 0.6D, 0.6D, 0.01D);
    }

    private void tickExposedHullDamage(ServerLevel level, ServerSubLevel subLevel,
                                       Vector3d worldVelocity, Quaterniond orientation,
                                       double densityRatio, long now) {
        if (lastHullDamageScanTick != Long.MIN_VALUE && now - lastHullDamageScanTick < 5L) return;
        long elapsedTicks = lastHullDamageScanTick == Long.MIN_VALUE
                ? 5L : Math.max(1L, Math.min(40L, now - lastHullDamageScanTick));
        lastHullDamageScanTick = now;
        double elapsedSeconds = elapsedTicks / 20.0D;
        double speed = worldVelocity.length();
        if (speed < ThermalProtectionSimulation.MIN_ENTRY_SPEED
                || densityRatio < ThermalProtectionSimulation.MIN_DAMAGE_DENSITY) {
            hullExposureSeconds.replaceAll((packed, value) -> Math.max(0.0D, value - elapsedSeconds * 0.35D));
            hullExposureSeconds.entrySet().removeIf(entry -> entry.getValue() <= 0.01D);
            shieldWearSeconds.replaceAll((packed, value) -> Math.max(0.0D, value - elapsedSeconds * 0.12D));
            shieldWearSeconds.entrySet().removeIf(entry -> entry.getValue() <= 0.01D);
            lastShieldedHullBlocks = 0;
            lastExposedHullBlocks = 0;
            lastDeployedParachutes = countDeployedParachutes(subLevel);
            return;
        }

        var bounds = subLevel.getPlot().getBoundingBox();
        if (bounds == null || bounds.volume() <= 0L) return;
        long volume = (long) (bounds.maxX() - bounds.minX() + 1)
                * (long) (bounds.maxY() - bounds.minY() + 1)
                * (long) (bounds.maxZ() - bounds.minZ() + 1);
        if (volume <= 0L || volume > 131_072L) return;

        Vector3d localFlow = orientation.transformInverse(new Vector3d(worldVelocity), new Vector3d());
        if (!finite(localFlow) || localFlow.lengthSquared() < 1.0E-8D) return;
        localFlow.normalize();
        Set<Long> exposedNow = new HashSet<>();
        Set<Long> shieldedNow = new HashSet<>();
        int shielded = 0;
        int exposed = 0;
        int broken = 0;
        int failedShieldTiles = 0;

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        outer:
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    pos.set(x, y, z);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir()) continue;

                    // Every exposed face is considered, including the underside
                    // when the craft is descending and oblique faces when tilted.
                    double incidence = 0.0D;
                    for (Direction face : Direction.values()) {
                        double dot = localFlow.x * face.getStepX()
                                + localFlow.y * face.getStepY()
                                + localFlow.z * face.getStepZ();
                        if (dot <= 0.12D || !level.isEmptyBlock(pos.relative(face))) continue;
                        incidence = Math.max(incidence, dot);
                    }
                    if (incidence <= 0.12D) continue;

                    BlockEntity blockEntity = level.getBlockEntity(pos);
                    if (isThermalShielded(state, blockEntity)) {
                        shielded++;
                        long packed = pos.asLong();
                        shieldedNow.add(packed);
                        hullExposureSeconds.remove(packed);
                        double wear = ThermalProtectionSimulation.nextShieldWear(
                                shieldWearSeconds.getOrDefault(packed, 0.0D),
                                densityRatio, speed, incidence, elapsedSeconds);
                        if (ThermalProtectionSimulation.shouldFailShield(wear)) {
                            BlockPos wornTile = pos.immutable();
                            if (level.destroyBlock(wornTile, true)) {
                                shieldWearSeconds.remove(packed);
                                totalShieldTilesFailed++;
                                failedShieldTiles++;
                                level.sendParticles(ParticleTypes.FLAME,
                                        wornTile.getX() + 0.5D, wornTile.getY() + 0.5D, wornTile.getZ() + 0.5D,
                                        5, 0.2D, 0.2D, 0.2D, 0.015D);
                                if (failedShieldTiles >= 8) break outer;
                            }
                        } else {
                            shieldWearSeconds.put(packed, wear);
                        }
                        continue;
                    }

                    exposed++;
                    long packed = pos.asLong();
                    exposedNow.add(packed);
                    double exposure = ThermalProtectionSimulation.nextExposure(
                            hullExposureSeconds.getOrDefault(packed, 0.0D),
                            densityRatio, speed, incidence, elapsedSeconds);
                    if (ThermalProtectionSimulation.shouldBreakHull(exposure)) {
                        BlockPos brokenPos = pos.immutable();
                        if (level.destroyBlock(brokenPos, true)) {
                            hullExposureSeconds.remove(packed);
                            level.sendParticles(ParticleTypes.SMOKE,
                                    brokenPos.getX() + 0.5D, brokenPos.getY() + 0.5D, brokenPos.getZ() + 0.5D,
                                    8, 0.25D, 0.25D, 0.25D, 0.02D);
                            broken++;
                            if (broken >= 8) break outer;
                        }
                    } else {
                        hullExposureSeconds.put(packed, exposure);
                    }
                    if (hullExposureSeconds.size() > 2_048) hullExposureSeconds.clear();
                }
            }
        }
        hullExposureSeconds.keySet().removeIf(packed -> !exposedNow.contains(packed));
        shieldWearSeconds.keySet().removeIf(packed -> !shieldedNow.contains(packed));
        lastShieldedHullBlocks = shielded;
        lastExposedHullBlocks = exposed;
        lastDeployedParachutes = countDeployedParachutes(subLevel);
        if (broken > 0 || failedShieldTiles > 0) syncClient();
    }

    private int countDeployedParachutes(ServerSubLevel subLevel) {
        int count = 0;
        for (var actor : subLevel.getPlot().getBlockEntityActors()) {
            if (actor instanceof ParachuteBlockEntity parachute && parachute.isDeployed()) count++;
        }
        return count;
    }

    private static Direction dominantDirection(Vector3d velocity) {
        double ax = Math.abs(velocity.x), ay = Math.abs(velocity.y), az = Math.abs(velocity.z);
        if (ax >= ay && ax >= az) return velocity.x >= 0.0D ? Direction.EAST : Direction.WEST;
        if (ay >= ax && ay >= az) return velocity.y >= 0.0D ? Direction.UP : Direction.DOWN;
        return velocity.z >= 0.0D ? Direction.SOUTH : Direction.NORTH;
    }

    private static boolean isThermalShielded(BlockState state, BlockEntity blockEntity) {
        if (state.is(THERMAL_SHIELD_BLOCKS)) return true;
        if (blockEntity == null) return false;
        try {
            Method method = blockEntity.getClass().getMethod("getMaterial");
            Object material = method.invoke(blockEntity);
            return material instanceof BlockState materialState && materialState.is(THERMAL_SHIELD_MATERIALS);
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return false;
        }
    }

    private void tickTransferDepartureBurn(
            ServerLevel level, Quaterniond orientation, double mass, double timeStep) {
        boolean transferBurn = flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER;
        boolean deorbitBurn = flightState.phase() == OrbitalFlightSimulation.Phase.DESCENT && descentBurnPlanned;
        boolean nodeBurn = manualManeuverBurnActive
                && (flightState.phase() == OrbitalFlightSimulation.Phase.LOW_ORBIT
                    || flightState.phase() == OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT);
        if ((!transferBurn && !deorbitBurn && !nodeBurn)
                || !transferBurnActive || !engineControlState.armed()
                || engineControlState.throttle() <= 0.0F || !engineControlWasLinked
                || transferBurnRequiredDeltaV <= 0.0D || mass <= 0.0D) return;

        Vector3d localThrust = new Vector3d(
                engineThrustDirectionLocalX, engineThrustDirectionLocalY, engineThrustDirectionLocalZ);
        Vector3d desiredDirection = new Vector3d(
                transferBurnDirectionX, transferBurnDirectionY, transferBurnDirectionZ);
        if (!finite(localThrust) || !finite(desiredDirection)
                || localThrust.lengthSquared() < 1.0E-8D
                || desiredDirection.lengthSquared() < 1.0E-8D) {
            transferBurnAlignment = 0.0D;
            return;
        }

        Vector3d worldThrustDirection = orientation.transform(
                localThrust.normalize(), new Vector3d()).normalize();
        double thrustMagnitude = Math.max(0.0D, currentEngineThrust);
        if (!Double.isFinite(thrustMagnitude) || thrustMagnitude < 0.01D) {
            transferBurnAlignment = 0.0D;
            return;
        }
        desiredDirection.normalize();
        transferBurnAlignment = worldThrustDirection.dot(desiredDirection);
        if (!Double.isFinite(transferBurnAlignment) || transferBurnAlignment < 0.75D) return;

        transferBurnProgress += OrbitalMechanicsSimulation.projectedDeltaV(
                thrustMagnitude, mass, timeStep, transferBurnAlignment);
        if (!Double.isFinite(transferBurnProgress)) transferBurnProgress = 0.0D;
        if (transferBurnProgress + 1.0E-6D < transferBurnRequiredDeltaV) return;

        transferBurnProgress = transferBurnRequiredDeltaV;
        transferBurnActive = false;
        engineControlState = EngineControlSimulation.State.safe();
        scanAndControlEngines(level, true);
        if (nodeBurn) {
            manualManeuverBurnActive = false;
            manualManeuverPlanned = false;
            if (activeManeuverId >= 0) {
                int completedId = activeManeuverId;
                maneuverPlans.removeIf(plan -> plan.id() == completedId);
            }
            activeManeuverId = -1;
            activeManeuverProgradeDeltaV = 0.0D;
            activeManeuverNormalDeltaV = 0.0D;
            activeManeuverRadialDeltaV = 0.0D;
            manualManeuverBurnTick = Long.MIN_VALUE;
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Орбитальный манёвр выполнен. Двигатели переведены в SAFE.");
        } else {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    descentBurnPlanned
                            ? "Деорбитальный импульс завершён. Двигатели SAFE; выполняется физическое снижение."
                            : transferCaptureBurnPlanned
                                    ? "Тормозной импульс завершён. Двигатели SAFE; проверяется захват орбиты."
                                    : "Импульс разгона завершён. Двигатели SAFE; далее — свободный перелёт и захват цели.");
            if (descentBurnPlanned) descentBurnPlanned = false;
        }
        syncClient();
    }

    private void captureSolarSystemAnchor(ServerSubLevel subLevel) {
        if (!isComputerModule() || solarSystemAnchored
                || (flightState.phase() != OrbitalFlightSimulation.Phase.SURFACE
                    && flightState.phase() != OrbitalFlightSimulation.Phase.ASCENT)) return;
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        if (!(level instanceof ServerLevel serverLevel)) return;
        Vector3d ship = new Vector3d(subLevel.logicalPose().position());
        SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
        system.initializeIfAbsent(flightState.currentBodyId(), ship.x, ship.z, level.getGameTime());
        solarSystemOffsetX = system.originX();
        solarSystemOffsetZ = system.originZ();
        solarSystemAnchored = system.isInitialized();
        syncClient();
    }

    private void tickFlightSimulation(ServerSubLevel subLevel) {
        if (!isComputerModule()) return;
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        long now = level.getGameTime();
        if (now == lastFlightTick) return;
        lastFlightTick = now;
        boolean inertialFrame = level instanceof ServerLevel world
                && world.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        if (level instanceof ServerLevel serverLevel && !solarVisualReady && !inertialFrame) {
            SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
            if (system.isInitialized()) {
                PlanetSurfaceGenerator.generateSun(serverLevel,
                        (int) Math.round(system.originX()), (int) Math.round(system.originZ()));
                solarVisualReady = true;
                syncClient();
            }
        }
        if (level instanceof ServerLevel serverLevel
                && (lastSatelliteTelemetryTick == Long.MIN_VALUE || now - lastSatelliteTelemetryTick >= 20L)) {
            refreshSatelliteTelemetry(serverLevel);
            lastSatelliteTelemetryTick = now;
        }

        OrbitalFlightSimulation.State previous = flightState;
        OrbitalMechanicsSimulation.OrbitElements orbit = null;
        String referenceBodyId = switch (flightState.phase()) {
            case TRANSFER -> "sol";
            case DESCENT -> flightState.targetBodyId();
            default -> flightState.currentBodyId();
        };
        double referenceRadius = OrbitalPhysicsSimulation.referenceRadius(referenceBodyId);
        if (level instanceof ServerLevel serverLevel) {
            SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
            RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
            if (system.isInitialized() && handle != null && handle.isValid()) {
                Vector3d ship = new Vector3d(subLevel.logicalPose().position());
                Vector3d velocity = handle.getLinearVelocity(new Vector3d());
                String orbitBodyId = switch (flightState.phase()) {
                    case TRANSFER -> "sol";
                    case DESCENT -> flightState.targetBodyId();
                    default -> flightState.currentBodyId();
                };
                orbit = OrbitalPhysicsSimulation.calculateOrbit(
                        orbitBodyId,
                        new OrbitalMechanicsSimulation.Vector3(ship.x, ship.y, ship.z),
                        new OrbitalMechanicsSimulation.Vector3(velocity.x, velocity.y, velocity.z),
                        system, now, inertialFrame);
            }
        }
        updateOrbitTelemetry(orbit, now);
        flightState = OrbitalFlightSimulation.tick(
                flightState, altitude, horizontalSpeed, orbit, referenceRadius);
        if (previous.phase() != flightState.phase()) {
            switch (flightState.phase()) {
                case LOW_ORBIT -> {
                    transferMotionReady = false;
                    transferTargetBodyId = "";
                    engageOrbitalEngineSafe(level);
                    if (!inertialFrame) generateBodyForOrbit(level, flightState.currentBodyId(), now);
                }
                case ARRIVAL_ORBIT -> {
                    transferMotionReady = false;
                    transferTargetBodyId = "";
                    engageOrbitalEngineSafe(level);
                    if (!inertialFrame) generateBodyForOrbit(level, flightState.currentBodyId(), now);
                }
                case TRANSFER -> {
                    transferStabilized = false;
                    transferMotionReady = false;
                    transferTargetBodyId = flightState.targetBodyId();
                }
                case DESCENT -> {
                    if (!inertialFrame) prepareDescentMotion(subLevel, flightState.targetBodyId(), now);
                }
                case SURFACE -> {
                    descentTargetReady = false;
                    descentTargetBodyId = "";
                    descentBurnPlanned = false;
                    transferBurnActive = false;
                    engageOrbitalEngineSafe(level);
                }
                default -> {
                }
            }
            flightSyncTicks = 0;
            syncClient();
        }

        if (flightState.phase() == OrbitalFlightSimulation.Phase.LOW_ORBIT
                || flightState.phase() == OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT) {
            // No velocity snapping or position correction: gravity and inertia keep the orbit.
            transferStabilized = false;
        } else if (flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER) {
            tickTransferMotion(subLevel, now);
        } else if (flightState.phase() == OrbitalFlightSimulation.Phase.DESCENT) {
            tickDescentMotion(subLevel, now);
        }

        if (previous.phase() == flightState.phase()
                && (flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER
                || flightState.phase() == OrbitalFlightSimulation.Phase.DESCENT)
                && ++flightSyncTicks >= 20) {
            flightSyncTicks = 0;
            syncClient();
        }
    }

    private void generateBodyForOrbit(Level level, String bodyId, long gameTime) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null || body.isStar()) return;
        SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
        if (!system.isInitialized()) return;
        CelestialSystem.Position centre = system.worldPosition(bodyId, gameTime);
        PlanetSurfaceGenerator.generateOrbitBody(serverLevel, body,
                (int) Math.round(centre.x()), (int) Math.round(centre.z()));
    }

    private void engageOrbitalEngineSafe(Level level) {
        engineControlState = EngineControlSimulation.State.safe();
        scanAndControlEngines(level, true);
    }

    private void stabilizeCraft(ServerSubLevel subLevel) {
        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (handle == null || !handle.isValid()) return;
        try {
            Vector3d linear = handle.getLinearVelocity(new Vector3d());
            Vector3d angular = handle.getAngularVelocity(new Vector3d());
            handle.addLinearAndAngularVelocity(linear.negate(), angular.negate());
        } catch (RuntimeException exception) {
            if (!isRemovedPhysicsBody(exception)) throw exception;
        }
    }

    private void prepareDescentMotion(ServerSubLevel subLevel, String bodyId, long gameTime) {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel)) return;
        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElse(null);
        if (body == null || !body.isLandable()) return;
        SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
        if (!system.isInitialized()) return;
        CelestialSystem.Position center = system.worldPosition(bodyId, gameTime);
        BlockPos landing = PlanetSurfaceGenerator.generateLandingSite(
                serverLevel, body, (int) Math.round(center.x()), (int) Math.round(center.z()));
        descentTargetX = landing.getX() + 0.5D;
        descentTargetY = landing.getY();
        descentTargetZ = landing.getZ() + 0.5D;
        descentTargetBodyId = bodyId;
        descentTargetReady = true;
    }

    /** Confirm landing from actual rigid-body contact; never interpolate or teleport the ship. */
    private void tickDescentMotion(ServerSubLevel subLevel, long gameTime) {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel)
                || serverLevel.dimension().equals(OrbitalDimensions.DEEP_SPACE)) return;
        if (!descentTargetReady || !flightState.targetBodyId().equals(descentTargetBodyId)) {
            prepareDescentMotion(subLevel, flightState.targetBodyId(), gameTime);
        }
        SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (!system.isInitialized() || handle == null || !handle.isValid()) return;

        String bodyId = flightState.targetBodyId();
        Vector3d position = new Vector3d(subLevel.logicalPose().position());
        Vector3d velocity = handle.getLinearVelocity(new Vector3d());
        if (!finite(position) || !finite(velocity)) return;
        CelestialSystem.Position center = OrbitalPhysicsSimulation.centre(bodyId, system, gameTime);
        Vector3d relativePosition = new Vector3d(
                position.x - center.x(), position.y - center.y(), position.z - center.z());
        double distance = relativePosition.length();
        double altitude = distance - OrbitalPhysicsSimulation.visualSurfaceRadius(bodyId);
        double radialSpeed = distance > 1.0E-6D
                ? relativePosition.dot(velocity) / distance : velocity.y;
        double speed = velocity.length();

        if (OrbitalMechanicsSimulation.isSoftTouchdown(altitude, speed, radialSpeed, 2.5D)) {
            String name = CelestialSystem.findBody(bodyId)
                    .map(CelestialSystem.Body::nameRu).orElse(bodyId);
            flightState = new OrbitalFlightSimulation.State(
                    OrbitalFlightSimulation.Phase.SURFACE, bodyId, bodyId,
                    flightState.ascentStartAltitude(), 0, 0, 0, 0,
                    "Мягкое касание поверхности " + name + " подтверждено физикой.");
            descentTargetReady = false;
            descentTargetBodyId = "";
            descentBurnPlanned = false;
            transferBurnActive = false;
            engineControlState = EngineControlSimulation.State.safe();
            scanAndControlEngines(serverLevel, true);
            syncClient();
            return;
        }

        if (gameTime % 20L == 0L) {
            flightState = flightState.withTarget(bodyId,
                    String.format(Locale.ROOT, "СНИЖЕНИЕ: высота %.0f, скорость %.1f, вертикальная %.1f.",
                            Math.max(0.0D, altitude), speed, radialSpeed));
            syncClient();
        }
    }

    private CelestialSystem.Position getFlightMapPosition(long gameTime) {
        if (telemetryLinked && solarSystemAnchored
                && Double.isFinite(worldX) && Double.isFinite(worldZ)) {
            if (flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER) {
                return new CelestialSystem.Position(
                        worldX - solarSystemOffsetX, altitude, worldZ - solarSystemOffsetZ);
            }
            String bodyId = flightState.phase() == OrbitalFlightSimulation.Phase.DESCENT
                    ? flightState.targetBodyId() : flightState.currentBodyId();
            CelestialSystem.Position bodyPosition = CelestialSystem.positionAt(bodyId, gameTime);
            double localX = worldX - solarSystemOffsetX - bodyPosition.x();
            double localZ = worldZ - solarSystemOffsetZ - bodyPosition.z();
            double localRadius = OrbitalPhysicsSimulation.visualSurfaceRadius(bodyId);
            double physicalRadius = OrbitalPhysicsSimulation.referenceRadius(bodyId);
            double safeAltitude = Math.max(0.0D, altitude);
            Vector3d local = new Vector3d(localX, localRadius + safeAltitude, localZ);
            double localLength = local.length();
            if (Double.isFinite(localLength) && localLength > 1.0E-6D) {
                local.mul((physicalRadius + safeAltitude) / localLength);
                return bodyPosition.add(new CelestialSystem.Position(local.x, local.y, local.z));
            }
        }
        return OrbitalFlightSimulation.mapPosition(flightState, gameTime, altitude);
    }

    private void tickPhysicsTelemetry(ServerSubLevel subLevel) {
        if (!isComputerModule() || !isPowered()) {
            clearPhysicsTelemetry();
            return;
        }
        Level level = getLevel();
        if (level == null || level.isClientSide) return;
        long now = level.getGameTime();
        if (now == lastPhysicsTick) return;
        lastPhysicsTick = now;
        if (++physicsTicks % 2 != 0) return;

        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (handle == null || !handle.isValid()) {
            clearPhysicsTelemetry();
            return;
        }
        Vector3d position = new Vector3d(subLevel.logicalPose().position());
        Vector3d linear = handle.getLinearVelocity(new Vector3d());
        Vector3d angular = handle.getAngularVelocity(new Vector3d());
        Quaterniond orientation = new Quaterniond(subLevel.logicalPose().orientation());
        if (!finite(position) || !finite(linear) || !finite(angular)
                || !Double.isFinite(orientation.x) || !Double.isFinite(orientation.y)
                || !Double.isFinite(orientation.z) || !Double.isFinite(orientation.w)
                || orientation.lengthSquared() < 1.0E-8D) {
            clearPhysicsTelemetry();
            return;
        }

        orientation.normalize();
        Vector3d forward = orientation.transform(new Vector3d(0.0D, 0.0D, -1.0D), new Vector3d()).normalize();
        Vector3d right = orientation.transform(new Vector3d(1.0D, 0.0D, 0.0D), new Vector3d()).normalize();
        Vector3d up = orientation.transform(new Vector3d(0.0D, 1.0D, 0.0D), new Vector3d()).normalize();
        double horizontalForward = Math.sqrt(forward.x * forward.x + forward.z * forward.z);
        pitch = Math.toDegrees(Math.atan2(forward.y, horizontalForward));
        yaw = normalise(Math.toDegrees(Math.atan2(forward.x, -forward.z)));
        Vector3d referenceRight = new Vector3d(forward).cross(0.0D, 1.0D, 0.0D);
        if (referenceRight.lengthSquared() < 1.0E-8D) referenceRight.set(1.0D, 0.0D, 0.0D);
        else referenceRight.normalize();
        Vector3d referenceUp = new Vector3d(referenceRight).cross(forward).normalize();
        roll = Math.toDegrees(Math.atan2(-right.dot(referenceUp), up.dot(referenceUp)));

        worldX = position.x;
        worldZ = position.z;
        boolean inertialFrame = level instanceof ServerLevel serverLevel
                && serverLevel.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        if (level instanceof ServerLevel serverLevel) {
            SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
            if (system.isInitialized()) {
                String telemetryBody = switch (flightState.phase()) {
                    case TRANSFER -> "sol";
                    case DESCENT -> flightState.targetBodyId();
                    default -> flightState.currentBodyId();
                };
                CelestialSystem.Position centre = OrbitalPhysicsSimulation.centre(
                        telemetryBody, system, now, inertialFrame);
                Vector3d relativePosition = new Vector3d(
                        position.x - centre.x(), position.y - centre.y(), position.z - centre.z());
                OrbitalMechanicsSimulation.Vector3 bodyVelocity =
                        OrbitalPhysicsSimulation.orbitalVelocity(telemetryBody, now, inertialFrame);
                Vector3d relativeVelocity = new Vector3d(linear).sub(
                        bodyVelocity.x(), bodyVelocity.y(), bodyVelocity.z());
                double radius = relativePosition.length();
                altitude = Math.max(0.0D, radius - OrbitalPhysicsSimulation.visualSurfaceRadius(telemetryBody));
                verticalSpeed = radius > 1.0E-6D
                        ? relativeVelocity.dot(relativePosition) / radius : relativeVelocity.y;
                horizontalSpeed = Math.sqrt(relativeVelocity.x * relativeVelocity.x
                        + relativeVelocity.z * relativeVelocity.z);
                totalSpeed = relativeVelocity.length();
                groundTrackValid = horizontalSpeed > 0.15D;
                groundTrack = groundTrackValid
                        ? normalise(Math.toDegrees(Math.atan2(relativeVelocity.x, -relativeVelocity.z))) : yaw;
            } else {
                altitude = position.y;
                horizontalSpeed = Math.sqrt(linear.x * linear.x + linear.z * linear.z);
                verticalSpeed = linear.y;
                totalSpeed = linear.length();
                groundTrackValid = horizontalSpeed > 0.15D;
                groundTrack = groundTrackValid
                        ? normalise(Math.toDegrees(Math.atan2(linear.x, -linear.z))) : yaw;
            }
        } else {
            altitude = position.y;
            horizontalSpeed = Math.sqrt(linear.x * linear.x + linear.z * linear.z);
            verticalSpeed = linear.y;
            totalSpeed = linear.length();
            groundTrackValid = horizontalSpeed > 0.15D;
            groundTrack = groundTrackValid
                    ? normalise(Math.toDegrees(Math.atan2(linear.x, -linear.z))) : yaw;
        }
        angularSpeed = Math.toDegrees(angular.length());
        telemetryLinked = true;
        // Update clients five times per second instead of on every physics step.
        if (physicsTicks % 10 == 0) syncClient();
    }

    private void clearPhysicsTelemetry() {
        if (!telemetryLinked) return;
        telemetryLinked = false;
        groundTrackValid = false;
        altitude = worldX = worldZ = horizontalSpeed = verticalSpeed = totalSpeed = 0.0D;
        pitch = yaw = roll = angularSpeed = groundTrack = 0.0D;
        syncClient();
    }

    /**
     * Sable can invalidate a Rapier body while an actor is finishing its physics callback
     * (for example, during a dimension/plot transition). isValid() is necessarily only a
     * snapshot, so the actual impulse call also has to tolerate that one stale-handle race.
     */
    private static boolean tryApplyLinearImpulse(RigidBodyHandle handle, Vector3d impulse) {
        if (handle == null || impulse == null || !finite(impulse) || !handle.isValid()) return false;
        try {
            handle.applyLinearImpulse(impulse);
            return true;
        } catch (RuntimeException exception) {
            if (isRemovedPhysicsBody(exception)) return false;
            throw exception;
        }
    }

    private static boolean tryApplyAngularImpulse(RigidBodyHandle handle, Vector3d impulse) {
        if (handle == null || impulse == null || !finite(impulse) || !handle.isValid()) return false;
        try {
            handle.applyAngularImpulse(impulse);
            return true;
        } catch (RuntimeException exception) {
            if (isRemovedPhysicsBody(exception)) return false;
            throw exception;
        }
    }

    private static boolean isRemovedPhysicsBody(Throwable throwable) {
        for (Throwable current = throwable; current != null; current = current.getCause()) {
            String message = current.getMessage();
            if (message != null && message.toLowerCase(Locale.ROOT).contains("body has been removed")) {
                return true;
            }
        }
        return false;
    }

    private static boolean finite(Vector3d value) {
        return Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }

    private static double normalise(double value) {
        double result = value % 360.0D;
        return result < 0.0D ? result + 360.0D : result;
    }

    private AvionicsModuleBlockEntity getLinkedComputer() {
        if (isComputerModule()) return this;
        Level level = getLevel();
        if (level != null && linkedComputerPos != null
                && level.getBlockEntity(linkedComputerPos) instanceof AvionicsModuleBlockEntity computer
                && computer.isComputerModule()) return computer;
        return null;
    }

    private BlockPos getLinkedCapsulePos() { return linkedCapsulePos; }
    private BlockPos getLinkedLifeSupportPos() { return linkedLifeSupportPos; }
    private BlockPos getLinkedPowerUnitPos() { return linkedPowerUnitPos; }
    private BlockPos getLinkedEngineControlPos() { return linkedEngineControlPos; }

    private AvionicsModuleBlockEntity findLinkedPowerModule() {
        Level level = getLevel();
        AvionicsModuleBlockEntity computer = isComputerModule() ? this : getLinkedComputer();
        BlockPos source = computer == null ? null : computer.getLinkedPowerUnitPos();
        return source != null
                && level != null
                && level.getBlockEntity(source) instanceof AvionicsModuleBlockEntity module
                && module.isPowerModule() ? module : null;
    }

    private AvionicsModuleBlockEntity findLinkedLifeSupportModule() {
        Level level = getLevel();
        if (level == null) return null;
        AvionicsModuleBlockEntity computer = isComputerModule() ? this : getLinkedComputer();
        BlockPos source = computer == null ? null : computer.getLinkedLifeSupportPos();
        return source != null
                && level.getBlockEntity(source) instanceof AvionicsModuleBlockEntity module
                && module.isLifeSupportModule() ? module : null;
    }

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

    public String[] getFlightStatusRows() {
        String current = CelestialSystem.findBody(flightState.currentBodyId())
                .map(CelestialSystem.Body::nameRu).orElse(flightState.currentBodyId());
        String target = CelestialSystem.findBody(flightState.targetBodyId())
                .map(CelestialSystem.Body::nameRu).orElse(flightState.targetBodyId());
        String eta = flightState.phase() == OrbitalFlightSimulation.Phase.SURFACE
                ? OrbitalFlightSimulation.launchRequirementsLabel(flightState.currentBodyId())
                : flightState.remainingTicks() > 0
                        ? String.format(Locale.ROOT, "ETA %ds", (int) Math.ceil(flightState.remainingTicks() / 20.0D))
                        : estimatedTransferTicks > 0
                                ? String.format(Locale.ROOT, "NEXT %ds F%dmB",
                                        (int) Math.ceil(estimatedTransferTicks / 20.0D), estimatedTransferFuelMb)
                                : "ETA --";
        String action = switch (flightState.phase()) {
            case SURFACE -> "LAUNCH";
            case LOW_ORBIT, ARRIVAL_ORBIT -> landingActionSelected ? "LAND" : "TRANSFER";
            case TRANSFER, DESCENT -> "ABORT";
            default -> "STANDBY";
        };
        return new String[]{
                "-- FLIGHT SYSTEM --",
                "PHASE " + OrbitalFlightSimulation.phaseLabel(flightState.phase()),
                "FROM " + current.toUpperCase(Locale.ROOT),
                "TARGET " + target.toUpperCase(Locale.ROOT),
                "PROGRESS " + OrbitalFlightSimulation.progressLabel(flightState),
                eta,
                "ACTION " + action,
                "SHIFT+R: EXECUTE"
        };
    }

    public String getFlightStatusMessage() {
        return OrbitalFlightSimulation.phaseLabel(flightState.phase())
                + " | " + flightState.currentBodyId() + " -> " + flightState.targetBodyId()
                + " | " + OrbitalFlightSimulation.progressLabel(flightState)
                + " | " + flightState.message();
    }

    public String launchFlight() {
        OrbitalFlightSimulation.Action action = OrbitalFlightSimulation.beginLaunch(
                flightState, telemetryLinked, engineControlWasLinked,
                engineControlState.armed(), engineControlState.throttle(), engineCount,
                engineFuelAmountMb, engineFuelCapacityMb, altitude);
        flightState = action.state();
        if (action.accepted()) {
            descentTargetReady = false;
            descentTargetBodyId = "";
        }
        syncClient();
        return flightState.message();
    }


    private int consumeOrbitalTransferFuel(ServerLevel level, double routeDistance) {
        if (engineFuelCapacityMb <= 0) return 0;
        int remaining = OrbitalFlightSimulation.transferFuelCostMb(routeDistance);
        if (remaining <= 0) return 0;
        int consumed = 0;

        for (int dx = -24; dx <= 24 && remaining > 0; dx++) {
            for (int dy = -8; dy <= 8 && remaining > 0; dy++) {
                for (int dz = -24; dz <= 24 && remaining > 0; dz++) {
                    if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 32) continue;
                    BlockPos candidate = worldPosition.offset(dx, dy, dz);
                    if (!level.hasChunkAt(candidate)) continue;
                    if (!(level.getBlockEntity(candidate) instanceof ThrusterBlockEntity thruster)
                            || !thruster.isController() || thruster.tank == null) continue;
                    var handler = thruster.tank.getPrimaryHandler();
                    int available = Math.max(0, handler.getFluidAmount());
                    int request = Math.min(remaining, available);
                    if (request <= 0) continue;
                    int drained = handler.drain(
                            request, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE)
                            .getAmount();
                    consumed += drained;
                    remaining -= drained;
                    thruster.setChanged();
                    thruster.notifyUpdate();
                }
            }
        }

        scanAndControlEngines(level, true);
        return consumed;
    }

    public String beginFlightTransfer() {
        Level level = getLevel();
        long now = level == null ? 0L : level.getGameTime();
        if (level != null && !level.isClientSide) scanAndControlEngines(level, true);
        double physicalRouteDistance = Double.NaN;
        if (level instanceof ServerLevel serverLevel) {
            SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
            if (system.isInitialized()) {
                CelestialSystem.Position from = system.worldPosition(flightState.currentBodyId(), now);
                CelestialSystem.Position to = system.worldPosition(flightState.targetBodyId(), now);
                physicalRouteDistance = from.distance(to);
            }
        }
        if (!Double.isFinite(physicalRouteDistance)) {
            CelestialSystem.Position from = CelestialSystem.positionAt(flightState.currentBodyId(), now);
            CelestialSystem.Position to = CelestialSystem.positionAt(flightState.targetBodyId(), now);
            physicalRouteDistance = from.distance(to);
        }
        OrbitalNavigationSimulation.TransferPlan transferPlan =
                OrbitalNavigationSimulation.planTransfer(
                        flightState.currentBodyId(), flightState.targetBodyId(), now);
        if (!transferPlan.valid()) {
            return transferPlan.message();
        }
        if (!transferPlan.windowOpen()) {
            return transferPlan.message() + " Следующее окно через "
                    + formatPlanDuration(transferPlan.waitTicks()) + ".";
        }

        OrbitalFlightSimulation.Action action = OrbitalFlightSimulation.beginTransfer(
                flightState, now, physicalRouteDistance,
                telemetryLinked, engineControlWasLinked,
                engineControlState.armed(), engineControlState.throttle(), engineCount,
                engineFuelAmountMb, engineFuelCapacityMb);
        if (action.accepted()) {
            int plannedTicks = (int) Math.max(1L, Math.min(Integer.MAX_VALUE,
                    transferPlan.flightTicks()));
            flightState = new OrbitalFlightSimulation.State(
                    OrbitalFlightSimulation.Phase.TRANSFER,
                    action.state().currentBodyId(), action.state().targetBodyId(),
                    action.state().ascentStartAltitude(), plannedTicks, plannedTicks,
                    0, 0, "Окно Хомана открыто. Расчётное время перелёта: "
                            + formatPlanDuration(plannedTicks) + ".");
        } else {
            flightState = action.state();
        }
        if (action.accepted()) landingActionSelected = false;
        if (action.accepted()) {
            transferStabilized = false;
            transferBurnActive = true;
            transferCaptureBurnPlanned = false;
            transferBurnProgress = 0.0D;
            transferBurnRequiredDeltaV = Math.max(0.1D, transferPlan.departureDeltaV());
            OrbitalMechanicsSimulation.Vector3 burnDirection =
                    OrbitalNavigationSimulation.departureDirection(
                            flightState.currentBodyId(), flightState.targetBodyId(), now);
            transferBurnDirectionX = burnDirection.x();
            transferBurnDirectionY = burnDirection.y();
            transferBurnDirectionZ = burnDirection.z();
            transferBurnAlignment = 0.0D;
            if (!burnDirection.isFinite() || burnDirection.length() < 0.5D) {
                transferBurnActive = false;
                flightState = new OrbitalFlightSimulation.State(
                        OrbitalFlightSimulation.Phase.LOW_ORBIT,
                        flightState.currentBodyId(), flightState.targetBodyId(),
                        flightState.ascentStartAltitude(), 0, 0, 0, 0,
                        "Манёвр отменён: не удалось рассчитать направление импульса.");
                syncClient();
                return flightState.message();
            }
        }
        syncClient();
        return flightState.message();
    }

    private void tickTransferMotion(ServerSubLevel subLevel, long gameTime) {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel)) return;
        CelestialSystem.Body target = CelestialSystem.findBody(flightState.targetBodyId()).orElse(null);
        if (target == null || target.isStar()) return;

        SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
        RigidBodyHandle handle = RigidBodyHandle.of(subLevel);
        if (!system.isInitialized() || handle == null || !handle.isValid()) return;

        Vector3d position = new Vector3d(subLevel.logicalPose().position());
        Vector3d velocity = handle.getLinearVelocity(new Vector3d());
        if (!finite(position) || !finite(velocity)) return;
        boolean inertialFrame = serverLevel.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        CelestialSystem.Position targetCentre = OrbitalPhysicsSimulation.centre(
                target.id(), system, gameTime, inertialFrame);
        OrbitalMechanicsSimulation.Vector3 localTargetOffset = new OrbitalMechanicsSimulation.Vector3(
                position.x - targetCentre.x(), position.y - targetCentre.y(), position.z - targetCentre.z());
        double distanceToTarget = localTargetOffset.length();
        OrbitalMechanicsSimulation.Vector3 relativePosition =
                OrbitalPhysicsSimulation.physicalOrbitalPosition(target.id(), localTargetOffset);
        OrbitalMechanicsSimulation.Vector3 relativeVelocity = new OrbitalMechanicsSimulation.Vector3(
                velocity.x, velocity.y, velocity.z).subtract(
                    OrbitalPhysicsSimulation.orbitalVelocity(target.id(), gameTime, inertialFrame));
        double targetMu = OrbitalPhysicsSimulation.gravitationalParameter(target.id());
        OrbitalMechanicsSimulation.OrbitElements targetOrbit =
                OrbitalMechanicsSimulation.calculateOrbit(relativePosition, relativeVelocity, targetMu);
        double targetRadius = OrbitalPhysicsSimulation.referenceRadius(target.id());
        double targetOrbitAltitude = OrbitalFlightSimulation.launchRequirements(target.id()).altitudeGain();
        if (OrbitalMechanicsSimulation.isSafeOrbit(
                targetOrbit, targetRadius + targetOrbitAltitude,
                targetRadius + targetOrbitAltitude * 2.5D, 0.45D)) {
            // A destination is reached only when the live ship trajectory is captured.
            flightState = new OrbitalFlightSimulation.State(
                    OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT,
                    target.id(), target.id(), flightState.ascentStartAltitude(),
                    flightState.transferTicksTotal(), 0, 0, 0,
                    "Перехват успешен: корабль захвачен орбитой " + target.nameRu() + ".");
            transferMotionReady = false;
            transferTargetBodyId = "";
            transferBurnActive = false;
            transferCaptureBurnPlanned = false;
            transferBurnAlignment = 0.0D;
            engineControlState = EngineControlSimulation.State.safe();
            scanAndControlEngines(serverLevel, true);
            if (!inertialFrame) generateBodyForOrbit(serverLevel, target.id(), gameTime);
            syncClient();
            return;
        }

        // Enter the target's patched-conic sphere of influence before requesting
        // a real retrograde/prograde circularization burn. The pilot must align,
        // arm and apply the physical engine thrust; ETA never teleports the ship.
        double sphereOfInfluence = OrbitalPhysicsSimulation.sphereOfInfluenceRadius(
                target.id(), system, gameTime, inertialFrame);
        if (!transferBurnActive && !transferCaptureBurnPlanned
                && sphereOfInfluence > 0.0D && distanceToTarget <= sphereOfInfluence) {
            OrbitalMechanicsSimulation.CircularizationBurn capture =
                    OrbitalMechanicsSimulation.circularizationBurn(
                            relativePosition, relativeVelocity, targetMu);
            if (capture.isValid() && capture.deltaV() > 0.05D
                    && capture.direction().length() > 0.5D) {
                transferCaptureBurnPlanned = true;
                transferBurnActive = true;
                transferBurnProgress = 0.0D;
                transferBurnRequiredDeltaV = capture.deltaV();
                transferBurnDirectionX = capture.direction().x();
                transferBurnDirectionY = capture.direction().y();
                transferBurnDirectionZ = capture.direction().z();
                transferBurnAlignment = 0.0D;
                flightState = flightState.withTarget(flightState.targetBodyId(),
                        String.format(Locale.ROOT,
                                "Сфера влияния %s достигнута. Требуется тормозной импульс Δv %.1f: наведи тягу, включи ARM.",
                                target.nameRu(), capture.deltaV()));
                syncClient();
            }
        }
    }

    private void tickDockingTelemetry(ServerSubLevel ownSubLevel) {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel) || !isDockingNode()) return;
        long now = level.getGameTime();
        if (now - lastDockingTelemetryTick < 10L) return;
        lastDockingTelemetryTick = now;

        if (dockingConstraint != null && dockingConstraint.isValid()) {
            dockingTelemetryValid = true;
            dockingStatus = "DOCKED";
            dockingDistance = 0.0D;
            dockingRelativeSpeed = 0.0D;
            dockingClosestApproachDistance = 0.0D;
            dockingTimeToClosestApproach = 0.0D;
            dockingAlignmentDegrees = 0.0D;
            if (now % 40L == 0L) syncClient();
            return;
        }

        ServerSubLevelContainer container = SubLevelContainer.getContainer(serverLevel);
        if (container == null) {
            clearDockingTelemetry("NO CONTAINER");
            return;
        }

        if (dockingPartnerSubLevelId != null) {
            AvionicsModuleBlockEntity partner = findDockingPartner(container);
            if (partner != null && partner.dockingConstraint != null
                    && partner.dockingConstraint.isValid()) {
                dockingTelemetryValid = true;
                dockingTargetLabel = dockingPartnerSubLevelId.toString().substring(0, 8);
                dockingStatus = "DOCKED";
                dockingDistance = 0.0D;
                dockingRelativeSpeed = 0.0D;
                dockingAlignmentDegrees = 0.0D;
                if (now % 40L == 0L) syncClient();
                return;
            }
            if (partner == null) {
                dockingPartnerSubLevelId = null;
                dockingPartnerComputerPos = null;
            }
        }

        DockingSnapshot snapshot = findNearestDockingTarget(ownSubLevel, container);
        if (snapshot == null) {
            clearDockingTelemetry("NO TARGET");
            return;
        }

        dockingTelemetryValid = true;
        dockingTargetLabel = snapshot.otherSubLevel().getUniqueId().toString().substring(0, 8);
        dockingDistance = snapshot.distance();
        dockingRelativeSpeed = snapshot.relativeSpeed();
        dockingClosestApproachDistance = snapshot.closestApproachDistance();
        dockingTimeToClosestApproach = snapshot.timeToClosestApproach();
        dockingAlignmentDegrees = snapshot.alignmentDegrees();
        dockingStatus = snapshot.alignmentDegrees() > 12.0D
                ? "ALIGN PORTS" : switch (snapshot.status()) {
                    case OUT_OF_RANGE -> "OUT OF RANGE";
                    case CLOSING -> "APPROACH";
                    case RECEDING -> "RECEDING";
                    case TANGENTIAL -> "HOLDING RANGE";
                    case CAPTURE_READY -> "CAPTURE READY";
                    case DOCKED -> "DOCK READY";
                };
        if (now % 10L == 0L) syncClient();
    }

    private void clearDockingTelemetry(String status) {
        boolean changed = dockingTelemetryValid || !status.equals(dockingStatus);
        dockingTelemetryValid = false;
        dockingTargetLabel = "--";
        dockingDistance = Double.POSITIVE_INFINITY;
        dockingRelativeSpeed = Double.POSITIVE_INFINITY;
        dockingClosestApproachDistance = Double.POSITIVE_INFINITY;
        dockingTimeToClosestApproach = Double.POSITIVE_INFINITY;
        dockingAlignmentDegrees = 180.0D;
        dockingStatus = status;
        if (changed) syncClient();
    }

    private DockingSnapshot findNearestDockingTarget(
            ServerSubLevel ownSubLevel, ServerSubLevelContainer container) {
        RigidBodyHandle ownHandle = RigidBodyHandle.of(ownSubLevel);
        if (ownHandle == null || !ownHandle.isValid()) return null;
        Vector3d ownAnchorLocal = new Vector3d(
                worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D);
        Vector3d ownAnchorWorld = ownSubLevel.logicalPose().transformPosition(
                new Vector3d(ownAnchorLocal), new Vector3d());
        Vector3d ownComWorld = ownSubLevel.logicalPose().transformPosition(
                new Vector3d(ownSubLevel.getMassTracker().getCenterOfMass()), new Vector3d());
        Vector3d ownVelocity = pointVelocity(ownSubLevel, ownHandle, ownAnchorWorld, ownComWorld);
        Quaterniond ownOrientation = new Quaterniond(ownSubLevel.logicalPose().orientation()).normalize();

        DockingSnapshot nearest = null;
        double nearestDistance = 128.0D;
        for (ServerSubLevel otherSubLevel : container.getAllSubLevels()) {
            if (otherSubLevel == null || otherSubLevel == ownSubLevel || otherSubLevel.isRemoved()) continue;
            RigidBodyHandle otherHandle = RigidBodyHandle.of(otherSubLevel);
            if (otherHandle == null || !otherHandle.isValid()) continue;

            for (BlockEntitySubLevelActor actor : otherSubLevel.getPlot().getBlockEntityActors()) {
                if (!(actor instanceof AvionicsModuleBlockEntity otherComputer)
                        || !otherComputer.isDockingNode() || !otherComputer.isPowered()) continue;
                BlockPos otherPos = otherComputer.getBlockPos();
                Vector3d otherAnchorLocal = new Vector3d(
                        otherPos.getX() + 0.5D, otherPos.getY() + 0.5D, otherPos.getZ() + 0.5D);
                Vector3d otherAnchorWorld = otherSubLevel.logicalPose().transformPosition(
                        new Vector3d(otherAnchorLocal), new Vector3d());
                double distance = ownAnchorWorld.distance(otherAnchorWorld);
                if (!Double.isFinite(distance) || distance > nearestDistance) continue;

                Vector3d otherComWorld = otherSubLevel.logicalPose().transformPosition(
                        new Vector3d(otherSubLevel.getMassTracker().getCenterOfMass()), new Vector3d());
                Vector3d otherVelocity = pointVelocity(
                        otherSubLevel, otherHandle, otherAnchorWorld, otherComWorld);
                Vector3d relativePosition = new Vector3d(otherAnchorWorld).sub(ownAnchorWorld);
                Vector3d relativeVelocity = new Vector3d(otherVelocity).sub(ownVelocity);
                double relativeSpeed = relativeVelocity.length();
                double rangeRate = distance > 1.0E-6D
                        ? relativePosition.dot(relativeVelocity) / distance : 0.0D;
                OrbitalMechanicsSimulation.ClosestApproach closest =
                        OrbitalMechanicsSimulation.closestApproach(
                                new OrbitalMechanicsSimulation.Vector3(
                                        relativePosition.x, relativePosition.y, relativePosition.z),
                                new OrbitalMechanicsSimulation.Vector3(
                                        relativeVelocity.x, relativeVelocity.y, relativeVelocity.z),
                                120.0D);
                Quaterniond otherOrientation = new Quaterniond(
                        otherSubLevel.logicalPose().orientation()).normalize();
                Quaterniond relativeOrientation = new Quaterniond(ownOrientation)
                        .conjugate().mul(otherOrientation);
                double cosine = Math.max(0.0D, Math.min(1.0D, Math.abs(relativeOrientation.w)));
                double alignmentDegrees = Math.toDegrees(2.0D * Math.acos(cosine));
                OrbitalMechanicsSimulation.RendezvousStatus status =
                        OrbitalMechanicsSimulation.rendezvousStatus(distance, relativeSpeed, rangeRate, 8.0D, 0.8D);
                nearestDistance = distance;
                nearest = new DockingSnapshot(otherSubLevel, otherComputer,
                        ownAnchorLocal, otherAnchorLocal, relativeOrientation,
                        distance, relativeSpeed,
                        closest.isFinite() ? closest.distance() : Double.POSITIVE_INFINITY,
                        closest.isFinite() ? closest.timeSeconds() : Double.POSITIVE_INFINITY,
                        alignmentDegrees, status);
            }
        }
        return nearest;
    }

    private static Vector3d pointVelocity(ServerSubLevel subLevel, RigidBodyHandle handle,
                                          Vector3d worldAnchor, Vector3d worldCentreOfMass) {
        Vector3d angularVelocity = handle.getAngularVelocity(new Vector3d());
        Vector3d linearVelocity = handle.getLinearVelocity(new Vector3d());
        Vector3d arm = new Vector3d(worldAnchor).sub(worldCentreOfMass);
        return angularVelocity.cross(arm).add(linearVelocity);
    }

    private AvionicsModuleBlockEntity findDockingPartner(ServerSubLevelContainer container) {
        if (dockingPartnerSubLevelId == null || dockingPartnerComputerPos == null) return null;
        for (ServerSubLevel subLevel : container.getAllSubLevels()) {
            if (!subLevel.getUniqueId().equals(dockingPartnerSubLevelId)) continue;
            for (BlockEntitySubLevelActor actor : subLevel.getPlot().getBlockEntityActors()) {
                if (actor instanceof AvionicsModuleBlockEntity partner
                        && partner.isDockingNode()
                        && partner.getBlockPos().equals(dockingPartnerComputerPos)) {
                    return partner;
                }
            }
        }
        return null;
    }

    public String[] getDockingRows() {
        if (!dockingTelemetryValid) {
            return new String[]{
                    "-- RENDEZVOUS --",
                    "TARGET " + dockingTargetLabel,
                    "STATUS " + dockingStatus,
                    "DIST --",
                    "REL V --",
                    "ALIGN --",
                    "NEED 2ND CRAFT",
                    "SHIFT+R: DOCK"
            };
        }
        String distance = Double.isFinite(dockingDistance)
                ? String.format(Locale.ROOT, "DIST %.1fm", dockingDistance) : "DIST --";
        String relativeSpeed = Double.isFinite(dockingRelativeSpeed)
                ? String.format(Locale.ROOT, "REL V %.2f", dockingRelativeSpeed) : "REL V --";
        String alignment = Double.isFinite(dockingAlignmentDegrees)
                ? String.format(Locale.ROOT, "ALIGN %.0f DEG", dockingAlignmentDegrees) : "ALIGN --";
        String closestApproach = Double.isFinite(dockingClosestApproachDistance)
                && Double.isFinite(dockingTimeToClosestApproach)
                ? String.format(Locale.ROOT, "CPA %.1fm / TCA %.0fs",
                        dockingClosestApproachDistance, dockingTimeToClosestApproach)
                : "CPA / TCA --";
        return new String[]{
                "-- RENDEZVOUS --",
                "TARGET " + dockingTargetLabel,
                "STATUS " + dockingStatus,
                distance,
                relativeSpeed,
                alignment,
                closestApproach,
                "SHIFT+R: DOCK"
        };
    }

    private void releaseDockingConstraint() {
        ServerLevel serverLevel = getLevel() instanceof ServerLevel level ? level : null;
        if (dockingConstraint != null && dockingConstraint.isValid()) dockingConstraint.remove();
        dockingConstraint = null;
        if (serverLevel != null && dockingPartnerSubLevelId != null) {
            ServerSubLevelContainer container = SubLevelContainer.getContainer(serverLevel);
            AvionicsModuleBlockEntity partner = container == null ? null : findDockingPartner(container);
            if (partner != null) {
                partner.dockingPartnerSubLevelId = null;
                partner.dockingPartnerComputerPos = null;
                partner.dockingStatus = "UNDOCKED";
                partner.dockingTelemetryValid = false;
                partner.syncClient();
            }
        }
        dockingPartnerSubLevelId = null;
        dockingPartnerComputerPos = null;
        dockingStatus = "UNDOCKED";
        dockingTelemetryValid = false;
        syncClient();
    }

    public String activateDockingAction() {
        if (!isDockingNode()) return "Стыковочный порт не найден.";
        if (!(getLevel() instanceof ServerLevel serverLevel)) return "Стыковка доступна только на сервере.";
        ServerSubLevelContainer container = SubLevelContainer.getContainer(serverLevel);
        if (container == null) return "Физический контейнер Sable недоступен.";

        if (dockingPartnerSubLevelId != null) {
            if (dockingConstraint != null && dockingConstraint.isValid()) {
                releaseDockingConstraint();
                return "Стыковка разомкнута.";
            }
            AvionicsModuleBlockEntity owner = findDockingPartner(container);
            if (owner != null && owner.dockingConstraint != null && owner.dockingConstraint.isValid()) {
                owner.releaseDockingConstraint();
                return "Стыковка разомкнута.";
            }
            dockingPartnerSubLevelId = null;
            dockingPartnerComputerPos = null;
        }

        ServerSubLevel ownSubLevel = null;
        for (ServerSubLevel candidate : container.getAllSubLevels()) {
            if (candidate.isRemoved()) continue;
            for (BlockEntitySubLevelActor actor : candidate.getPlot().getBlockEntityActors()) {
                if (actor == this) {
                    ownSubLevel = candidate;
                    break;
                }
            }
            if (ownSubLevel != null) break;
        }
        if (ownSubLevel == null) return "Стыковочный порт не связан с физической конструкцией Sable.";

        DockingSnapshot target = findNearestDockingTarget(ownSubLevel, container);
        if (target == null) return "Другой корабль или станция с активным стыковочным узлом не обнаружены в радиусе 128 блоков.";
        if (target.status() != OrbitalMechanicsSimulation.RendezvousStatus.DOCKED
                || target.distance() > 1.5D || target.relativeSpeed() > 0.2D
                || target.alignmentDegrees() > 8.0D) {
            return String.format(Locale.ROOT,
                    "Сближение не завершено: дистанция %.1fm, относительная скорость %.2f, ошибка ориентации %.1f°. Требуется ≤1.5m, ≤0.2m/s и ≤8°.",
                    target.distance(), target.relativeSpeed(), target.alignmentDegrees());
        }

        FixedConstraintConfiguration configuration = new FixedConstraintConfiguration(
                target.ownAnchorLocal(), target.otherAnchorLocal(), target.relativeOrientation());
        FixedConstraintHandle constraint = container.physicsSystem().getPipeline().addConstraint(
                ownSubLevel, target.otherSubLevel(), configuration);
        if (constraint == null) return "Физический движок отклонил стыковочное соединение.";
        dockingConstraint = constraint;
        dockingPartnerSubLevelId = target.otherSubLevel().getUniqueId();
        dockingPartnerComputerPos = target.otherComputer().getBlockPos();
        dockingTelemetryValid = true;
        dockingTargetLabel = dockingPartnerSubLevelId.toString().substring(0, 8);
        dockingStatus = "DOCKED";
        dockingDistance = 0.0D;
        dockingRelativeSpeed = 0.0D;
        dockingAlignmentDegrees = 0.0D;

        target.otherComputer().dockingPartnerSubLevelId = ownSubLevel.getUniqueId();
        target.otherComputer().dockingPartnerComputerPos = worldPosition;
        target.otherComputer().dockingTelemetryValid = true;
        target.otherComputer().dockingTargetLabel = ownSubLevel.getUniqueId().toString().substring(0, 8);
        target.otherComputer().dockingStatus = "DOCKED";
        target.otherComputer().dockingDistance = 0.0D;
        target.otherComputer().dockingRelativeSpeed = 0.0D;
        target.otherComputer().dockingAlignmentDegrees = 0.0D;
        target.otherComputer().syncClient();

        syncClient();
        return "Стыковка зафиксирована физическим шарниром Sable.";
    }

    public String beginFlightLanding() {
        if (!(getLevel() instanceof ServerLevel serverLevel)) {
            return "Посадка доступна только на сервере.";
        }
        scanAndControlEngines(serverLevel, true);
        if (!telemetryLinked || !engineControlWasLinked || engineCount < 1) {
            return "Для деорбитального импульса нужны телеметрия, двигатели и подключённая панель управления.";
        }
        if (!engineControlState.armed() || engineControlState.throttle() < 0.25F) {
            return "Для деорбитального импульса включи ARM и установи газ не ниже 25%.";
        }
        if (engineFuelCapacityMb > 0 && engineFuelAmountMb <= 0) {
            return "Жидкостные баки пусты. Заправь двигатели перед снижением.";
        }

        ServerSubLevelContainer container = SubLevelContainer.getContainer(serverLevel);
        if (container == null) return "Физический контейнер Sable недоступен.";
        ServerSubLevel ownSubLevel = null;
        for (ServerSubLevel candidate : container.getAllSubLevels()) {
            if (candidate.isRemoved()) continue;
            for (BlockEntitySubLevelActor actor : candidate.getPlot().getBlockEntityActors()) {
                if (actor == this) {
                    ownSubLevel = candidate;
                    break;
                }
            }
            if (ownSubLevel != null) break;
        }
        if (ownSubLevel == null) return "Бортовой компьютер не связан с физическим кораблём.";

        String bodyId = flightState.phase() == OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT
                ? flightState.targetBodyId() : flightState.currentBodyId();
        SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
        if (!system.isInitialized()) return "Координаты Солнечной системы ещё не синхронизированы.";
        RigidBodyHandle handle = RigidBodyHandle.of(ownSubLevel);
        if (handle == null || !handle.isValid()) return "Физическая телеметрия корабля недоступна.";
        Vector3d position = new Vector3d(ownSubLevel.logicalPose().position());
        Vector3d velocity = handle.getLinearVelocity(new Vector3d());
        if (!finite(position) || !finite(velocity)) return "Некорректная физическая телеметрия.";

        boolean inertialFrame = serverLevel.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        CelestialSystem.Position center = OrbitalPhysicsSimulation.centre(
                bodyId, system, serverLevel.getGameTime(), inertialFrame);
        OrbitalMechanicsSimulation.Vector3 localOffset = new OrbitalMechanicsSimulation.Vector3(
                position.x - center.x(), position.y - center.y(), position.z - center.z());
        OrbitalMechanicsSimulation.Vector3 relativePosition =
                OrbitalPhysicsSimulation.physicalOrbitalPosition(bodyId, localOffset);
        OrbitalMechanicsSimulation.Vector3 relativeVelocity = new OrbitalMechanicsSimulation.Vector3(
                velocity.x, velocity.y, velocity.z).subtract(
                    OrbitalPhysicsSimulation.orbitalVelocity(bodyId, serverLevel.getGameTime(), inertialFrame));
        double mu = OrbitalPhysicsSimulation.gravitationalParameter(bodyId);
        double surfaceRadius = OrbitalPhysicsSimulation.referenceRadius(bodyId);
        OrbitalMechanicsSimulation.OrbitElements orbit =
                OrbitalMechanicsSimulation.calculateOrbit(relativePosition, relativeVelocity, mu);
        OrbitalMechanicsSimulation.CircularizationBurn deorbit =
                OrbitalMechanicsSimulation.deorbitBurn(
                        relativePosition, relativeVelocity, mu, surfaceRadius + 2.0D);
        boolean needsBurn = deorbit.isValid() && deorbit.deltaV() > 0.05D;
        if (orbit.bound() && orbit.periapsis() <= surfaceRadius + 4.0D) needsBurn = false;
        if (needsBurn && (!deorbit.direction().isFinite()
                || deorbit.direction().length() < 0.5D || !Double.isFinite(deorbit.deltaV()))) {
            return "Не удалось рассчитать безопасный деорбитальный импульс.";
        }

        OrbitalFlightSimulation.Action action = OrbitalFlightSimulation.beginLanding(flightState);
        if (!action.accepted()) return action.state().message();
        flightState = action.state();
        landingActionSelected = false;
        transferCaptureBurnPlanned = false;
        descentBurnPlanned = needsBurn;
        transferBurnActive = needsBurn;
        transferBurnProgress = 0.0D;
        transferBurnRequiredDeltaV = needsBurn ? deorbit.deltaV() : 0.0D;
        transferBurnDirectionX = needsBurn ? deorbit.direction().x() : 0.0D;
        transferBurnDirectionY = needsBurn ? deorbit.direction().y() : 0.0D;
        transferBurnDirectionZ = needsBurn ? deorbit.direction().z() : 0.0D;
        transferBurnAlignment = 0.0D;
        if (!inertialFrame) prepareDescentMotion(ownSubLevel, bodyId, serverLevel.getGameTime());
        flightState = flightState.withTarget(bodyId, needsBurn
                ? String.format(Locale.ROOT, "Деорбитальный импульс %.1f Δv: наведи тягу по вектору, ARM включён.", deorbit.deltaV())
                : "Траектория уже пересекает поверхность. Начато физическое снижение.");
        syncClient();
        return flightState.message();
    }

    public String abortFlight() {
        OrbitalFlightSimulation.Action action = OrbitalFlightSimulation.abort(flightState);
        if (action.accepted()) {
            transferBurnActive = false;
            transferCaptureBurnPlanned = false;
            descentBurnPlanned = false;
            if (flightState.phase() == OrbitalFlightSimulation.Phase.DESCENT) {
                engineControlState = EngineControlSimulation.State.safe();
                if (getLevel() instanceof ServerLevel serverLevel) scanAndControlEngines(serverLevel, true);
            }
        }
        flightState = action.state();
        if (flightState.phase() != OrbitalFlightSimulation.Phase.DESCENT) {
            descentTargetReady = false;
            descentTargetBodyId = "";
        }
        syncClient();
        return flightState.message();
    }

    public boolean canChooseOrbitalAction() {
        return flightState.phase() == OrbitalFlightSimulation.Phase.LOW_ORBIT
                || flightState.phase() == OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT;
    }

    public void toggleFlightActionMode() {
        if (!canChooseOrbitalAction()) return;
        landingActionSelected = !landingActionSelected;
        syncClient();
    }

    public String activateFlightAction() {
        return switch (flightState.phase()) {
            case SURFACE -> launchFlight();
            case LOW_ORBIT, ARRIVAL_ORBIT ->
                    landingActionSelected ? beginFlightLanding() : beginFlightTransfer();
            case TRANSFER, DESCENT -> abortFlight();
            default -> "Действие недоступно в фазе " + OrbitalFlightSimulation.phaseLabel(flightState.phase());
        };
    }


    public boolean deploySatellite(Player player) {
        Level level = getLevel();
        if (!(level instanceof ServerLevel serverLevel) || level.isClientSide) {
            player.displayClientMessage(Component.literal("Спутник можно развернуть только на сервере."), true);
            return false;
        }
        if (!SatelliteDeploymentSimulation.canDeploy(flightState.phase())) {
            player.displayClientMessage(Component.literal(
                    "Развёртывание доступно только после выхода на низкую орбиту."), true);
            return false;
        }
        if (!isPowered() || !telemetryLinked) {
            player.displayClientMessage(Component.literal(
                    "Для развёртывания спутника нужен включённый компьютер и телеметрия корабля."), true);
            return false;
        }

        CelestialSystem.Body body = CelestialSystem.findBody(flightState.currentBodyId()).orElse(null);
        if (body == null || body.isStar()) {
            player.displayClientMessage(Component.literal("Текущее небесное тело не поддерживает такую орбиту."), true);
            return false;
        }
        SolarSystemSavedData system = SolarSystemSavedData.get(serverLevel);
        if (!system.isInitialized()) {
            player.displayClientMessage(Component.literal("Карта Солнечной системы ещё не привязана к миру."), true);
            return false;
        }

        long gameTime = level.getGameTime();
        CelestialSystem.Position centre = system.worldPosition(body.id(), gameTime);
        OrbitalSatelliteSavedData satellites = OrbitalSatelliteSavedData.get(serverLevel);
        int sequence = satellites.forBody(body.id()).size();
        SatelliteDeploymentSimulation.OrbitSlot slot = SatelliteDeploymentSimulation.slotFor(
                body.id(), centre.x(), PlanetSurfaceGenerator.PLANET_CENTER_Y, centre.z(), sequence);
        CelestialSystem.Position position = new CelestialSystem.Position(slot.x(), slot.y(), slot.z());
        OrbitalSatelliteSavedData.Satellite satellite = satellites.deploy(
                body.id(), player.getGameProfile().getName(), gameTime,
                position, slot.radius(), slot.phaseRadians()).orElse(null);
        if (satellite == null) {
            player.displayClientMessage(Component.literal(
                    "Достигнут предел спутников или не удалось рассчитать орбиту."), true);
            return false;
        }

        SatelliteStructureGenerator.generate(serverLevel, satellite);
        player.displayClientMessage(Component.literal(
                "Спутник " + satellite.id() + " развёрнут на орбите: " + body.nameRu()
                        + ". Всего в системе: " + satellites.count()), false);
        return true;
    }

    public String getTargetBodyId() { return flightState.targetBodyId(); }

    private void cycleTarget() {
        String nextTarget = CelestialSystem.nextTargetId(flightState.targetBodyId());
        flightState = flightState.withTarget(nextTarget, "Цель выбрана: "
                + CelestialSystem.findBody(nextTarget).map(CelestialSystem.Body::nameRu).orElse(nextTarget));
        syncClient();
    }


    private void refreshSatelliteTelemetry(ServerLevel level) {
        if (!isComputerModule()) return;
        OrbitalSatelliteSavedData data = OrbitalSatelliteSavedData.get(level);
        PlanetaryResearchSavedData research = PlanetaryResearchSavedData.get(level);
        int nextScienceBodies = research.surveyedCount();
        int nextScienceLandmarks = research.landmarkSurveyCount();
        int nextScienceAnalyses = research.analysisCount();
        int nextScienceBodyTotal = PlanetaryResearchSimulation.surveyableBodyCount();
        int nextScienceLandmarkTotal = PlanetaryResearchSimulation.surveyableLandmarkCount();
        SolarSystemSavedData solarSystem = SolarSystemSavedData.get(level);
        boolean epochValid = solarSystem.isInitialized();
        long epochGameTime = epochValid ? solarSystem.epochGameTime() : 0L;
        String bodyId = flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER
                ? flightState.targetBodyId() : flightState.currentBodyId();
        java.util.List<OrbitalSatelliteSavedData.Satellite> local = data.forBody(bodyId);
        String[] ids = new String[]{"", "", "", ""};
        for (int i = 0; i < Math.min(ids.length, local.size()); i++) {
            ids[i] = local.get(i).id();
        }

        int nextEstimate = 0;
        int nextFuelEstimate = 0;
        if ((flightState.phase() == OrbitalFlightSimulation.Phase.LOW_ORBIT
                || flightState.phase() == OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT)
                && !flightState.currentBodyId().equals(flightState.targetBodyId())) {
            SolarSystemSavedData system = SolarSystemSavedData.get(level);
            double routeDistance;
            if (system.isInitialized()) {
                CelestialSystem.Position from = system.worldPosition(flightState.currentBodyId(), level.getGameTime());
                CelestialSystem.Position to = system.worldPosition(flightState.targetBodyId(), level.getGameTime());
                routeDistance = from.distance(to);
            } else {
                CelestialSystem.Position from = CelestialSystem.positionAt(
                        flightState.currentBodyId(), level.getGameTime());
                CelestialSystem.Position to = CelestialSystem.positionAt(
                        flightState.targetBodyId(), level.getGameTime());
                routeDistance = from.distance(to);
            }
            nextEstimate = OrbitalFlightSimulation.transferDurationTicks(routeDistance);
            nextFuelEstimate = OrbitalFlightSimulation.transferFuelCostMb(routeDistance);
        }

        boolean changed = satelliteTelemetryTotal != data.count()
                || satelliteTelemetryLocal != local.size()
                || !satelliteTelemetryBody.equals(bodyId)
                || !java.util.Arrays.equals(satelliteTelemetryIds, ids)
                || estimatedTransferTicks != nextEstimate
                || estimatedTransferFuelMb != nextFuelEstimate
                || scienceVisitedBodies != nextScienceBodies
                || scienceDiscoveredLandmarks != nextScienceLandmarks
                || scienceAnalyzedLandmarks != nextScienceAnalyses
                || scienceTotalBodies != nextScienceBodyTotal
                || scienceTotalLandmarks != nextScienceLandmarkTotal
                || solarSystemEpochValid != epochValid
                || solarSystemEpochGameTime != epochGameTime;
        if (!changed) return;
        satelliteTelemetryTotal = data.count();
        satelliteTelemetryLocal = local.size();
        satelliteTelemetryBody = bodyId;
        satelliteTelemetryIds = ids;
        estimatedTransferTicks = nextEstimate;
        estimatedTransferFuelMb = nextFuelEstimate;
        scienceVisitedBodies = nextScienceBodies;
        scienceDiscoveredLandmarks = nextScienceLandmarks;
        scienceAnalyzedLandmarks = nextScienceAnalyses;
        scienceTotalBodies = nextScienceBodyTotal;
        scienceTotalLandmarks = nextScienceLandmarkTotal;
        solarSystemEpochValid = epochValid;
        solarSystemEpochGameTime = epochGameTime;
        syncClient();
    }

    public String[] getSatelliteRows() {
        String body = CelestialSystem.findBody(satelliteTelemetryBody)
                .map(CelestialSystem.Body::nameRu).orElse(satelliteTelemetryBody);
        String[] rows = new String[]{
                "-- ORBITAL SATELLITES --",
                "BODY " + body.toUpperCase(Locale.ROOT),
                "LOCAL " + satelliteTelemetryLocal,
                "TOTAL " + satelliteTelemetryTotal + "/" + OrbitalSatelliteSavedData.MAX_SATELLITES,
                satelliteTelemetryIds[0].isEmpty() ? "SAT --" : satelliteTelemetryIds[0],
                satelliteTelemetryIds[1].isEmpty() ? "SAT --" : satelliteTelemetryIds[1],
                satelliteTelemetryIds[2].isEmpty() ? "SAT --" : satelliteTelemetryIds[2],
                satelliteTelemetryIds[3].isEmpty() ? "SAT --" : satelliteTelemetryIds[3]
        };
        return rows;
    }


    public String[] getScienceRows() {
        int pending = Math.max(0, scienceDiscoveredLandmarks - scienceAnalyzedLandmarks);
        return new String[]{
                "-- SCIENCE LOG --",
                "BODIES " + scienceVisitedBodies + "/" + scienceTotalBodies,
                "POI " + scienceDiscoveredLandmarks + "/" + scienceTotalLandmarks,
                "ANALYZED " + scienceAnalyzedLandmarks,
                "PENDING " + pending,
                "STATUS WORLD SHARED",
                "SCANNER / LAB LINKED",
                "/orbital research"
        };
    }

    private void updateOrbitTelemetry(
            OrbitalMechanicsSimulation.OrbitElements orbit, long gameTime) {
        boolean valid = orbit != null
                && Double.isFinite(orbit.specificEnergy())
                && Double.isFinite(orbit.semiMajorAxis())
                && Double.isFinite(orbit.eccentricity())
                && Double.isFinite(orbit.inclinationDegrees())
                && Double.isFinite(orbit.ascendingNodeLongitudeDegrees())
                && Double.isFinite(orbit.argumentOfPeriapsisDegrees())
                && Double.isFinite(orbit.trueAnomalyDegrees());
        if (!valid) {
            craftOrbitTelemetryValid = false;
            craftOrbitBound = false;
            craftOrbitPeriapsis = 0.0D;
            craftOrbitApoapsis = 0.0D;
            craftOrbitEccentricity = 0.0D;
            craftOrbitPeriodSeconds = 0.0D;
            craftOrbitRadialVelocity = 0.0D;
            craftOrbitInclinationDegrees = 0.0D;
            craftOrbitAscendingNodeLongitudeDegrees = 0.0D;
            craftOrbitArgumentOfPeriapsisDegrees = 0.0D;
            craftOrbitTrueAnomalyDegrees = 0.0D;
        } else {
            craftOrbitTelemetryValid = true;
            craftOrbitBound = orbit.bound();
            craftOrbitPeriapsis = Double.isFinite(orbit.periapsis())
                    ? Math.max(0.0D, orbit.periapsis()) : 0.0D;
            craftOrbitApoapsis = Double.isFinite(orbit.apoapsis())
                    ? Math.max(0.0D, orbit.apoapsis()) : 0.0D;
            craftOrbitEccentricity = Math.max(0.0D, orbit.eccentricity());
            craftOrbitPeriodSeconds = Double.isFinite(orbit.periodSeconds())
                    ? Math.max(0.0D, orbit.periodSeconds()) : 0.0D;
            craftOrbitRadialVelocity = Double.isFinite(orbit.radialVelocity())
                    ? orbit.radialVelocity() : 0.0D;
            craftOrbitInclinationDegrees = Math.max(0.0D, Math.min(180.0D, orbit.inclinationDegrees()));
            craftOrbitAscendingNodeLongitudeDegrees = normalise(orbit.ascendingNodeLongitudeDegrees());
            craftOrbitArgumentOfPeriapsisDegrees = normalise(orbit.argumentOfPeriapsisDegrees());
            craftOrbitTrueAnomalyDegrees = normalise(orbit.trueAnomalyDegrees());
        }
        // The actual orbital elements move continuously; publish a compact update twice per second.
        if (gameTime % 10L == 0L) syncClient();
    }

    public String[] getShipOrbitRows() {
        String body = CelestialSystem.findBody(flightState.currentBodyId())
                .map(CelestialSystem.Body::nameRu).orElse(flightState.currentBodyId());
        if (!craftOrbitTelemetryValid) {
            return new String[]{
                    "-- SHIP ORBIT --",
                    "BODY " + body.toUpperCase(Locale.ROOT),
                    "ORBIT NOT SOLVED",
                    "WAIT FOR TELEMETRY",
                    "PERIAP --",
                    "APOAP --",
                    "ECC --",
                    "INC --",
                    "RAAN --",
                    "ARGP --",
                    "TRUE --",
                    "PERIOD --"
            };
        }
        String state = flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER
                ? "TRANSFER" : craftOrbitBound ? "BOUND" : "ESCAPE";
        String periapsis = craftOrbitPeriapsis > 0.0D
                ? String.format(Locale.ROOT, "PERIAP %.0fu", craftOrbitPeriapsis) : "PERIAP --";
        String apoapsis = craftOrbitBound && craftOrbitApoapsis > 0.0D
                ? String.format(Locale.ROOT, "APOAP  %.0fu", craftOrbitApoapsis) : "APOAP  ESCAPE";
        String period = craftOrbitBound && craftOrbitPeriodSeconds > 0.0D
                ? String.format(Locale.ROOT, "PERIOD %.0fs", craftOrbitPeriodSeconds) : "PERIOD OPEN";
        return new String[]{
                "-- SHIP ORBIT --",
                "BODY " + body.toUpperCase(Locale.ROOT),
                "STATE " + state,
                periapsis,
                apoapsis,
                String.format(Locale.ROOT, "ECC %.3f", craftOrbitEccentricity),
                String.format(Locale.ROOT, "INC  %5.1fdeg", craftOrbitInclinationDegrees),
                String.format(Locale.ROOT, "RAAN %5.1fdeg", craftOrbitAscendingNodeLongitudeDegrees),
                String.format(Locale.ROOT, "ARGP %5.1fdeg", craftOrbitArgumentOfPeriapsisDegrees),
                String.format(Locale.ROOT, "TRUE %5.1fdeg", craftOrbitTrueAnomalyDegrees),
                period,
                String.format(Locale.ROOT, "VRAD %+5.1f", craftOrbitRadialVelocity)
        };
    }

    private static String formatPlanDuration(long ticks) {
        long seconds = Math.max(0L, (ticks + 19L) / 20L);
        if (seconds < 60L) return seconds + "s";
        long minutes = (seconds + 59L) / 60L;
        if (minutes < 60L) return minutes + "m";
        long hours = minutes / 60L;
        long remainingMinutes = minutes % 60L;
        if (hours < 24L) return hours + "h" + (remainingMinutes > 0 ? remainingMinutes + "m" : "");
        long days = hours / 24L;
        return days + "d" + (hours % 24L) + "h";
    }

    private OrbitalMechanicsSimulation.OrbitElements getCurrentOrbitElements() {
        if (!craftOrbitTelemetryValid || !craftOrbitBound || craftOrbitPeriapsis <= 0.0D
                || craftOrbitApoapsis <= 0.0D || craftOrbitPeriodSeconds <= 0.0D) return null;
        double mu = OrbitalPhysicsSimulation.gravitationalParameter(flightState.currentBodyId());
        double semiMajorAxis = (craftOrbitPeriapsis + craftOrbitApoapsis) * 0.5D;
        if (!Double.isFinite(mu) || mu <= 0.0D || semiMajorAxis <= 0.0D) return null;
        return new OrbitalMechanicsSimulation.OrbitElements(true, semiMajorAxis,
                craftOrbitEccentricity, craftOrbitPeriapsis, craftOrbitApoapsis,
                craftOrbitPeriodSeconds, -mu / (2.0D * semiMajorAxis),
                craftOrbitRadialVelocity, craftOrbitInclinationDegrees,
                craftOrbitAscendingNodeLongitudeDegrees, craftOrbitArgumentOfPeriapsisDegrees,
                craftOrbitTrueAnomalyDegrees);
    }

    private OrbitalNavigationSimulation.ManeuverNodes getCurrentManeuverNodes() {
        double mu = OrbitalPhysicsSimulation.gravitationalParameter(flightState.currentBodyId());
        return OrbitalNavigationSimulation.predictManeuverNodes(
                getCurrentOrbitElements(), mu, flightState.targetBodyId());
    }

    public String[] getTransferPlanRows(long gameTime) {
        String target = CelestialSystem.findBody(flightState.targetBodyId())
                .map(CelestialSystem.Body::nameRu).orElse(flightState.targetBodyId());
        OrbitalNavigationSimulation.TransferPlan plan = OrbitalNavigationSimulation.planTransfer(
                flightState.currentBodyId(), flightState.targetBodyId(), gameTime);
        if (!plan.valid()) {
            return new String[]{
                    "-- TRANSFER PLAN --",
                    "TARGET " + target.toUpperCase(Locale.ROOT),
                    "PLAN UNAVAILABLE",
                    plan.message(),
                    "SELECT ANOTHER BODY",
                    "ORBIT DATA REQUIRED",
                    "",
                    "R-CLICK: PAGE"
            };
        }
        String window;
        String impulse;
        String duration;
        if (flightState.phase() == OrbitalFlightSimulation.Phase.DESCENT) {
            if (descentBurnPlanned && transferBurnActive) {
                window = transferBurnAlignment >= 0.75D ? "DEORBIT ALIGNED" : "ALIGN DEORBIT";
                impulse = String.format(Locale.ROOT, "DV %.1f/%.1f",
                        transferBurnProgress, transferBurnRequiredDeltaV);
            } else {
                window = "ATMOSPHERIC ENTRY";
                impulse = "BURN " + (descentBurnPlanned ? "WAITING" : "COMPLETE");
            }
            duration = "ETA " + formatPlanDuration(flightState.descentTicksRemaining());
        } else if (flightState.phase() == OrbitalFlightSimulation.Phase.TRANSFER) {
            if (transferBurnActive) {
                if (!engineControlState.armed() || activeEngineCount == 0) window = "BURN PAUSED";
                else if (transferCaptureBurnPlanned) {
                    window = transferBurnAlignment >= 0.75D ? "CAPTURE ALIGNED" : "ALIGN CAPTURE";
                } else {
                    window = transferBurnAlignment >= 0.75D ? "BURN ALIGNED" : "ALIGN VECTOR";
                }
                impulse = String.format(Locale.ROOT, "DV %.1f/%.1f",
                        transferBurnProgress, transferBurnRequiredDeltaV);
            } else if (transferCaptureBurnPlanned) {
                window = "CAPTURE CHECK";
                impulse = "BRAKE DONE";
            } else {
                window = "COAST / ARRIVAL";
                impulse = "DEPARTURE DONE";
            }
            duration = "ETA " + formatPlanDuration(flightState.transferTicksRemaining());
        } else {
            window = plan.windowOpen() ? "WINDOW OPEN"
                    : "WAIT " + formatPlanDuration(plan.waitTicks());
            impulse = String.format(Locale.ROOT, "DV OUT %.2f", plan.departureDeltaV());
            duration = "TOF " + formatPlanDuration(plan.flightTicks());
        }
        String phase = String.format(Locale.ROOT, "PHASE %03.0f>%03.0f",
                plan.currentPhaseDegrees(), plan.requiredPhaseDegrees());
        String arrival = String.format(Locale.ROOT, "ARRIVE DV %.2f", plan.arrivalDeltaV());
        double planeChangeDeltaV = OrbitalNavigationSimulation.planeChangeDeltaV(
                flightState.currentBodyId(), flightState.targetBodyId(), gameTime);
        String planeChange = String.format(Locale.ROOT, "PLANE MIN DV %.2f", planeChangeDeltaV);
        OrbitalNavigationSimulation.ManeuverNodes nodes = getCurrentManeuverNodes();
        String ascendingNode = nodes.valid()
                ? "AN T+" + formatPlanDuration(nodes.ascending().timeToNodeTicks())
                    + String.format(Locale.ROOT, " DV %.1f", nodes.ascending().planeChangeDeltaV())
                : "AN -- / " + nodes.message();
        String descendingNode = nodes.valid()
                ? "DN T+" + formatPlanDuration(nodes.descending().timeToNodeTicks())
                    + String.format(Locale.ROOT, " DV %.1f", nodes.descending().planeChangeDeltaV())
                : "DN --";
        String mode = plan.localRoute() ? "LOCAL RENDEZVOUS" : "HOHMANN TRANSFER";
        return new String[]{
                "-- TRANSFER PLAN --",
                "TARGET " + target.toUpperCase(Locale.ROOT),
                mode,
                window,
                duration,
                phase,
                impulse,
                arrival,
                planeChange,
                ascendingNode,
                descendingNode
        };
    }

    public String[] getThermalRows() {
        return new String[]{
                "-- THERMAL SYS --",
                String.format(Locale.ROOT, "HULL %+5.0fC", atmosphericHeatingState.hullTemperatureC()),
                String.format(Locale.ROOT, "PEAK %+5.0fC", atmosphericHeatingState.peakTemperatureC()),
                String.format(Locale.ROOT, "LOAD %3.0f%%", atmosphericHeatingState.heatLoadPercent()),
                "SHIELDED " + lastShieldedHullBlocks,
                "EXPOSED  " + lastExposedHullBlocks,
                "TILES LOST " + totalShieldTilesFailed,
                "WEARING   " + shieldWearSeconds.size(),
                "PARACHUTE " + (lastDeployedParachutes > 0 ? "OPEN x" + lastDeployedParachutes : "STOWED"),
                "STATUS " + atmosphericHeatingState.statusLabel()
        };
    }

    public String[] getEnvironmentRows() {
        boolean inertialFrame = getLevel() != null
                && getLevel().dimension().equals(OrbitalDimensions.DEEP_SPACE);
        String environmentBodyId = switch (flightState.phase()) {
            case TRANSFER, DESCENT -> flightState.targetBodyId();
            default -> flightState.currentBodyId();
        };
        boolean deepSpace = inertialFrame && currentAtmosphericDensityRatio < 0.005D;
        CelestialEnvironmentSimulation.Conditions conditions = deepSpace
                ? CelestialEnvironmentSimulation.deepSpace()
                : CelestialEnvironmentSimulation.conditionsAt(environmentBodyId, currentAtmosphericAltitude);
        String body = deepSpace ? "DEEP SPACE"
                : CelestialSystem.findBody(environmentBodyId)
                        .map(CelestialSystem.Body::nameRu)
                        .orElse(environmentBodyId).toUpperCase(Locale.ROOT);
        return new String[]{
                "-- ENVIRONMENT --",
                "FRAME " + (inertialFrame ? "INERTIAL" : "SURFACE"),
                "SPACE LINK " + OrbitalSpaceTransitionHandler.status(),
                "LOC " + body,
                String.format(Locale.ROOT, "ALT %5.0fm", conditions.altitude()),
                String.format(Locale.ROOT, "PRESS %6.2fkPa", conditions.pressureKpa()),
                String.format(Locale.ROOT, "GRAV %5.2fg", conditions.gravityG()),
                String.format(Locale.ROOT, "ATM %+4.0fC %s",
                        conditions.temperatureC(), conditions.atmosphere()),
                String.format(Locale.ROOT, "HULL %+4.0fC PK%+4.0f",
                        atmosphericHeatingState.hullTemperatureC(), atmosphericHeatingState.peakTemperatureC()),
                String.format(Locale.ROOT, "HEAT %3.0f%% %+4.0fC/s",
                        atmosphericHeatingState.heatLoadPercent(),
                        atmosphericHeatingState.netHeatingRateCPerSecond()),
                "AIR " + conditions.classification(),
                "THERMAL " + atmosphericHeatingState.statusLabel(),
                "SHIELD " + lastShieldedHullBlocks + " / HOT " + lastExposedHullBlocks,
                "CHUTE " + (lastDeployedParachutes > 0 ? "OPEN x" + lastDeployedParachutes : "STOWED")
        };
    }

    private String cycleSolarMapZoom() {
        solarMapZoomLevel = (solarMapZoomLevel + 1) % CelestialSystem.SOLAR_MAP_ZOOM_LEVELS;
        syncClient();
        return "Масштаб карты: " + CelestialSystem.solarMapZoomLabel(solarMapZoomLevel)
                + ". ПКМ — следующая страница.";
    }

    /** Supplies the same ephemeris and telemetry as the text solar map to the graphical renderer. */
    /** Supplies synchronized coordinates to the graphical map and world-space sky. */
    public SolarMapRenderData getSolarMapRenderData() {
        if (!isDisplayModule()) return null;
        AvionicsModuleBlockEntity computer = getLinkedComputer();
        if (computer == null || !computer.isPowered()) return null;
        Level level = getLevel();
        if (level == null) return null;
        boolean inertialFrame = level.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        long mapTime = CelestialSystem.mapTime(computer.solarSystemEpochValid,
                computer.solarSystemEpochGameTime, level.getGameTime(), inertialFrame);
        String selected = computer.flightState.targetBodyId();
        if (CelestialSystem.findBody(selected).isEmpty()) selected = computer.flightState.currentBodyId();
        CelestialSystem.Position ship = computer.telemetryLinked
                ? computer.getFlightMapPosition(mapTime) : null;
        return new SolarMapRenderData(selected, computer.flightState.currentBodyId(),
                computer.flightState.targetBodyId(), mapTime, solarMapZoomLevel, ship,
                computer.flightState.phase(), computer.getCurrentOrbitElements(),
                computer.getCurrentManeuverNodes(), computer.solarSystemOffsetX,
                computer.solarSystemOffsetZ, computer.solarSystemEpochValid,
                inertialFrame, displayPage == 5,
                computer.maneuverProgradeDeltaV, computer.maneuverNormalDeltaV,
                computer.maneuverRadialDeltaV, computer.maneuverNode,
                computer.manualManeuverPlanned, computer.manualManeuverBurnActive,
                computer.manualManeuverBurnTick, computer.transferBurnAlignment,
                computer.getManeuverPlansSnapshot(), computer.selectedManeuverId, computer.activeManeuverId);
    }

    /**
     * Cockpit map snapshot. Unlike the legacy MFD renderer this does not require
     * a display block, a selected MFD page, or an open block-entity screen.
     */
    public SolarMapRenderData getCockpitMapRenderData() {
        if (!isComputerModule()) return null;
        Level level = getLevel();
        if (level == null) return null;
        boolean inertialFrame = level.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        long mapTime = CelestialSystem.mapTime(solarSystemEpochValid,
                solarSystemEpochGameTime, level.getGameTime(), inertialFrame);
        String selected = flightState.targetBodyId();
        if (CelestialSystem.findBody(selected).isEmpty()) selected = flightState.currentBodyId();
        CelestialSystem.Position ship = telemetryLinked ? getFlightMapPosition(mapTime) : null;
        return new SolarMapRenderData(selected, flightState.currentBodyId(), flightState.targetBodyId(),
                mapTime, solarMapZoomLevel, ship, flightState.phase(), getCurrentOrbitElements(),
                getCurrentManeuverNodes(), solarSystemOffsetX, solarSystemOffsetZ,
                solarSystemAnchored, inertialFrame, false,
                maneuverProgradeDeltaV, maneuverNormalDeltaV, maneuverRadialDeltaV,
                maneuverNode, manualManeuverPlanned, manualManeuverBurnActive,
                manualManeuverBurnTick, transferBurnAlignment,
                getManeuverPlansSnapshot(), selectedManeuverId, activeManeuverId);
    }

    /** Applies map/editor commands on the server; the client never edits flight state directly. */
    public void applyCockpitMapAction(int action, int amount) {
        Level level = getLevel();
        if (!isComputerModule() || level == null || level.isClientSide) return;
        switch (action) {
            case 0, 1 -> {
                int current = 0;
                int cursor = 0;
                for (CelestialSystem.Body body : CelestialSystem.BODIES) {
                    if (body.isStar()) continue;
                    if (body.id().equals(flightState.targetBodyId())) current = cursor;
                    cursor++;
                }
                int size = cursor;
                if (size > 0) {
                    int wanted = Math.floorMod(current + (action == 0 ? -1 : 1), size);
                    cursor = 0;
                    for (CelestialSystem.Body body : CelestialSystem.BODIES) {
                        if (body.isStar()) continue;
                        if (cursor++ == wanted) {
                            flightState = flightState.withTarget(body.id(),
                                    "Цель карты: " + body.nameRu());
                            break;
                        }
                    }
                }
            }
            case 2, 3 -> solarMapZoomLevel = CelestialSystem.clampSolarMapZoom(
                    solarMapZoomLevel + (action == 2 ? -1 : 1));
            case 4 -> {
                if (canEditSelectedManeuver()) {
                    maneuverNode = 1 - maneuverNode;
                    saveSelectedManeuverEditor();
                }
            }
            case 5, 6 -> {
                if (canEditSelectedManeuver()) {
                    maneuverProgradeDeltaV = clampManeuverDeltaV(
                            maneuverProgradeDeltaV + (action == 5 ? -0.5D : 0.5D));
                    saveSelectedManeuverEditor();
                }
            }
            case 7, 8 -> {
                if (canEditSelectedManeuver()) {
                    maneuverNormalDeltaV = clampManeuverDeltaV(
                            maneuverNormalDeltaV + (action == 7 ? -0.5D : 0.5D));
                    saveSelectedManeuverEditor();
                }
            }
            case 9, 10 -> {
                if (canEditSelectedManeuver()) {
                    maneuverRadialDeltaV = clampManeuverDeltaV(
                            maneuverRadialDeltaV + (action == 9 ? -0.5D : 0.5D));
                    saveSelectedManeuverEditor();
                }
            }
            case 11, 18 -> queueSelectedManeuver(level);
            case 12 -> cancelActiveManeuver(level);
            case 14 -> createManeuverDraft();
            case 15 -> selectManeuverRelative(-1);
            case 16 -> selectManeuverRelative(1);
            case 17 -> removeSelectedManeuver(level);
            case 13 -> {
                int bodyIndex = amount;
                if (bodyIndex >= 0 && bodyIndex < CelestialSystem.BODIES.size()) {
                    CelestialSystem.Body body = CelestialSystem.BODIES.get(bodyIndex);
                    if (!body.isStar()) {
                        flightState = flightState.withTarget(body.id(),
                                "Цель выбрана на карте: " + body.nameRu());
                    }
                }
            }
            default -> { return; }
        }
        syncClient();
    }

    private List<ManeuverNodeSnapshot> getManeuverPlansSnapshot() {
        return List.copyOf(maneuverPlans);
    }

    private ManeuverNodeSnapshot findManeuverPlan(int id) {
        for (ManeuverNodeSnapshot plan : maneuverPlans) if (plan.id() == id) return plan;
        return null;
    }

    private int indexOfManeuverPlan(int id) {
        for (int i = 0; i < maneuverPlans.size(); i++) {
            if (maneuverPlans.get(i).id() == id) return i;
        }
        return -1;
    }

    private boolean canEditSelectedManeuver() {
        ManeuverNodeSnapshot selected = findManeuverPlan(selectedManeuverId);
        return selected == null || (!selected.queued() && selected.id() != activeManeuverId);
    }

    private void saveSelectedManeuverEditor() {
        int index = indexOfManeuverPlan(selectedManeuverId);
        if (index < 0) return;
        ManeuverNodeSnapshot old = maneuverPlans.get(index);
        if (old.queued() || old.id() == activeManeuverId) return;
        maneuverPlans.set(index, new ManeuverNodeSnapshot(old.id(), maneuverNode,
                maneuverProgradeDeltaV, maneuverNormalDeltaV, maneuverRadialDeltaV,
                false, Long.MIN_VALUE));
    }

    private void createManeuverDraft() {
        if (maneuverPlans.size() >= MAX_MANEUVER_PLANS) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Достигнут лимит: не более " + MAX_MANEUVER_PLANS + " узлов манёвра.");
            return;
        }
        int id = nextManeuverId++;
        ManeuverNodeSnapshot draft = new ManeuverNodeSnapshot(
                id, maneuverNode, 0.0D, 0.0D, 0.0D, false, Long.MIN_VALUE);
        maneuverPlans.add(draft);
        selectedManeuverId = id;
        maneuverProgradeDeltaV = 0.0D;
        maneuverNormalDeltaV = 0.0D;
        maneuverRadialDeltaV = 0.0D;
    }

    private void selectManeuverRelative(int delta) {
        if (maneuverPlans.isEmpty()) {
            selectedManeuverId = -1;
            return;
        }
        int current = indexOfManeuverPlan(selectedManeuverId);
        int wanted = Math.floorMod((current < 0 ? 0 : current) + delta, maneuverPlans.size());
        ManeuverNodeSnapshot selected = maneuverPlans.get(wanted);
        selectedManeuverId = selected.id();
        maneuverNode = selected.node();
        maneuverProgradeDeltaV = selected.progradeDeltaV();
        maneuverNormalDeltaV = selected.normalDeltaV();
        maneuverRadialDeltaV = selected.radialDeltaV();
    }

    private void removeSelectedManeuver(Level level) {
        ManeuverNodeSnapshot selected = findManeuverPlan(selectedManeuverId);
        if (selected == null) return;
        if (selected.id() == activeManeuverId && manualManeuverBurnActive) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Нельзя удалить узел во время работы двигателя.");
            return;
        }
        maneuverPlans.removeIf(plan -> plan.id() == selected.id());
        if (selected.id() == activeManeuverId) {
            activeManeuverId = -1;
            manualManeuverPlanned = false;
            manualManeuverBurnTick = Long.MIN_VALUE;
        }
        if (maneuverPlans.isEmpty()) {
            selectedManeuverId = -1;
            maneuverProgradeDeltaV = maneuverNormalDeltaV = maneuverRadialDeltaV = 0.0D;
        } else {
            int nextIndex = Math.min(maneuverPlans.size() - 1, Math.max(0, indexOfManeuverPlan(selected.id())));
            ManeuverNodeSnapshot next = maneuverPlans.get(nextIndex);
            selectedManeuverId = next.id();
            maneuverNode = next.node();
            maneuverProgradeDeltaV = next.progradeDeltaV();
            maneuverNormalDeltaV = next.normalDeltaV();
            maneuverRadialDeltaV = next.radialDeltaV();
        }
        if (!manualManeuverPlanned && !manualManeuverBurnActive) activateNextQueuedManeuver(level);
    }

    private void queueSelectedManeuver(Level level) {
        if (flightState.phase() != OrbitalFlightSimulation.Phase.LOW_ORBIT
                && flightState.phase() != OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Узлы можно ставить в очередь только на устойчивой орбите.");
            return;
        }
        if (selectedManeuverId < 0) createManeuverDraft();
        int index = indexOfManeuverPlan(selectedManeuverId);
        if (index < 0) return;
        ManeuverNodeSnapshot selected = maneuverPlans.get(index);
        if (selected.queued()) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Этот узел уже находится в очереди.");
            return;
        }
        if (!canEditSelectedManeuver()) return;
        saveSelectedManeuverEditor();
        selected = maneuverPlans.get(index);
        double magnitude = Math.sqrt(selected.progradeDeltaV() * selected.progradeDeltaV()
                + selected.normalDeltaV() * selected.normalDeltaV()
                + selected.radialDeltaV() * selected.radialDeltaV());
        if (!Double.isFinite(magnitude) || magnitude < 0.05D) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Задай ненулевой Δv для выбранного узла.");
            return;
        }
        maneuverPlans.set(index, new ManeuverNodeSnapshot(selected.id(), selected.node(),
                selected.progradeDeltaV(), selected.normalDeltaV(), selected.radialDeltaV(),
                true, Long.MIN_VALUE));
        if (activeManeuverId < 0 && !manualManeuverPlanned && !manualManeuverBurnActive) {
            activateNextQueuedManeuver(level);
        } else {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Узел добавлен в очередь манёвров.");
        }
    }

    private void activateNextQueuedManeuver(Level level) {
        if (activeManeuverId >= 0 || manualManeuverPlanned || manualManeuverBurnActive) return;
        ManeuverNodeSnapshot next = maneuverPlans.stream()
                .filter(ManeuverNodeSnapshot::queued)
                .findFirst().orElse(null);
        if (next == null) return;
        activeManeuverId = next.id();
        selectedManeuverId = next.id();
        maneuverNode = next.node();
        maneuverProgradeDeltaV = next.progradeDeltaV();
        maneuverNormalDeltaV = next.normalDeltaV();
        maneuverRadialDeltaV = next.radialDeltaV();
        activeManeuverProgradeDeltaV = next.progradeDeltaV();
        activeManeuverNormalDeltaV = next.normalDeltaV();
        activeManeuverRadialDeltaV = next.radialDeltaV();
        scheduleManualManeuver(level);
        if (!manualManeuverPlanned) {
            int failedIndex = indexOfManeuverPlan(next.id());
            if (failedIndex >= 0) {
                ManeuverNodeSnapshot failed = maneuverPlans.get(failedIndex);
                maneuverPlans.set(failedIndex, new ManeuverNodeSnapshot(failed.id(), failed.node(),
                        failed.progradeDeltaV(), failed.normalDeltaV(), failed.radialDeltaV(),
                        false, Long.MIN_VALUE));
            }
            activeManeuverId = -1;
            activeManeuverProgradeDeltaV = 0.0D;
            activeManeuverNormalDeltaV = 0.0D;
            activeManeuverRadialDeltaV = 0.0D;
        }
    }

    private void cancelActiveManeuver(Level level) {
        if (manualManeuverBurnActive) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Узел уже выполняется; сначала переведи двигатель в SAFE.");
            return;
        }
        if (activeManeuverId >= 0) {
            final int cancelledId = activeManeuverId;
            maneuverPlans.removeIf(plan -> plan.id() == cancelledId);
            activeManeuverId = -1;
            activeManeuverProgradeDeltaV = 0.0D;
            activeManeuverNormalDeltaV = 0.0D;
            activeManeuverRadialDeltaV = 0.0D;
        }
        manualManeuverPlanned = false;
        manualManeuverBurnTick = Long.MIN_VALUE;
        activateNextQueuedManeuver(level);
    }

    private void scheduleManualManeuver(Level level) {
        if (flightState.phase() != OrbitalFlightSimulation.Phase.LOW_ORBIT
                && flightState.phase() != OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Узел манёвра можно планировать только на орбите.");
            return;
        }
        double magnitude = Math.sqrt(maneuverProgradeDeltaV * maneuverProgradeDeltaV
                + maneuverNormalDeltaV * maneuverNormalDeltaV
                + maneuverRadialDeltaV * maneuverRadialDeltaV);
        if (!Double.isFinite(magnitude) || magnitude < 0.05D) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Сначала задай ненулевой импульс в редакторе манёвров.");
            return;
        }
        OrbitalNavigationSimulation.ManeuverNodes nodes = getCurrentManeuverNodes();
        if (nodes == null || !nodes.valid()) {
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Для планирования узла необходима устойчивая орбита.");
            return;
        }
        OrbitalNavigationSimulation.NodePass selected = maneuverNode == 0
                ? nodes.ascending() : nodes.descending();
        manualManeuverBurnTick = level.getGameTime() + selected.timeToNodeTicks();
        int activeIndex = indexOfManeuverPlan(activeManeuverId);
        if (activeIndex >= 0) {
            ManeuverNodeSnapshot activePlan = maneuverPlans.get(activeIndex);
            maneuverPlans.set(activeIndex, new ManeuverNodeSnapshot(activePlan.id(), activePlan.node(),
                    activePlan.progradeDeltaV(), activePlan.normalDeltaV(), activePlan.radialDeltaV(),
                    true, manualManeuverBurnTick));
        }
        manualManeuverPlanned = true;
        flightState = flightState.withTarget(flightState.targetBodyId(),
                "Орбитальный узел " + selected.label() + " запланирован. Включи ARM и направь тягу по маркеру.");
    }

    private void tickPlannedManeuver(
            ServerLevel level, ServerSubLevel subLevel, RigidBodyHandle handle,
            Quaterniond orientation, Vector3d shipPosition, Vector3d shipVelocity,
            double mass, long now, boolean inertialFrame, SolarSystemSavedData system) {
        if (!manualManeuverPlanned && !manualManeuverBurnActive && activeManeuverId < 0) {
            activateNextQueuedManeuver(level);
        }
        if (!manualManeuverPlanned || manualManeuverBurnActive
                || now < manualManeuverBurnTick) return;
        if ((flightState.phase() != OrbitalFlightSimulation.Phase.LOW_ORBIT
                && flightState.phase() != OrbitalFlightSimulation.Phase.ARRIVAL_ORBIT)
                || !handle.isValid() || mass <= 0.0D) {
            cancelCurrentQueuedManeuver();
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Орбитальный узел отменён: корабль покинул расчётную орбиту.");
            syncClient();
            return;
        }
        if (!engineControlWasLinked || !engineControlState.armed()
                || engineControlState.throttle() <= 0.0F || activeEngineCount < 1
                || currentEngineThrust < 0.01D) {
            // Keep the node queued until the pilot arms and aligns the propulsion system.
            manualManeuverBurnTick = now + 1L;
            return;
        }
        String bodyId = flightState.currentBodyId();
        CelestialSystem.Position centre = OrbitalPhysicsSimulation.centre(
                bodyId, system, now, inertialFrame);
        Vector3d radial = new Vector3d(shipPosition).sub(centre.x(), centre.y(), centre.z());
        OrbitalMechanicsSimulation.Vector3 bodyVelocity =
                OrbitalPhysicsSimulation.orbitalVelocity(bodyId, now, inertialFrame);
        Vector3d relativeVelocity = new Vector3d(shipVelocity).sub(
                bodyVelocity.x(), bodyVelocity.y(), bodyVelocity.z());
        if (radial.lengthSquared() < 1.0E-8D || relativeVelocity.lengthSquared() < 1.0E-8D) {
            cancelCurrentQueuedManeuver();
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Орбитальный манёвр отменён: невозможно определить локальную систему координат.");
            syncClient();
            return;
        }
        radial.normalize();
        Vector3d normal = new Vector3d(radial).cross(relativeVelocity).normalize();
        if (normal.lengthSquared() < 1.0E-8D) {
            cancelCurrentQueuedManeuver();
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Орбитальный манёвр отменён: неопределена нормаль орбиты.");
            syncClient();
            return;
        }
        Vector3d prograde = new Vector3d(normal).cross(radial).normalize();
        Vector3d desired = new Vector3d(prograde).mul(activeManeuverProgradeDeltaV)
                .fma(activeManeuverNormalDeltaV, normal)
                .fma(activeManeuverRadialDeltaV, radial);
        double deltaV = desired.length();
        if (!Double.isFinite(deltaV) || deltaV < 0.05D) {
            cancelCurrentQueuedManeuver();
            flightState = flightState.withTarget(flightState.targetBodyId(),
                    "Орбитальный манёвр отменён: импульс равен нулю.");
            syncClient();
            return;
        }
        desired.normalize();
        transferBurnDirectionX = desired.x;
        transferBurnDirectionY = desired.y;
        transferBurnDirectionZ = desired.z;
        transferBurnRequiredDeltaV = deltaV;
        transferBurnProgress = 0.0D;
        transferBurnAlignment = 0.0D;
        transferCaptureBurnPlanned = false;
        descentBurnPlanned = false;
        transferBurnActive = true;
        manualManeuverBurnActive = true;
        manualManeuverPlanned = false;
        manualManeuverBurnTick = Long.MIN_VALUE;
        flightState = flightState.withTarget(flightState.targetBodyId(),
                "Узел манёвра достигнут. Совмести вектор тяги с маркером и удерживай ARM.");
        syncClient();
    }

    private void cancelCurrentQueuedManeuver() {
        if (activeManeuverId >= 0) {
            int cancelledId = activeManeuverId;
            maneuverPlans.removeIf(plan -> plan.id() == cancelledId);
        }
        activeManeuverId = -1;
        activeManeuverProgradeDeltaV = 0.0D;
        activeManeuverNormalDeltaV = 0.0D;
        activeManeuverRadialDeltaV = 0.0D;
        manualManeuverPlanned = false;
        manualManeuverBurnTick = Long.MIN_VALUE;
    }

    private static double clampManeuverDeltaV(double value) {
        if (!Double.isFinite(value)) return 0.0D;
        return Math.max(-100.0D, Math.min(100.0D, value));
    }

    public String[] getDisplayRows() {
        AvionicsModuleBlockEntity computer = getLinkedComputer();
        if (computer == null)
            return new String[]{"ORBITAL MFD", "NO COMPUTER", "LINK SEARCH...", "", "", "", "", "R-CLICK: PAGE"};
        if (!computer.isPowered())
            return new String[]{"ORBITAL MFD", "COMPUTER OFF", "CHECK POWER", "", "", "", "", "R-CLICK: PAGE"};
        Level level = getLevel();
        long gameTime = level == null ? 0L : level.getGameTime();
        boolean inertialFrame = level != null
                && level.dimension().equals(OrbitalDimensions.DEEP_SPACE);
        long mapTime = CelestialSystem.mapTime(
                computer.solarSystemEpochValid, computer.solarSystemEpochGameTime,
                gameTime, inertialFrame);
        if (displayPage == 4) {
            return CelestialSystem.navigationRows(
                    computer.flightState.targetBodyId(), mapTime, computer.getFlightMapPosition(mapTime));
        }
        if (displayPage == 5) {
            return CelestialSystem.orbitalMapRows(
                    computer.flightState.targetBodyId(), mapTime,
                    computer.getFlightMapPosition(mapTime), solarMapZoomLevel);
        }
        if (displayPage == 6) return computer.getEngineStatusRows();
        if (displayPage == 7) return computer.getFlightStatusRows();
        if (displayPage == 8) return computer.getEnvironmentRows();
        if (displayPage == 9) return computer.getSatelliteRows();
        if (displayPage == 10) return computer.getShipOrbitRows();
        if (displayPage == 11) return computer.getScienceRows();
        if (displayPage == 12) return computer.getTransferPlanRows(gameTime);
        if (displayPage == 13) return computer.getDockingRows();
        if (displayPage == 14) return computer.getThermalRows();
        if (displayPage == 1) {
            AvionicsModuleBlockEntity lifeSupport = computer.findLinkedLifeSupportModule();
            if (lifeSupport != null) {
                return lifeSupport.isPowered()
                        ? lifeSupport.getLifeSupportRows()
                        : new String[]{"-- LIFE SUPPORT --", "UNIT POWER OFF", "SHIFT+CLICK TO ON", "", "", "", "", "R-CLICK: PAGE"};
            }
            CommandCapsuleBlockEntity legacyCabin = findTelemetrySource();
            if (legacyCabin != null) {
                return new String[]{
                        "-- LIFE SUPPORT --",
                        String.format(Locale.ROOT, "O2  %5.1f%%", legacyCabin.getOxygenReserve()),
                        String.format(Locale.ROOT, "PRS %5.1f kPa", legacyCabin.getCabinPressure()),
                        "CREW " + legacyCabin.getLifeSupportOccupants(),
                        "LIFE " + legacyCabin.getLifeSupportStatusLabel(),
                        "AIR " + (legacyCabin.isOxygenFlowActive() ? "FLOW" : "OFF"),
                        "HATCH " + (legacyCabin.isHatchOpen() ? "OPEN" : "SEALED"),
                        "R-CLICK: PAGE"
                };
            }
            return new String[]{"-- LIFE SUPPORT --", "NO LIFE UNIT", "INSTALL MODULE", "", "", "", "", "R-CLICK: PAGE"};
        }
        if (!computer.telemetryLinked) {
            if (displayPage == 1)
                return new String[]{"-- LIFE SUPPORT --", "NO CABIN DATA", "LIFE MODULE OFF", "", "", "", "", "R-CLICK: PAGE"};
            return new String[]{"ORBITAL MFD", "COMPUTER ONLINE", "NO PHYSICS LINK", "ASSEMBLE CRAFT", "", "", "", "R-CLICK: PAGE"};
        }

        CommandCapsuleBlockEntity cabin = findTelemetrySource();
        return switch (displayPage) {
            case 1 -> cabin == null
                    ? new String[]{"-- LIFE SUPPORT --", "NO CABIN MODULE", "O2 DATA UNAVAILABLE", "", "", "", "", "R-CLICK: PAGE"}
                    : new String[]{
                            "-- LIFE SUPPORT --",
                            String.format(Locale.ROOT, "O2  %5.1f%%", cabin.getOxygenReserve()),
                            String.format(Locale.ROOT, "PRS %5.1f kPa", cabin.getCabinPressure()),
                            "CREW " + cabin.getLifeSupportOccupants(),
                            "LIFE " + cabin.getLifeSupportStatusLabel(),
                            "AIR " + (cabin.isOxygenFlowActive() ? "FLOW" : "OFF"),
                            "HATCH " + (cabin.isHatchOpen() ? "OPEN" : "SEALED"),
                            "R-CLICK: PAGE"
                    };
            case 2 -> new String[]{
                    "-- ATTITUDE --",
                    String.format(Locale.ROOT, "PITCH %+6.1f", computer.pitch),
                    String.format(Locale.ROOT, "ROLL  %+6.1f", computer.roll),
                    String.format(Locale.ROOT, "HDG   %6.1f", computer.yaw),
                    String.format(Locale.ROOT, "ANG   %6.1f", computer.angularSpeed),
                    "PHYSICS LINK OK",
                    "CRAFT ORIENTATION",
                    "R-CLICK: PAGE"
            };
            case 3 -> {
                AvionicsModuleBlockEntity battery = computer.findLinkedPowerModule();
                yield new String[]{
                        "-- SYSTEM STATUS --",
                        "COMPUTER ONLINE",
                        "AVIONICS " + (cabin == null || cabin.isAvionicsPowered() ? "ON" : "OFF"),
                        "TELEMETRY OK",
                        "ALT " + String.format(Locale.ROOT, "%.0fm", computer.altitude),
                        "SPD " + String.format(Locale.ROOT, "%.1fm/s", computer.totalSpeed),
                        "POWER " + (battery == null ? "INTERNAL"
                                : String.format(Locale.ROOT, "%.0f%%", battery.getPowerPercentage())),
                        "R-CLICK: PAGE"
                };
            }
            default -> new String[]{
                    "-- NAV / FLIGHT --",
                    String.format(Locale.ROOT, "ALT  %7.0fm", computer.altitude),
                    String.format(Locale.ROOT, "VSPD %+6.1fm/s", computer.verticalSpeed),
                    String.format(Locale.ROOT, "HSPD %6.1fm/s", computer.horizontalSpeed),
                    String.format(Locale.ROOT, "HDG  %03.0f", computer.yaw),
                    computer.groundTrackValid ? String.format(Locale.ROOT, "TRK  %03.0f", computer.groundTrack) : "TRK  ---",
                    "NAV DATA VALID",
                    "R-CLICK: PAGE"
            };
        };
    }

    private static String pageName(int page) {
        return switch (page) {
            case 1 -> "LIFE SUPPORT";
            case 2 -> "ATTITUDE";
            case 3 -> "SYSTEM STATUS";
            case 4 -> "SOLAR NAV";
            case 5 -> "SOLAR MAP";
            case 6 -> "ENGINE STATUS";
            case 7 -> "FLIGHT SYSTEM";
            case 8 -> "ENVIRONMENT";
            case 9 -> "SATELLITES";
            case 10 -> "SHIP ORBIT";
            case 11 -> "SCIENCE";
            case 12 -> "TRANSFER PLAN";
            case 13 -> "RENDEZVOUS";
            case 14 -> "THERMAL";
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
        tag.putInt("SolarMapZoomLevel", solarMapZoomLevel);
        tag.putBoolean("NetworkPowered", networkPowered);
        tag.putBoolean("ExternalPowerAvailable", externalPowerAvailable);
        if (linkedComputerPos != null) tag.putLong("LinkedComputerPos", linkedComputerPos.asLong());
        if (linkedEngineControlPos != null) tag.putLong("LinkedEngineControlPos", linkedEngineControlPos.asLong());
        tag.putBoolean("EnginesArmed", engineControlState.armed());
        tag.putFloat("TargetThrottle", engineControlState.throttle());
        tag.putInt("EngineCount", engineCount);
        tag.putInt("ActiveEngineCount", activeEngineCount);
        tag.putDouble("CurrentEngineThrust", currentEngineThrust);
        tag.putDouble("MaximumEngineThrust", maximumEngineThrust);
        tag.putDouble("EngineThrustDirectionLocalX", engineThrustDirectionLocalX);
        tag.putDouble("EngineThrustDirectionLocalY", engineThrustDirectionLocalY);
        tag.putDouble("EngineThrustDirectionLocalZ", engineThrustDirectionLocalZ);
        tag.putBoolean("TransferBurnActive", transferBurnActive);
        tag.putBoolean("TransferCaptureBurnPlanned", transferCaptureBurnPlanned);
        tag.putBoolean("DescentBurnPlanned", descentBurnPlanned);
        if (dockingPartnerSubLevelId != null) tag.putUUID("DockingPartnerSubLevel", dockingPartnerSubLevelId);
        if (dockingPartnerComputerPos != null) tag.putLong("DockingPartnerComputerPos", dockingPartnerComputerPos.asLong());
        tag.putDouble("TransferBurnProgress", transferBurnProgress);
        tag.putDouble("TransferBurnRequiredDeltaV", transferBurnRequiredDeltaV);
        tag.putDouble("TransferBurnDirectionX", transferBurnDirectionX);
        tag.putDouble("TransferBurnDirectionY", transferBurnDirectionY);
        tag.putDouble("TransferBurnDirectionZ", transferBurnDirectionZ);
        tag.putDouble("TransferBurnAlignment", transferBurnAlignment);
        tag.putInt("EngineFuelAmountMb", engineFuelAmountMb);
        tag.putInt("EngineFuelCapacityMb", engineFuelCapacityMb);
        tag.putBoolean("EngineControlWasLinked", engineControlWasLinked);
        if (linkedPowerUnitPos != null) tag.putLong("LinkedPowerUnitPos", linkedPowerUnitPos.asLong());
        tag.putDouble("PowerCellCharge", powerState.charge());
        tag.putBoolean("PowerCellOutput", powerState.outputEnabled());
        if (linkedCapsulePos != null) tag.putLong("LinkedCapsulePos", linkedCapsulePos.asLong());
        if (linkedLifeSupportPos != null) tag.putLong("LinkedLifeSupportPos", linkedLifeSupportPos.asLong());
        tag.putDouble("LifeSupportOxygen", lifeSupportState.oxygen());
        tag.putDouble("LifeSupportPressure", lifeSupportState.pressure());
        tag.putInt("LifeSupportCrew", lifeSupportState.crew());
        tag.putBoolean("LifeSupportVentOpen", lifeSupportState.ventOpen());
        tag.putBoolean("ComputerTelemetryLinked", telemetryLinked);
        tag.putDouble("ComputerAltitude", altitude);
        tag.putDouble("ComputerWorldX", worldX);
        tag.putDouble("ComputerWorldZ", worldZ);
        tag.putDouble("ComputerHorizontalSpeed", horizontalSpeed);
        tag.putDouble("ComputerVerticalSpeed", verticalSpeed);
        tag.putDouble("ComputerTotalSpeed", totalSpeed);
        tag.putDouble("ComputerPitch", pitch);
        tag.putDouble("ComputerYaw", yaw);
        tag.putDouble("ComputerRoll", roll);
        tag.putDouble("ComputerAngularSpeed", angularSpeed);
        tag.putDouble("ComputerGroundTrack", groundTrack);
        tag.putBoolean("ComputerGroundTrackValid", groundTrackValid);
        tag.putBoolean("CraftOrbitTelemetryValid", craftOrbitTelemetryValid);
        tag.putBoolean("CraftOrbitBound", craftOrbitBound);
        tag.putDouble("CraftOrbitPeriapsis", craftOrbitPeriapsis);
        tag.putDouble("CraftOrbitApoapsis", craftOrbitApoapsis);
        tag.putDouble("CraftOrbitEccentricity", craftOrbitEccentricity);
        tag.putDouble("CraftOrbitPeriodSeconds", craftOrbitPeriodSeconds);
        tag.putDouble("CraftOrbitRadialVelocity", craftOrbitRadialVelocity);
        tag.putDouble("CraftOrbitInclinationDegrees", craftOrbitInclinationDegrees);
        tag.putDouble("CraftOrbitAscendingNodeLongitudeDegrees", craftOrbitAscendingNodeLongitudeDegrees);
        tag.putDouble("CraftOrbitArgumentOfPeriapsisDegrees", craftOrbitArgumentOfPeriapsisDegrees);
        tag.putDouble("CraftOrbitTrueAnomalyDegrees", craftOrbitTrueAnomalyDegrees);
        tag.putDouble("AtmosphericHullTemperatureC", atmosphericHeatingState.hullTemperatureC());
        tag.putDouble("AtmosphericPeakHullTemperatureC", atmosphericHeatingState.peakTemperatureC());
        tag.putDouble("AtmosphericNetHeatingRateCps", atmosphericHeatingState.netHeatingRateCPerSecond());
        tag.putDouble("AtmosphericDensityRatio", currentAtmosphericDensityRatio);
        tag.putDouble("AtmosphericAltitude", currentAtmosphericAltitude);
        tag.putBoolean("SupersonicActive", supersonicActive);
        tag.putLong("LastSonicBoomTick", lastSonicBoomTick);
        tag.putInt("ThermalShieldedHullBlocks", lastShieldedHullBlocks);
        tag.putInt("ThermalExposedHullBlocks", lastExposedHullBlocks);
        tag.putInt("DeployedParachuteCount", lastDeployedParachutes);
        tag.putInt("TotalShieldTilesFailed", totalShieldTilesFailed);
        net.minecraft.nbt.ListTag shieldWearList = new net.minecraft.nbt.ListTag();
        shieldWearSeconds.entrySet().stream().limit(2_048).forEach(entry -> {
            CompoundTag wearEntry = new CompoundTag();
            wearEntry.putLong("Pos", entry.getKey());
            wearEntry.putDouble("Seconds", entry.getValue());
            shieldWearList.add(wearEntry);
        });
        tag.put("ShieldTileWear", shieldWearList);
        net.minecraft.nbt.ListTag exposureList = new net.minecraft.nbt.ListTag();
        hullExposureSeconds.entrySet().stream().limit(2_048).forEach(entry -> {
            CompoundTag exposureEntry = new CompoundTag();
            exposureEntry.putLong("Pos", entry.getKey());
            exposureEntry.putDouble("Seconds", entry.getValue());
            exposureList.add(exposureEntry);
        });
        tag.put("HullHeatExposure", exposureList);
        tag.putString("FlightPhase", flightState.phase().name());
        tag.putString("FlightCurrentBody", flightState.currentBodyId());
        tag.putString("FlightTargetBody", flightState.targetBodyId());
        tag.putDouble("FlightAscentStartAltitude", flightState.ascentStartAltitude());
        tag.putInt("FlightTransferTicksTotal", flightState.transferTicksTotal());
        tag.putInt("FlightTransferTicksRemaining", flightState.transferTicksRemaining());
        tag.putInt("FlightDescentTicksTotal", flightState.descentTicksTotal());
        tag.putInt("FlightDescentTicksRemaining", flightState.descentTicksRemaining());
        tag.putString("FlightMessage", flightState.message());
        tag.putDouble("ManeuverProgradeDeltaV", maneuverProgradeDeltaV);
        tag.putDouble("ManeuverNormalDeltaV", maneuverNormalDeltaV);
        tag.putDouble("ManeuverRadialDeltaV", maneuverRadialDeltaV);
        tag.putInt("ManeuverNode", maneuverNode);
        tag.putBoolean("ManualManeuverPlanned", manualManeuverPlanned);
        tag.putBoolean("ManualManeuverBurnActive", manualManeuverBurnActive);
        tag.putLong("ManualManeuverBurnTick", manualManeuverBurnTick);
        tag.putInt("SelectedManeuverId", selectedManeuverId);
        tag.putInt("ActiveManeuverId", activeManeuverId);
        tag.putInt("NextManeuverId", nextManeuverId);
        tag.putDouble("ActiveManeuverProgradeDeltaV", activeManeuverProgradeDeltaV);
        tag.putDouble("ActiveManeuverNormalDeltaV", activeManeuverNormalDeltaV);
        tag.putDouble("ActiveManeuverRadialDeltaV", activeManeuverRadialDeltaV);
        ListTag maneuverPlanTags = new ListTag();
        for (ManeuverNodeSnapshot plan : maneuverPlans) {
            CompoundTag entry = new CompoundTag();
            entry.putInt("Id", plan.id());
            entry.putInt("Node", plan.node());
            entry.putDouble("Prograde", plan.progradeDeltaV());
            entry.putDouble("Normal", plan.normalDeltaV());
            entry.putDouble("Radial", plan.radialDeltaV());
            entry.putBoolean("Queued", plan.queued());
            entry.putLong("BurnTick", plan.burnTick());
            maneuverPlanTags.add(entry);
        }
        tag.put("ManeuverPlans", maneuverPlanTags);
        tag.putBoolean("SolarSystemAnchored", solarSystemAnchored);
        tag.putBoolean("SolarVisualReady", solarVisualReady);
        tag.putBoolean("SolarSystemEpochValid", solarSystemEpochValid);
        tag.putLong("SolarSystemEpochGameTime", solarSystemEpochGameTime);
        tag.putDouble("SolarSystemOffsetX", solarSystemOffsetX);
        tag.putDouble("SolarSystemOffsetZ", solarSystemOffsetZ);
        tag.putBoolean("DescentTargetReady", descentTargetReady);
        tag.putString("DescentTargetBodyId", descentTargetBodyId);
        tag.putDouble("DescentStartX", descentStartX);
        tag.putDouble("DescentStartY", descentStartY);
        tag.putDouble("DescentStartZ", descentStartZ);
        tag.putDouble("DescentTargetX", descentTargetX);
        tag.putDouble("DescentTargetY", descentTargetY);
        tag.putDouble("DescentTargetZ", descentTargetZ);
        tag.putBoolean("TransferMotionReady", transferMotionReady);
        tag.putString("TransferTargetBodyId", transferTargetBodyId);
        tag.putDouble("TransferStartX", transferStartX);
        tag.putDouble("TransferStartY", transferStartY);
        tag.putDouble("TransferStartZ", transferStartZ);
        tag.putDouble("TransferEndX", transferEndX);
        tag.putDouble("TransferEndY", transferEndY);
        tag.putDouble("TransferEndZ", transferEndZ);
        tag.putDouble("TransferArcHeight", transferArcHeight);
        tag.putBoolean("LandingActionSelected", landingActionSelected);
        tag.putInt("SatelliteTelemetryTotal", satelliteTelemetryTotal);
        tag.putInt("EstimatedTransferTicks", estimatedTransferTicks);
        tag.putInt("EstimatedTransferFuelMb", estimatedTransferFuelMb);
        tag.putInt("ScienceVisitedBodies", scienceVisitedBodies);
        tag.putInt("ScienceDiscoveredLandmarks", scienceDiscoveredLandmarks);
        tag.putInt("ScienceAnalyzedLandmarks", scienceAnalyzedLandmarks);
        tag.putInt("ScienceTotalBodies", scienceTotalBodies);
        tag.putInt("ScienceTotalLandmarks", scienceTotalLandmarks);
        tag.putInt("SatelliteTelemetryLocal", satelliteTelemetryLocal);
        tag.putString("SatelliteTelemetryBody", satelliteTelemetryBody);
        for (int i = 0; i < satelliteTelemetryIds.length; i++) {
            tag.putString("SatelliteTelemetryId" + i, satelliteTelemetryIds[i]);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        powered = !tag.contains("ModulePowered") || tag.getBoolean("ModulePowered");
        displayPage = Math.floorMod(tag.getInt("DisplayPage"), 15);
        solarMapZoomLevel = CelestialSystem.clampSolarMapZoom(tag.getInt("SolarMapZoomLevel"));
        linkedComputerPos = tag.contains("LinkedComputerPos")
                ? BlockPos.of(tag.getLong("LinkedComputerPos")) : null;
        linkedPowerUnitPos = tag.contains("LinkedPowerUnitPos")
                ? BlockPos.of(tag.getLong("LinkedPowerUnitPos")) : null;
        linkedEngineControlPos = tag.contains("LinkedEngineControlPos")
                ? BlockPos.of(tag.getLong("LinkedEngineControlPos")) : null;
        linkedCapsulePos = tag.contains("LinkedCapsulePos")
                ? BlockPos.of(tag.getLong("LinkedCapsulePos")) : null;
        linkedLifeSupportPos = tag.contains("LinkedLifeSupportPos")
                ? BlockPos.of(tag.getLong("LinkedLifeSupportPos")) : null;
        networkPowered = tag.getBoolean("NetworkPowered");
        externalPowerAvailable = !tag.contains("ExternalPowerAvailable")
                || tag.getBoolean("ExternalPowerAvailable");
        engineControlState = new EngineControlSimulation.State(
                tag.getBoolean("EnginesArmed"),
                tag.contains("TargetThrottle") ? tag.getFloat("TargetThrottle") : 0.0F);
        engineCount = Math.max(0, tag.getInt("EngineCount"));
        activeEngineCount = Math.max(0, tag.getInt("ActiveEngineCount"));
        currentEngineThrust = Math.max(0.0D, tag.getDouble("CurrentEngineThrust"));
        maximumEngineThrust = Math.max(0.0D, tag.getDouble("MaximumEngineThrust"));
        engineThrustDirectionLocalX = tag.getDouble("EngineThrustDirectionLocalX");
        engineThrustDirectionLocalY = tag.getDouble("EngineThrustDirectionLocalY");
        engineThrustDirectionLocalZ = tag.getDouble("EngineThrustDirectionLocalZ");
        transferBurnActive = tag.getBoolean("TransferBurnActive");
        transferCaptureBurnPlanned = tag.getBoolean("TransferCaptureBurnPlanned");
        descentBurnPlanned = tag.getBoolean("DescentBurnPlanned");
        dockingPartnerSubLevelId = tag.hasUUID("DockingPartnerSubLevel")
                ? tag.getUUID("DockingPartnerSubLevel") : null;
        dockingPartnerComputerPos = tag.contains("DockingPartnerComputerPos")
                ? BlockPos.of(tag.getLong("DockingPartnerComputerPos")) : null;
        dockingTelemetryValid = false;
        dockingClosestApproachDistance = Double.POSITIVE_INFINITY;
        dockingTimeToClosestApproach = Double.POSITIVE_INFINITY;
        dockingConstraint = null;
        lastDockingTelemetryTick = Long.MIN_VALUE;
        transferBurnProgress = Math.max(0.0D, tag.getDouble("TransferBurnProgress"));
        transferBurnRequiredDeltaV = Math.max(0.0D, tag.getDouble("TransferBurnRequiredDeltaV"));
        transferBurnDirectionX = tag.getDouble("TransferBurnDirectionX");
        transferBurnDirectionY = tag.getDouble("TransferBurnDirectionY");
        transferBurnDirectionZ = tag.getDouble("TransferBurnDirectionZ");
        transferBurnAlignment = tag.getDouble("TransferBurnAlignment");
        if (!Double.isFinite(engineThrustDirectionLocalX)) engineThrustDirectionLocalX = 0.0D;
        if (!Double.isFinite(engineThrustDirectionLocalY)) engineThrustDirectionLocalY = 0.0D;
        if (!Double.isFinite(engineThrustDirectionLocalZ)) engineThrustDirectionLocalZ = 0.0D;
        if (!Double.isFinite(transferBurnDirectionX)) transferBurnDirectionX = 0.0D;
        if (!Double.isFinite(transferBurnDirectionY)) transferBurnDirectionY = 0.0D;
        if (!Double.isFinite(transferBurnDirectionZ)) transferBurnDirectionZ = 0.0D;
        if (!Double.isFinite(transferBurnAlignment)) transferBurnAlignment = 0.0D;
        engineFuelAmountMb = Math.max(0, tag.getInt("EngineFuelAmountMb"));
        engineFuelCapacityMb = Math.max(0, tag.getInt("EngineFuelCapacityMb"));
        engineControlWasLinked = tag.getBoolean("EngineControlWasLinked");
        engineScanTicks = 0;
        lastEngineScanGameTime = Long.MIN_VALUE;
        powerState = new PowerStorageSimulation.State(
                tag.contains("PowerCellCharge") ? tag.getDouble("PowerCellCharge")
                        : PowerStorageSimulation.CAPACITY,
                !tag.contains("PowerCellOutput") || tag.getBoolean("PowerCellOutput"));
        lastPowerDisplayPercent = (int) Math.floor(powerState.percentage());
        lifeSupportState = new LifeSupportSimulation.State(
                tag.contains("LifeSupportOxygen") ? tag.getDouble("LifeSupportOxygen") : 100.0D,
                tag.contains("LifeSupportPressure") ? tag.getDouble("LifeSupportPressure") : 100.0D,
                tag.getInt("LifeSupportCrew"), isPowered(), tag.getBoolean("LifeSupportVentOpen"));
        lastLifeSupportOxygen = (int) Math.floor(lifeSupportState.oxygen());
        lastLifeSupportPressure = (int) Math.round(lifeSupportState.pressure());
        lastLifeSupportCrew = lifeSupportState.crew();
        lastLifeSupportAlert = lifeSupportState.alertLevel();
        telemetryLinked = tag.getBoolean("ComputerTelemetryLinked");
        OrbitalFlightSimulation.Phase loadedPhase;
        try {
            loadedPhase = tag.contains("FlightPhase")
                    ? OrbitalFlightSimulation.Phase.valueOf(tag.getString("FlightPhase"))
                    : OrbitalFlightSimulation.Phase.SURFACE;
        } catch (IllegalArgumentException ignored) {
            loadedPhase = OrbitalFlightSimulation.Phase.SURFACE;
        }
        String loadedCurrentBody = tag.contains("FlightCurrentBody")
                ? tag.getString("FlightCurrentBody") : "terra";
        String loadedTargetBody = tag.contains("FlightTargetBody")
                ? tag.getString("FlightTargetBody")
                : tag.contains("TargetBodyId") ? tag.getString("TargetBodyId") : loadedCurrentBody;
        flightState = new OrbitalFlightSimulation.State(
                loadedPhase,
                loadedCurrentBody,
                loadedTargetBody,
                tag.getDouble("FlightAscentStartAltitude"),
                tag.getInt("FlightTransferTicksTotal"),
                tag.getInt("FlightTransferTicksRemaining"),
                tag.getInt("FlightDescentTicksTotal"),
                tag.getInt("FlightDescentTicksRemaining"),
                tag.getString("FlightMessage"));
        solarSystemAnchored = tag.getBoolean("SolarSystemAnchored");
        solarVisualReady = tag.getBoolean("SolarVisualReady");
        solarSystemEpochValid = tag.getBoolean("SolarSystemEpochValid");
        solarSystemEpochGameTime = tag.getLong("SolarSystemEpochGameTime");
        solarSystemOffsetX = tag.getDouble("SolarSystemOffsetX");
        solarSystemOffsetZ = tag.getDouble("SolarSystemOffsetZ");
        maneuverProgradeDeltaV = clampManeuverDeltaV(tag.getDouble("ManeuverProgradeDeltaV"));
        maneuverNormalDeltaV = clampManeuverDeltaV(tag.getDouble("ManeuverNormalDeltaV"));
        maneuverRadialDeltaV = clampManeuverDeltaV(tag.getDouble("ManeuverRadialDeltaV"));
        maneuverNode = Math.floorMod(tag.getInt("ManeuverNode"), 2);
        manualManeuverPlanned = tag.getBoolean("ManualManeuverPlanned");
        manualManeuverBurnActive = tag.getBoolean("ManualManeuverBurnActive");
        manualManeuverBurnTick = tag.contains("ManualManeuverBurnTick")
                ? tag.getLong("ManualManeuverBurnTick") : Long.MIN_VALUE;
        maneuverPlans.clear();
        ListTag maneuverPlanTags = tag.getList("ManeuverPlans", Tag.TAG_COMPOUND);
        int maximumId = 0;
        for (int i = 0; i < Math.min(MAX_MANEUVER_PLANS, maneuverPlanTags.size()); i++) {
            CompoundTag entry = maneuverPlanTags.getCompound(i);
            int id = Math.max(1, entry.getInt("Id"));
            ManeuverNodeSnapshot plan = new ManeuverNodeSnapshot(id,
                    entry.getInt("Node"),
                    clampManeuverDeltaV(entry.getDouble("Prograde")),
                    clampManeuverDeltaV(entry.getDouble("Normal")),
                    clampManeuverDeltaV(entry.getDouble("Radial")),
                    entry.getBoolean("Queued"),
                    entry.contains("BurnTick") ? entry.getLong("BurnTick") : Long.MIN_VALUE);
            maneuverPlans.add(plan);
            maximumId = Math.max(maximumId, id);
        }
        selectedManeuverId = tag.contains("SelectedManeuverId")
                ? tag.getInt("SelectedManeuverId") : (maneuverPlans.isEmpty() ? -1 : maneuverPlans.get(0).id());
        activeManeuverId = tag.contains("ActiveManeuverId") ? tag.getInt("ActiveManeuverId") : -1;
        nextManeuverId = Math.max(Math.max(1, tag.getInt("NextManeuverId")), maximumId + 1);
        activeManeuverProgradeDeltaV = clampManeuverDeltaV(tag.getDouble("ActiveManeuverProgradeDeltaV"));
        activeManeuverNormalDeltaV = clampManeuverDeltaV(tag.getDouble("ActiveManeuverNormalDeltaV"));
        activeManeuverRadialDeltaV = clampManeuverDeltaV(tag.getDouble("ActiveManeuverRadialDeltaV"));
        if (maneuverPlans.isEmpty() && manualManeuverPlanned) {
            int legacyId = nextManeuverId++;
            maneuverPlans.add(new ManeuverNodeSnapshot(legacyId, maneuverNode,
                    maneuverProgradeDeltaV, maneuverNormalDeltaV, maneuverRadialDeltaV,
                    true, manualManeuverBurnTick));
            selectedManeuverId = legacyId;
            activeManeuverId = legacyId;
            activeManeuverProgradeDeltaV = maneuverProgradeDeltaV;
            activeManeuverNormalDeltaV = maneuverNormalDeltaV;
            activeManeuverRadialDeltaV = maneuverRadialDeltaV;
        }
        if (indexOfManeuverPlan(activeManeuverId) < 0) activeManeuverId = -1;
        if (indexOfManeuverPlan(selectedManeuverId) < 0) selectedManeuverId = -1;
        descentTargetReady = tag.getBoolean("DescentTargetReady");
        descentTargetBodyId = tag.getString("DescentTargetBodyId");
        descentStartX = tag.getDouble("DescentStartX");
        descentStartY = tag.getDouble("DescentStartY");
        descentStartZ = tag.getDouble("DescentStartZ");
        descentTargetX = tag.getDouble("DescentTargetX");
        descentTargetY = tag.getDouble("DescentTargetY");
        descentTargetZ = tag.getDouble("DescentTargetZ");
        transferMotionReady = tag.getBoolean("TransferMotionReady");
        transferTargetBodyId = tag.getString("TransferTargetBodyId");
        transferStartX = tag.getDouble("TransferStartX");
        transferStartY = tag.getDouble("TransferStartY");
        transferStartZ = tag.getDouble("TransferStartZ");
        transferEndX = tag.getDouble("TransferEndX");
        transferEndY = tag.getDouble("TransferEndY");
        transferEndZ = tag.getDouble("TransferEndZ");
        transferArcHeight = tag.contains("TransferArcHeight")
                ? Math.max(0.0D, Math.min(48.0D, tag.getDouble("TransferArcHeight"))) : 48.0D;
        landingActionSelected = tag.getBoolean("LandingActionSelected");
        satelliteTelemetryTotal = Math.max(0, tag.getInt("SatelliteTelemetryTotal"));
        estimatedTransferTicks = Math.max(0, tag.getInt("EstimatedTransferTicks"));
        estimatedTransferFuelMb = Math.max(0, tag.getInt("EstimatedTransferFuelMb"));
        scienceVisitedBodies = Math.max(0, tag.getInt("ScienceVisitedBodies"));
        scienceDiscoveredLandmarks = Math.max(0, tag.getInt("ScienceDiscoveredLandmarks"));
        scienceAnalyzedLandmarks = Math.max(0, tag.getInt("ScienceAnalyzedLandmarks"));
        scienceTotalBodies = Math.max(0, tag.getInt("ScienceTotalBodies"));
        scienceTotalLandmarks = Math.max(0, tag.getInt("ScienceTotalLandmarks"));
        satelliteTelemetryLocal = Math.max(0, tag.getInt("SatelliteTelemetryLocal"));
        satelliteTelemetryBody = tag.contains("SatelliteTelemetryBody")
                ? tag.getString("SatelliteTelemetryBody") : "terra";
        satelliteTelemetryIds = new String[]{
                tag.getString("SatelliteTelemetryId0"),
                tag.getString("SatelliteTelemetryId1"),
                tag.getString("SatelliteTelemetryId2"),
                tag.getString("SatelliteTelemetryId3")
        };
        lastSatelliteTelemetryTick = Long.MIN_VALUE;
        altitude = tag.getDouble("ComputerAltitude");
        worldX = tag.getDouble("ComputerWorldX");
        worldZ = tag.getDouble("ComputerWorldZ");
        horizontalSpeed = tag.getDouble("ComputerHorizontalSpeed");
        verticalSpeed = tag.getDouble("ComputerVerticalSpeed");
        totalSpeed = tag.getDouble("ComputerTotalSpeed");
        pitch = tag.getDouble("ComputerPitch");
        yaw = tag.getDouble("ComputerYaw");
        roll = tag.getDouble("ComputerRoll");
        angularSpeed = tag.getDouble("ComputerAngularSpeed");
        groundTrack = tag.getDouble("ComputerGroundTrack");
        groundTrackValid = tag.getBoolean("ComputerGroundTrackValid");
        craftOrbitTelemetryValid = tag.getBoolean("CraftOrbitTelemetryValid");
        craftOrbitBound = tag.getBoolean("CraftOrbitBound");
        craftOrbitPeriapsis = Math.max(0.0D, tag.getDouble("CraftOrbitPeriapsis"));
        craftOrbitApoapsis = Math.max(0.0D, tag.getDouble("CraftOrbitApoapsis"));
        craftOrbitEccentricity = Math.max(0.0D, tag.getDouble("CraftOrbitEccentricity"));
        craftOrbitPeriodSeconds = Math.max(0.0D, tag.getDouble("CraftOrbitPeriodSeconds"));
        craftOrbitRadialVelocity = tag.getDouble("CraftOrbitRadialVelocity");
        if (!Double.isFinite(craftOrbitRadialVelocity)) craftOrbitRadialVelocity = 0.0D;
        craftOrbitInclinationDegrees = Double.isFinite(tag.getDouble("CraftOrbitInclinationDegrees"))
                ? Math.max(0.0D, Math.min(180.0D, tag.getDouble("CraftOrbitInclinationDegrees"))) : 0.0D;
        craftOrbitAscendingNodeLongitudeDegrees = Double.isFinite(tag.getDouble("CraftOrbitAscendingNodeLongitudeDegrees"))
                ? normalise(tag.getDouble("CraftOrbitAscendingNodeLongitudeDegrees")) : 0.0D;
        craftOrbitArgumentOfPeriapsisDegrees = Double.isFinite(tag.getDouble("CraftOrbitArgumentOfPeriapsisDegrees"))
                ? normalise(tag.getDouble("CraftOrbitArgumentOfPeriapsisDegrees")) : 0.0D;
        craftOrbitTrueAnomalyDegrees = Double.isFinite(tag.getDouble("CraftOrbitTrueAnomalyDegrees"))
                ? normalise(tag.getDouble("CraftOrbitTrueAnomalyDegrees")) : 0.0D;
        atmosphericHeatingState = new AtmosphericHeatingSimulation.State(
                tag.contains("AtmosphericHullTemperatureC")
                        ? tag.getDouble("AtmosphericHullTemperatureC") : 20.0D,
                tag.contains("AtmosphericPeakHullTemperatureC")
                        ? tag.getDouble("AtmosphericPeakHullTemperatureC") : 20.0D,
                tag.getDouble("AtmosphericNetHeatingRateCps"));
        lastAtmosphericHeatSyncTick = Long.MIN_VALUE;
        currentAtmosphericDensityRatio = Math.max(0.0D, Math.min(1_000.0D, tag.getDouble("AtmosphericDensityRatio")));
        currentAtmosphericAltitude = Double.isFinite(tag.getDouble("AtmosphericAltitude"))
                ? Math.max(0.0D, tag.getDouble("AtmosphericAltitude")) : 0.0D;
        supersonicActive = tag.getBoolean("SupersonicActive");
        lastSonicBoomTick = tag.contains("LastSonicBoomTick")
                ? tag.getLong("LastSonicBoomTick") : Long.MIN_VALUE;
        lastShieldedHullBlocks = Math.max(0, tag.getInt("ThermalShieldedHullBlocks"));
        lastExposedHullBlocks = Math.max(0, tag.getInt("ThermalExposedHullBlocks"));
        lastDeployedParachutes = Math.max(0, tag.getInt("DeployedParachuteCount"));
        totalShieldTilesFailed = Math.max(0, tag.getInt("TotalShieldTilesFailed"));
        shieldWearSeconds.clear();
        net.minecraft.nbt.ListTag shieldWearList = tag.getList("ShieldTileWear", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(shieldWearList.size(), 2_048); i++) {
            CompoundTag entry = shieldWearList.getCompound(i);
            double seconds = entry.getDouble("Seconds");
            if (Double.isFinite(seconds) && seconds > 0.0D)
                shieldWearSeconds.put(entry.getLong("Pos"),
                        Math.min(ThermalProtectionSimulation.SHIELD_FAILURE_EXPOSURE, seconds));
        }
        hullExposureSeconds.clear();
        net.minecraft.nbt.ListTag exposureList = tag.getList("HullHeatExposure", net.minecraft.nbt.Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(exposureList.size(), 2_048); i++) {
            CompoundTag entry = exposureList.getCompound(i);
            double seconds = entry.getDouble("Seconds");
            if (Double.isFinite(seconds) && seconds > 0.0D)
                hullExposureSeconds.put(entry.getLong("Pos"),
                        Math.min(ThermalProtectionSimulation.HULL_FAILURE_EXPOSURE, seconds));
        }
        lastHullDamageScanTick = Long.MIN_VALUE;
        lastAtmosphericEffectsTick = Long.MIN_VALUE;
        physicsTicks = 0;
        lastPhysicsTick = Long.MIN_VALUE;
        lastFlightTick = Long.MIN_VALUE;
        flightSyncTicks = 0;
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
