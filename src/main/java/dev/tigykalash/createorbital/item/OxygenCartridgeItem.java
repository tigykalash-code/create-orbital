package dev.tigykalash.createorbital.item;

import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Consumable gameplay oxygen cartridge for the standalone life-support unit. */
public final class OxygenCartridgeItem extends Item {
    public static final double REFILL_AMOUNT = 50.0D;

    public OxygenCartridgeItem(Properties properties) {
        super(properties);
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
