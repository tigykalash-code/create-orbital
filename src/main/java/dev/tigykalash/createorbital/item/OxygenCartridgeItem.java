package dev.tigykalash.createorbital.item;

import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import dev.tigykalash.createorbital.registry.OrbitalBlocks;
import dev.tigykalash.createorbital.item.SpaceSuitHelmetItem;
import net.minecraft.world.level.Level;

/** Consumable gameplay oxygen cartridge for the standalone life-support unit. */
public final class OxygenCartridgeItem extends Item {
    public static final double REFILL_AMOUNT = 50.0D;

    public OxygenCartridgeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack cartridge = player.getItemInHand(hand);
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!helmet.is(OrbitalBlocks.SPACE_SUIT_HELMET.get())) {
            for (ItemStack candidate : player.getInventory().items) {
                if (candidate.is(OrbitalBlocks.SPACE_SUIT_HELMET.get())) {
                    helmet = candidate;
                    break;
                }
            }
        }
        if (!helmet.is(OrbitalBlocks.SPACE_SUIT_HELMET.get())) {
            return InteractionResultHolder.pass(cartridge);
        }
        if (level.isClientSide) return InteractionResultHolder.success(cartridge);

        int currentDamage = helmet.getDamageValue();
        int maxDamage = helmet.getMaxDamage();
        int refill = Math.max(1, maxDamage / 2);
        int newDamage = Math.max(0, currentDamage - refill);
        if (newDamage == currentDamage) {
            player.displayClientMessage(Component.literal("Запас кислорода скафандра уже полон."), true);
            return InteractionResultHolder.fail(cartridge);
        }
        helmet.setDamageValue(newDamage);
        if (!player.getAbilities().instabuild) cartridge.shrink(1);
        player.displayClientMessage(Component.literal(
                "Кислород скафандра пополнен. Резерв: "
                        + SpaceSuitHelmetItem.getOxygenPercent(helmet) + "%."), true);
        return InteractionResultHolder.sidedSuccess(cartridge, level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;

        if (!(level.getBlockEntity(context.getClickedPos())
                instanceof AvionicsModuleBlockEntity module) || !module.isLifeSupportModule()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;

        if (!module.refillOxygen(REFILL_AMOUNT)) {
            player.displayClientMessage(Component.literal(
                    "Кислородный резерв уже полон или модуль недоступен."), true);
            return InteractionResult.FAIL;
        }

        if (!player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        player.displayClientMessage(Component.literal(
                "Картридж подключён. Запас кислорода пополнен на 50%."), true);
        return InteractionResult.CONSUME;
    }
}
