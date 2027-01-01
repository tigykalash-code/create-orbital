package dev.tigykalash.createorbital.item;

import dev.tigykalash.createorbital.space.CelestialEnvironmentSimulation;
import dev.tigykalash.createorbital.space.CelestialSystem;
import dev.tigykalash.createorbital.space.PlanetSurfaceLocator;
import dev.tigykalash.createorbital.space.PlanetaryResearchSavedData;
import dev.tigykalash.createorbital.space.PlanetaryResearchSimulation;
import dev.tigykalash.createorbital.space.PlanetarySurfaceFeatureSimulation;
import dev.tigykalash.createorbital.space.PlanetVisualScale;
import dev.tigykalash.createorbital.space.PlanetSurfaceGenerator;
import dev.tigykalash.createorbital.space.SolarSystemSavedData;
import dev.tigykalash.createorbital.space.OrbitalSatelliteSavedData;
import dev.tigykalash.createorbital.space.SatelliteDeploymentSimulation;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Locale;

/** Handheld tool that permanently records landing-site survey data. */
public final class PlanetarySurveyScannerItem extends Item {
    public PlanetarySurveyScannerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(level instanceof ServerLevel serverLevel) || !level.dimension().equals(Level.OVERWORLD)) {
            player.displayClientMessage(Component.literal(
                    "Сканер поверхности работает в основной карте Солнечной системы."), true);
            return InteractionResultHolder.fail(stack);
        }

        long gameTime = level.getGameTime();
        PlanetSurfaceLocator.SurfaceLocation location = SolarSystemSavedData.get(serverLevel)
                .locateSurface(player.getX(), player.getY(), player.getZ(), gameTime, 12.5D).orElse(null);
        if (location == null) {
            player.displayClientMessage(Component.literal(
                    "Нет поверхности для исследования. Подойди к посадочной площадке планеты или спутника."), true);
            return InteractionResultHolder.fail(stack);
        }

        CelestialSystem.Body body = CelestialSystem.findBody(location.bodyId()).orElse(null);
        if (body == null) return InteractionResultHolder.fail(stack);
        CelestialEnvironmentSimulation.Conditions conditions =
                CelestialEnvironmentSimulation.conditionsAt(body.id(), location.altitude());
        PlanetaryResearchSavedData research = PlanetaryResearchSavedData.get(serverLevel);
        String surveyor = player.getGameProfile().getName();
        boolean firstSurvey = research.recordSurvey(body.id(), surveyor);
        int radius = PlanetVisualScale.radiusFor(body.id(), body.physicalRadius());
        int localSatelliteCount = OrbitalSatelliteSavedData.get(serverLevel).forBody(body.id()).size();
        double surveyRange = SatelliteDeploymentSimulation.surveyRangeForRelayCount(localSatelliteCount);
        PlanetarySurfaceFeatureSimulation.LandmarkSite landmark =
                PlanetarySurfaceFeatureSimulation.nearestLandmark(
                        body.id(), location.centerX(), PlanetSurfaceGenerator.PLANET_CENTER_Y,
                        location.centerZ(), radius,
                        player.getX(), player.getY(), player.getZ(), surveyRange).orElse(null);
        boolean newLandmark = landmark != null
                && research.recordLandmark(body.id(), landmark.landmark().id(), surveyor);

        boolean sampleAwarded = false;
        if (newLandmark) {
            ItemStack sample = new ItemStack(OrbitalBlocks.PLANETARY_SAMPLE.get());
            sample.set(DataComponents.CUSTOM_NAME, Component.literal(
                    "Образец: " + body.nameRu() + " — " + landmark.landmark().nameRu()));
            CompoundTag sampleData = new CompoundTag();
            sampleData.putString("OrbitalBodyId", body.id());
            sampleData.putString("OrbitalLandmarkId", landmark.landmark().id());
            sampleData.putLong("OrbitalDiscoveryTime", gameTime);
            sample.set(DataComponents.CUSTOM_DATA, CustomData.of(sampleData));
            if (!player.addItem(sample)) player.drop(sample, false);
            sampleAwarded = true;
        }

        String result = firstSurvey ? "НОВОЕ ИССЛЕДОВАНИЕ" : "ДАННЫЕ УЖЕ В ЖУРНАЛЕ";
        String landmarkReport = landmark == null ? "ОБЪЕКТ РЯДОМ: НЕТ"
                : (newLandmark ? "НАЙДЕН ОБЪЕКТ: " : "ОБЪЕКТ УЖЕ ИЗУЧЕН: ")
                        + landmark.landmark().nameRu()
                        + (sampleAwarded ? " / ОБРАЗЕЦ +1" : "");
        player.displayClientMessage(Component.literal(
                result + ": " + body.nameRu()
                        + " | g " + String.format(Locale.ROOT, "%.2f", conditions.gravityG())
                        + " | " + String.format(Locale.ROOT, "%.1f°C", conditions.temperatureC())
                        + " | " + String.format(Locale.ROOT, "%.2f kPa", conditions.pressureKpa())
                        + " | " + conditions.atmosphere()
                        + " | " + (localSatelliteCount > 0
                                ? "SAT RELAY x" + localSatelliteCount + " / " + (int) surveyRange + "m"
                                : "DIRECT SCAN / 16m")
                        + " | " + landmarkReport
                        + " | Тела " + research.surveyedCount() + "/"
                        + PlanetaryResearchSimulation.surveyableBodyCount()
                        + " | Объекты " + research.landmarkSurveyCount()), false);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }
}
