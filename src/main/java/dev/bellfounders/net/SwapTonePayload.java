package dev.bellfounders.net;

import dev.bellfounders.Bellfounders;
import dev.bellfounders.data.ForkData;
import dev.bellfounders.fx.Fx;
import dev.bellfounders.registry.ModContent;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Клавиша меняет местами основной тон и обертон. */
public record SwapTonePayload() implements CustomPacketPayload {
	public static final SwapTonePayload INSTANCE = new SwapTonePayload();
	public static final Type<SwapTonePayload> TYPE = new Type<>(Bellfounders.id("swap_tone"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SwapTonePayload> CODEC = StreamCodec.unit(INSTANCE);

	@Override
	public Type<SwapTonePayload> type() { return TYPE; }

	public static void register() {
		PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) -> swap(context.player()));
	}

	private static void swap(ServerPlayer player) {
		ItemStack stack = player.getMainHandItem();
		ForkData data = stack.get(ModContent.FORK);
		if (data == null || data.tones().size() < 2) return;
		ForkData next = data.swapped();
		ModContent.setTones(stack, next);
		player.sendOverlayMessage(Component.translatable("tooltip.bellfounders.primary",
				Component.translatable("tone.bellfounders." + next.tones().get(0).id())));
		Fx.sound(player.level(), player.position(), "block.note_block.hat", 0.8F, 1.5F);
	}
}
