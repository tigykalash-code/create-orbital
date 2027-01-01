package dev.tigykalash.createorbital.item;

import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import dev.tigykalash.createorbital.space.CelestialSystem;
import dev.tigykalash.createorbital.space.PlanetaryAnalysisSimulation;
import dev.tigykalash.createorbital.space.PlanetaryResearchSavedData;
import dev.tigykalash.createorbital.space.PlanetarySurfaceFeatureSimulation;
import dev.tigykalash.createorbital.space.PlanetVisualScale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Portable laboratory tool that analyzes one discovered planetary sample. */
public final class PlanetarySampleAnalyzerItem extends Item {
    public PlanetarySampleAnalyzerItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack analyzer = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(analyzer);
        if (!(level instanceof ServerLevel serverLevel) || !level.dimension().equals(Level.OVERWORLD)) {
            player.displayClientMessage(Component.literal(
                    "Планетарный анализатор работает в основной карте Солнечной системы."), true);
            return InteractionResultHolder.fail(analyzer);
        }

        ItemStack sample = findSample(player);
        if (sample.isEmpty()) {
            player.displayClientMessage(Component.literal("В инвентаре нет планетарного образца для анализа."), true);
            return InteractionResultHolder.fail(analyzer);
        }

        String bodyId = PlanetarySampleItem.getBodyId(sample);
        String landmarkId = PlanetarySampleItem.getLandmarkId(sample);
        if (!PlanetaryAnalysisSimulation.isValidSample(bodyId, landmarkId)) {
            player.displayClientMessage(Component.literal(
                    "Образец не содержит действительных данных небесного тела и объекта."), true);
            return InteractionResultHolder.fail(analyzer);
        }

        PlanetaryResearchSavedData research = PlanetaryResearchSavedData.get(serverLevel);
        if (!research.isLandmarkSurveyed(bodyId, landmarkId)) {
            player.displayClientMessage(Component.literal(
                    "Этот объект ещё не зарегистрирован в журнале исследований."), true);
            return InteractionResultHolder.fail(analyzer);
        }
        if (research.isLandmarkAnalyzed(bodyId, landmarkId)) {
            player.displayClientMessage(Component.literal(
                    "Этот образец уже изучен. Повторный анализ не требуется."), true);
            return InteractionResultHolder.fail(analyzer);
        }
        if (!research.recordAnalysis(bodyId, landmarkId, player.getGameProfile().getName())) {
            player.displayClientMessage(Component.literal("Не удалось зарегистрировать результат анализа."), true);
            return InteractionResultHolder.fail(analyzer);
        }

        CelestialSystem.Body body = CelestialSystem.findBody(bodyId).orElseThrow();
        int radius = PlanetVisualScale.radiusFor(bodyId, body.physicalRadius());
        String landmarkName = PlanetarySurfaceFeatureSimulation.findLandmark(bodyId, landmarkId, radius)
                .map(PlanetarySurfaceFeatureSimulation.Landmark::nameRu).orElse(landmarkId);

        sample.shrink(1);
        player.displayClientMessage(Component.literal(
                "АНАЛИЗ ЗАВЕРШЁН: " + body.nameRu() + " — " + landmarkName
                        + ". Изучено образцов: " + research.analysisCount()), false);
        return InteractionResultHolder.sidedSuccess(analyzer, false);
    }

    private static ItemStack findSample(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (!stack.isEmpty() && stack.is(OrbitalBlocks.PLANETARY_SAMPLE.get())) return stack;
        }
        return ItemStack.EMPTY;
    }
}
