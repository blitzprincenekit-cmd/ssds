package dev.bellfounders;

import dev.bellfounders.net.ImpulsePayload;
import dev.bellfounders.net.SwapTonePayload;
import dev.bellfounders.registry.ModContent;
import dev.bellfounders.registry.ModEvents;
import dev.bellfounders.wave.WaveManager;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

/** Точка входа мода. */
public class Bellfounders implements ModInitializer {
	public static final String MOD_ID = "bellfounders";

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		ModContent.init();
		ImpulsePayload.register();
		SwapTonePayload.register();
		ModEvents.register();
		WaveManager.register();
	}
}
