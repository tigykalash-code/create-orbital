package dev.tigykalash.createorbital.item;

import dev.tigykalash.createorbital.block.entity.AvionicsModuleBlockEntity;
import dev.tigykalash.createorbital.space.OrbitalFlightCommands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Deploys one persistent orbital satellite from an active spacecraft. */
public final class SatelliteDeploymentKitItem extends Item {
    public SatelliteDeploymentKitItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.fail(stack);
        }

        AvionicsModuleBlockEntity computer = OrbitalFlightCommands.findComputer(serverPlayer);
        if (computer == null) {
            player.displayClientMessage(Component.literal(
                    "Не найден бортовой компьютер корабля в радиусе 24 блоков."), true);
            return InteractionResultHolder.fail(stack);
        }
        if (!computer.deploySatellite(player)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResultHolder.sidedSuccess(stack, false);
    }
}
