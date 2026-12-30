package dev.bellfounders.net;

import dev.bellfounders.Bellfounders;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Отдача: сервер решает силу, клиент применяет импульс к своему игроку. */
public record ImpulsePayload(double x, double y, double z) implements CustomPacketPayload {
	public static final Type<ImpulsePayload> TYPE = new Type<>(Bellfounders.id("impulse"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ImpulsePayload> CODEC =
			StreamCodec.<RegistryFriendlyByteBuf, ImpulsePayload>of(
					(buf, p) -> {
						buf.writeDouble(p.x());
						buf.writeDouble(p.y());
						buf.writeDouble(p.z());
					},
					buf -> new ImpulsePayload(buf.readDouble(), buf.readDouble(), buf.readDouble()));

	@Override
	public Type<ImpulsePayload> type() { return TYPE; }

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(TYPE, CODEC);
	}
}
