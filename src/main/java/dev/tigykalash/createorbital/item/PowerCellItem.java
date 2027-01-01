package dev.tigykalash.createorbital.item;

import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Consumable energy cartridge for the modular power-cell block. */
public final class PowerCellItem extends Item {
    public static final double REFILL_AMOUNT = 500.0D;

    public PowerCellItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;
        if (!(level.getBlockEntity(context.getClickedPos())
                instanceof AvionicsModuleBlockEntity module) || !module.isPowerModule()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) return InteractionResult.SUCCESS;

        if (!module.refillPower(REFILL_AMOUNT)) {
            player.displayClientMessage(Component.literal(
                    "Аккумулятор уже заряжен или недоступен."), true);
            return InteractionResult.FAIL;
        }
        if (!player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        player.displayClientMessage(Component.literal(
                "Энергоячейка подключена. Заряд пополнен на 50%."), true);
        return InteractionResult.CONSUME;
    }
}
