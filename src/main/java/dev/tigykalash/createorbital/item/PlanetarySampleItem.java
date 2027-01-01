package dev.tigykalash.createorbital.item;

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

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag
    ) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.literal("Материальный образец, полученный планетарным сканером."));
        tooltipComponents.add(Component.literal("Название хранит небесное тело и исследованный объект."));
    }
}
