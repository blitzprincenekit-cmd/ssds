package dev.bellfounders.wave;

import dev.bellfounders.core.Tone;
import dev.bellfounders.fx.Fx;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Что волна делает с мобами. */
final class Impact {
	private Impact() { }

	private record Mark(Tone tone, long at) { }

	private static final Map<UUID, Mark> MARKS = new HashMap<>();
	private static final Identifier FREEZING = Identifier.withDefaultNamespace("freezing");

	static void clear() { MARKS.clear(); }

	/** Жителей, големов, питомцев и игроков не задевает. */
	static boolean affects(Mob mob) {
		return mob.isAlive() && mob.getType().getCategory() != MobCategory.MISC
				&& !(mob instanceof TamableAnimal pet && pet.isTame());
	}

	private static DamageSource source(ServerLevel level, Wave wave) {
		ServerPlayer player = level.getServer().getPlayerList().getPlayer(wave.owner);
		return player == null ? level.damageSources().magic() : level.damageSources().playerAttack(player);
	}

	private static Vec3 center(LivingEntity entity) {
		return entity.position().add(0, entity.getBbHeight() / 2, 0);
	}

	private static List<Mob> near(ServerLevel level, Vec3 at, double radius) {
		return level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(radius), Impact::affects);
	}

	static void strike(ServerLevel level, Wave wave, Mob mob) {
		Tone tone = wave.tone;
		float damage = tone.damage * wave.power;
		long now = level.getGameTime();
		if (MARKS.size() > 256) MARKS.clear();
		Mark mark = MARKS.get(mob.getUUID());
		if (mark != null && mark.tone() != tone && now - mark.at() < 100) { // «Разлад»: два разных тона подряд
			damage += 5;
			MARKS.remove(mob.getUUID());
			for (int i = 0; i < 3; i++) {
				int n = i;
				WaveManager.later(level, i * 4, () -> Fx.ring(level, ParticleTypes.CRIT,
						center(mob).add(0, n * 0.4 - 0.4, 0), new Vec3(0, 1, 0), 0.3, 0.5, 20, n));
			}
			Fx.sound(level, center(mob), "block.amethyst_block.break", 1.5F, 0.6F);
		} else {
			MARKS.put(mob.getUUID(), new Mark(tone, now));
		}
		if (tone == Tone.STORM && mob.isInWater()) damage += 3;
		mob.hurtServer(level, source(level, wave), damage);
		apply(level, wave, mob, tone, center(mob).subtract(wave.velocity));
		Fx.burst(level, wave.particle(), center(mob), 0.3, 18);
		if (tone == Tone.STORM) chain(level, wave, mob);
	}

	private static void apply(ServerLevel level, Wave wave, Mob mob, Tone tone, Vec3 origin) {
		switch (tone) {
			case BELL -> mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
			case GUST -> {
				Vec3 away = center(mob).subtract(origin).normalize().scale(1.1 * wave.power);
				mob.setDeltaMovement(mob.getDeltaMovement().add(away.x, 0.35, away.z));
			}
			case FROST -> {
				mob.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 80, 2));
				BuiltInRegistries.MOB_EFFECT.get(FREEZING)
						.ifPresent(effect -> mob.addEffect(new MobEffectInstance(effect, 80, 0)));
			}
			case ABYSS -> mob.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 1));
			case WAIL, STORM -> { }
		}
	}

	/** Молния перескакивает на соседей; в воде — дальше. */
	private static void chain(ServerLevel level, Wave wave, Mob first) {
		LivingEntity from = first;
		int left = first.isInWater() ? 5 : 3;
		for (Mob next : near(level, center(first), first.isInWater() ? 8 : 5)) {
			if (next == first || left-- <= 0) continue;
			LivingEntity origin = from;
			WaveManager.later(level, (6 - left) * 2, () -> {
				Fx.arc(level, ParticleTypes.ELECTRIC_SPARK, center(origin), center(next));
				next.hurtServer(level, source(level, wave), 3 * wave.power);
			});
			from = next;
		}
	}

	/** Обертон срабатывает в точке каждого отскока. */
	static void overtone(ServerLevel level, Wave wave, Vec3 at) {
		Tone tone = wave.overtone;
		if (tone == Tone.ABYSS) return; // даёт проход сквозь стену, см. Wave
		for (Mob mob : near(level, at, 2.5)) {
			if (tone == Tone.WAIL || tone == Tone.STORM) {
				if (tone == Tone.STORM) Fx.arc(level, ParticleTypes.ELECTRIC_SPARK, at, center(mob));
				mob.hurtServer(level, source(level, wave), 3 * wave.power);
			} else {
				apply(level, wave, mob, tone, at);
			}
		}
		Fx.burst(level, tone == Tone.GUST ? ParticleTypes.SMALL_GUST : ParticleTypes.ENCHANTED_HIT, at,
				0.25, tone == Tone.GUST ? 4 : 14);
	}

	/** Вопль взрывается без разрушения блоков — и не щадит хозяина. */
	static void detonate(ServerLevel level, Wave wave, Vec3 at) {
		for (Mob mob : near(level, at, 3.5)) {
			mob.hurtServer(level, source(level, wave), wave.tone.damage * wave.power * 0.6F);
		}
		ServerPlayer player = level.getServer().getPlayerList().getPlayer(wave.owner);
		if (player != null && player.level() == level && center(player).distanceTo(at) < 3.5) {
			player.hurtServer(level, level.damageSources().magic(), 6.0F);
		}
		for (int i = 0; i < 3; i++) {
			int n = i;
			WaveManager.later(level, i * 3, () -> Fx.ring(level, ParticleTypes.SOUL_FIRE_FLAME, at,
					new Vec3(0, 1, 0), 0.5 + n, 0.25, 20 + n * 10, n));
		}
		Fx.burst(level, ParticleTypes.SOUL, at, 0.35, 30);
		Fx.sound(level, at, "entity.breeze.wind_burst", 1.5F, 0.5F);
	}
}
