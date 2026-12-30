package dev.bellfounders.block;

import dev.bellfounders.core.Tone;
import dev.bellfounders.data.ForkData;
import dev.bellfounders.fx.Fx;
import dev.bellfounders.registry.ModContent;
import dev.bellfounders.registry.ModEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Камертон в основной руке: язычок во второй — вставить, пустая вторая — вынуть. */
public class ResonanceStandBlock extends Block {
	public ResonanceStandBlock(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hit) {
		if (!stack.is(ModContent.RESONATOR) || hand != InteractionHand.MAIN_HAND) {
			return super.useItemOn(stack, state, level, pos, player, hand, hit);
		}
		if (!(player instanceof ServerPlayer server)) return InteractionResult.SUCCESS;

		ForkData data = stack.get(ModContent.FORK);
		List<Tone> tones = new ArrayList<>(data == null ? List.of() : data.tones());
		ItemStack off = player.getOffhandItem();
		Tone offered = ModContent.REEDS.entrySet().stream()
				.filter(e -> off.is(e.getValue())).map(Map.Entry::getKey).findFirst().orElse(null);
		Tone ejected = null;

		if (offered != null) {
			if (tones.contains(offered)) return say(server, "duplicate");
			if (tones.size() >= 2) ejected = tones.remove(0);
			tones.add(0, offered);
			if (!player.hasInfiniteMaterials()) off.shrink(1);
			ModEvents.onSocketed(server);
		} else if (off.isEmpty() && !tones.isEmpty()) {
			ejected = tones.remove(0);
		} else {
			return say(server, "hint");
		}

		ModContent.setTones(stack, new ForkData(tones));
		if (ejected != null && !player.hasInfiniteMaterials()) {
			player.getInventory().placeItemBackInInventory(new ItemStack(ModContent.REEDS.get(ejected)), Prediction.SERVER_ONLY);
		}
		Vec3 top = Vec3.atCenterOf(pos).add(0, 0.7, 0);
		Fx.ring(server.level(), ParticleTypes.ENCHANTED_HIT, top, new Vec3(0, 1, 0), 0.3, 0.25, 20, 0);
		Fx.sound(server.level(), top, "block.bell.resonate", 0.6F, 1.4F);
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult say(ServerPlayer player, String key) {
		player.sendOverlayMessage(Component.translatable("message.bellfounders." + key));
		return InteractionResult.SUCCESS;
	}
}
