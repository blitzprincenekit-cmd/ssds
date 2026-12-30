package dev.bellfounders.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.bellfounders.Bellfounders;
import dev.bellfounders.net.ImpulsePayload;
import dev.bellfounders.net.SwapTonePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

public class BellfoundersClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(Bellfounders.id("main"));
		KeyMapping swap = KeyMappingHelper.registerKeyMapping(
				new KeyMapping("key.bellfounders.swap", InputConstants.Type.KEYBOARD, InputConstants.KEY_R, category),
				KeyMappingContext.IN_GAME);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (swap.consumeClick()) {
				if (ClientPlayNetworking.canSend(SwapTonePayload.TYPE)) {
					ClientPlayNetworking.send(SwapTonePayload.INSTANCE);
				}
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(ImpulsePayload.TYPE, (payload, context) -> {
			var player = context.player();
			player.setDeltaMovement(player.getDeltaMovement().add(payload.x(), payload.y(), payload.z()));
		});
	}
}
