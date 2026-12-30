package dev.bellfounders.wave;

import dev.bellfounders.Bellfounders;
import dev.bellfounders.core.Charge;
import dev.bellfounders.core.Noise;
import dev.bellfounders.core.Tone;
import dev.bellfounders.data.ForkData;
import dev.bellfounders.data.NoiseState;
import dev.bellfounders.fx.Fx;
import dev.bellfounders.net.ImpulsePayload;
import dev.bellfounders.registry.ModContent;
import dev.bellfounders.registry.ModEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Заряд, выстрел и его цена. */
public final class Shooter {
	private Shooter() { }

	private static long now(ServerPlayer player) {
		return player.level().getServer().overworld().getGameTime();
	}

	private static float noise(ServerPlayer player) {
		NoiseState state = player.getAttached(ModContent.NOISE);
		return state == null ? 0 : Noise.current(state.value(), state.tick(), now(player));
	}

	private static InteractionHand handOf(ServerPlayer player, ItemStack stack) {
		return stack == player.getMainHandItem() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
	}

	public static void charging(ServerPlayer player, ItemStack stack, int held) {
		ServerLevel level = player.level();
		Vec3 chest = player.position().add(0, 1.1, 0);
		if (held >= Charge.OVERLOAD_AT) {
			player.stopUsingItem();
			backfire(player, stack);
			return;
		}
		if (held == Charge.PURE_FROM) { // окно чистого тона: кольцо схлопывается и «дзинь»
			Fx.ring(level, ParticleTypes.END_ROD, chest, new Vec3(0, 1, 0), 1.6, -0.14, 24, 0);
			Fx.sound(level, chest, "block.note_block.chime", 1.0F, 2.0F);
		}
		if (held == Charge.LATE_FROM) Fx.sound(level, chest, "block.note_block.bass", 1.0F, 0.7F);
		if (held % 2 == 0) { // орбиты: чем дольше заряд, тем ближе и быстрее
			double radius = Math.max(0.6, 1.5 - held * 0.03);
			for (int i = 0; i < 3; i++) {
				double a = held * (0.2 + held * 0.004) + i * Math.PI * 2 / 3;
				Vec3 at = chest.add(Math.cos(a) * radius, Math.sin(a * 0.7) * 0.4, Math.sin(a) * radius);
				Fx.dot(level, held >= Charge.LATE_FROM ? ParticleTypes.CRIT : ParticleTypes.ENCHANTED_HIT, at,
						new Vec3(-Math.sin(a) * 0.15, 0, Math.cos(a) * 0.15));
			}
		}
		if (held % 6 == 0) Fx.sound(level, chest, "block.note_block.harp", 0.4F, 0.6F + held * 0.025F);
	}

	public static boolean release(ServerPlayer player, ItemStack stack, int held) {
		Charge charge = Charge.of(held);
		ForkData data = stack.get(ModContent.FORK);
		if (charge == Charge.NONE || charge == Charge.OVERLOAD || data == null || data.tones().isEmpty()) {
			return false;
		}
		Tone tone = data.tones().get(0);
		Tone overtone = data.tones().size() > 1 ? data.tones().get(1) : null;
		float noise = noise(player) + tone.noise * charge.noiseFactor;
		if (noise > Noise.MAX) {
			backfire(player, stack);
			return true;
		}
		player.setAttached(ModContent.NOISE, new NoiseState(noise, now(player)));

		ServerLevel level = player.level();
		Vec3 look = player.getLookAngle();
		Vec3 start = player.getEyePosition().add(0, -0.25, 0);
		WaveManager.add(new Wave(level.dimension(), player.getUUID(), tone, overtone, start,
				look.scale(tone.speed), tone.bounces + charge.extraBounces, charge.power));

		Fx.ring(level, ParticleTypes.ENCHANTED_HIT, start.add(look.scale(1.2)), look, 0.2, 0.35, 24, 0);
		Fx.sound(level, start, switch (tone) {
			case BELL -> "block.bell.use";
			case GUST -> "entity.breeze.wind_burst";
			case FROST -> "entity.frostbite.throw";
			case WAIL -> "block.note_block.didgeridoo";
			case STORM -> "entity.lightning_bolt.impact";
			case ABYSS -> "entity.warden.sonic_boom";
		}, 1.0F, charge == Charge.PURE ? 1.2F : 0.9F);

		kick(player, look.scale(-tone.recoil * charge.power));
		player.getCooldowns().addCooldown(stack, 12 + tone.noise);

		if (tone == Tone.ABYSS) {
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
			player.hurtServer(level, level.damageSources().magic(), 2.0F);
		}
		if (tone == Tone.STORM && (player.isInWater() || level.isRainingAt(player.blockPosition()))) {
			Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, player.position().add(0, 1, 0), 0.5, 30);
			player.hurtServer(level, level.damageSources().magic(), 4.0F);
		}
		int wear = tone == Tone.ABYSS ? 6 : tone == Tone.WAIL ? 3 : 1;
		stack.hurtAndBreak(wear, player, handOf(player, stack));

		alert(player, noise);
		if (charge == Charge.PURE) ModEvents.award(player, Bellfounders.id("pure"), "pure");
		showNoise(player, noise);
		return true;
	}

	/** Громко — значит, тебя слышат: монстры, скалк и Варден. */
	private static void alert(ServerPlayer player, float noise) {
		player.gameEvent(GameEvent.INSTRUMENT_PLAY, player);
		double range = noise > Noise.ALERT ? 24 : 8;
		AABB box = new AABB(player.position(), player.position()).inflate(range, 8, range);
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, box,
				m -> m.isAlive() && m.getType().getCategory() == MobCategory.MONSTER && m.getTarget() == null)) {
			mob.setTarget(player);
		}
	}

	private static void backfire(ServerPlayer player, ItemStack stack) {
		ServerLevel level = player.level();
		Vec3 chest = player.position().add(0, 1.1, 0);
		player.setAttached(ModContent.NOISE, new NoiseState(Noise.MAX, now(player)));
		player.getCooldowns().addCooldown(stack, 100);
		player.hurtServer(level, level.damageSources().magic(), 4.0F);
		kick(player, player.getLookAngle().scale(-0.6).add(0, 0.35, 0));
		Fx.burst(level, ParticleTypes.CRIT, chest, 0.9, 60);
		for (int i = 0; i < 3; i++) {
			int n = i;
			WaveManager.later(level, i * 5, () -> Fx.ring(level, ParticleTypes.ELECTRIC_SPARK, chest,
					new Vec3(0, 1, 0), 0.4 + n * 0.3, 0.5, 28, n));
		}
		Fx.sound(level, chest, "block.bell.resonate", 1.5F, 0.5F);
		stack.hurtAndBreak(5, player, handOf(player, stack));
		alert(player, Noise.MAX);
		player.sendOverlayMessage(Component.translatable("message.bellfounders.backfire"));
	}

	private static void kick(ServerPlayer player, Vec3 impulse) {
		ServerPlayNetworking.send(player, new ImpulsePayload(impulse.x, impulse.y, impulse.z));
	}

	private static void showNoise(ServerPlayer player, float noise) {
		int bars = Math.min(10, Math.round(noise / 10));
		player.sendOverlayMessage(Component.translatable("message.bellfounders.noise",
				"■".repeat(bars) + "□".repeat(10 - bars)));
	}
}
