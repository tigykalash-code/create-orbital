package dev.tigykalash.createorbital.item;

import dev.tigykalash.createorbital.space.CelestialSystem;
import dev.tigykalash.createorbital.space.PlanetarySurfaceFeatureSimulation;
import dev.tigykalash.createorbital.space.PlanetVisualScale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Stackable record of a first-time planetary landmark discovery. */
public final class PlanetarySampleItem extends Item {
    public PlanetarySampleItem(Properties properties) {
        super(properties);
    }

    public static String getBodyId(ItemStack stack) {
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString("OrbitalBodyId");
    }

    public static String getLandmarkId(ItemStack stack) {
        var data = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getString("OrbitalLandmarkId");
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag
    ) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.literal("Материальный образец, полученный планетарным сканером."));
        String bodyId = getBodyId(stack);
        String landmarkId = getLandmarkId(stack);
        if (!bodyId.isBlank()) {
            String bodyName = CelestialSystem.findBody(bodyId)
                    .map(CelestialSystem.Body::nameRu).orElse(bodyId);
            tooltipComponents.add(Component.literal("Небесное тело: " + bodyName));
        }
        if (!bodyId.isBlank() && !landmarkId.isBlank()) {
            int radius = CelestialSystem.findBody(bodyId)
                    .map(body -> PlanetVisualScale.radiusFor(body.id(), body.physicalRadius())).orElse(0);
            String landmarkName = PlanetarySurfaceFeatureSimulation
                    .findLandmark(bodyId, landmarkId, radius)
                    .map(PlanetarySurfaceFeatureSimulation.Landmark::nameRu).orElse(landmarkId);
            tooltipComponents.add(Component.literal("Объект: " + landmarkName));
            tooltipComponents.add(Component.literal("ID: " + bodyId + "/" + landmarkId));
        }
    }
}
