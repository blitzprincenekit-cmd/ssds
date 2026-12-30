package dev.bellfounders.item;

import dev.bellfounders.data.ForkData;
import dev.bellfounders.registry.ModContent;
import dev.bellfounders.wave.Shooter;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

public class ResonatorItem extends Item {
	private static final int HOLD = 72000;

	public ResonatorItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ForkData data = player.getItemInHand(hand).get(ModContent.FORK);
		if (data == null || data.tones().isEmpty()) {
			if (player instanceof ServerPlayer server) {
				server.sendOverlayMessage(Component.translatable("message.bellfounders.silent"));
			}
			return InteractionResult.FAIL;
		}
		player.startUsingItem(hand);
		return InteractionResult.CONSUME;
	}

	@Override
	public int getUseDuration(ItemStack stack, LivingEntity entity) {
		return HOLD;
	}

	@Override
	public ItemUseAnimation getUseAnimation(ItemStack stack) {
		return ItemUseAnimation.BOW;
	}

	/** Вызывается только у того, кто прямо сейчас заряжает камертон. */
	@Override
	public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
		if (entity instanceof ServerPlayer player) Shooter.charging(player, stack, HOLD - remaining);
	}

	@Override
	public boolean releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
		return entity instanceof ServerPlayer player && Shooter.release(player, stack, HOLD - timeLeft);
	}
}
