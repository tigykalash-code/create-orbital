package dev.tigykalash.createorbital.item;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** EVA helmet; its durability bar represents the suit's remaining oxygen reserve. */
public final class SpaceSuitHelmetItem extends ArmorItem {
    public SpaceSuitHelmetItem(Holder<ArmorMaterial> material) {
        super(material, Type.HELMET,
                new Properties().durability(Type.HELMET.getDurability(50)));
    }

    public static int getOxygenPercent(ItemStack stack) {
        if (stack.isEmpty() || stack.getMaxDamage() <= 0) return 0;
        int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
        return (int) Math.floor(remaining * 100.0D / stack.getMaxDamage());
    }

    public static boolean hasOxygen(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && stack.getMaxDamage() > 0
                && stack.getDamageValue() < stack.getMaxDamage() - 1;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            List<Component> tooltipComponents,
            TooltipFlag tooltipFlag
    ) {
        super.appendHoverText(stack, context, tooltipComponents, tooltipFlag);
        tooltipComponents.add(Component.literal("Кислородный резерв: " + getOxygenPercent(stack) + "%"));
        tooltipComponents.add(Component.literal("Расходуется во время выхода на поверхность"));
    }
}
