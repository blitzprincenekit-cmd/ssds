package dev.bellfounders.wave;

import dev.bellfounders.core.Tone;
import dev.bellfounders.fx.Fx;
import dev.bellfounders.registry.ModContent;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Звуковая волна без сущности: серверная физика + частицы. */
public final class Wave {
	final ResourceKey<Level> dimension;
	final UUID owner;
	final Tone tone;
	final Tone overtone;
	private Vec3 pos;
	Vec3 velocity;
	private int bounces;
	float power;
	private int age;
	private int ricochets;
	private int ghost;
	private boolean canPierce;
	private boolean split;
	private boolean amplified;
	private boolean wet;
	boolean dead;
	private final Set<UUID> struck = new HashSet<>();

	Wave(ResourceKey<Level> dimension, UUID owner, Tone tone, Tone overtone, Vec3 pos, Vec3 velocity,
			int bounces, float power) {
		this.dimension = dimension;
		this.owner = owner;
		this.tone = tone;
		this.overtone = overtone;
		this.pos = pos;
		this.velocity = velocity;
		this.bounces = bounces;
		this.power = power;
		this.canPierce = overtone == Tone.ABYSS;
	}

	void tick(ServerLevel level) {
		if (++age > tone.life) {
			finish(level);
			return;
		}
		Vec3 from = pos;
		double drag = wet && tone != Tone.STORM ? 0.6 : 1.0;
		int steps = Math.max(1, (int) Math.ceil(velocity.length() * drag / 0.25));
		for (int i = 0; i < steps && !dead; i++) {
			Vec3 next = pos.add(velocity.scale(drag / steps));
			BlockPos cell = BlockPos.containing(next);
			if (!level.isLoaded(cell)) {
				dead = true;
				return;
			}
			BlockState state = level.getBlockState(cell);
			if (tone != Tone.ABYSS && ghost == 0 && !state.getCollisionShape(level, cell).isEmpty()) {
				bounce(level, cell, state);
				break;
			}
			boolean water = state.is(Blocks.WATER);
			if (water != wet) { // всплеск на границе воды
				wet = water;
				Fx.ring(level, ParticleTypes.SPLASH, next, new Vec3(0, 1, 0), 0.4, 0.3, 24, 0);
				Fx.burst(level, ParticleTypes.BUBBLE_POP, next, 0.2, 12);
			}
			pos = next;
		}
		if (dead) return;
		if (ghost > 0) ghost--;
		trail(level, from);
		strikeAround(level, from);
		resonate(level);
	}

	/** Двойная спираль вдоль пути и пульсирующие кольца. */
	private void trail(ServerLevel level, Vec3 from) {
		Vec3 dir = velocity.normalize();
		Vec3 a = Fx.side(dir);
		Vec3 b = dir.cross(a).normalize();
		ParticleOptions particle = particle();
		double radius = tone == Tone.WAIL ? 0.8 : 0.35;
		for (int k = 0; k < 3; k++) {
			Vec3 center = from.add(pos.subtract(from).scale(k / 3.0));
			double angle = (age + k / 3.0) * 1.4;
			for (int s = 0; s < 2; s++) {
				double t = angle + s * Math.PI;
				Vec3 offset = a.scale(Math.cos(t)).add(b.scale(Math.sin(t)));
				Vec3 tangent = a.scale(-Math.sin(t)).add(b.scale(Math.cos(t)));
				Fx.dot(level, particle, center.add(offset.scale(radius)), tangent.scale(0.06));
			}
		}
		if (tone == Tone.ABYSS) Fx.dot(level, ParticleTypes.SONIC_BOOM, pos, Vec3.ZERO);
		if (age % 4 == 0) Fx.ring(level, particle, pos, dir, radius, 0.12, 14, age);
	}

	ParticleOptions particle() {
		return switch (tone) {
			case BELL -> ParticleTypes.END_ROD;
			case GUST -> ParticleTypes.CLOUD;
			case FROST -> ParticleTypes.SNOWFLAKE;
			case WAIL -> ParticleTypes.SOUL_FIRE_FLAME;
			case STORM -> ParticleTypes.ELECTRIC_SPARK;
			case ABYSS -> ParticleTypes.SCULK_SOUL;
		};
	}

	/** Отражение по пересечённой грани; материал решает, что станет с волной. */
	private void bounce(ServerLevel level, BlockPos cell, BlockState state) {
		String block = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
		Vec3 at = pos;
		if (block.contains("wool") || block.contains("moss") || block.contains("snow")) {
			Fx.burst(level, ParticleTypes.POOF, at, 0.08, 14);
			Fx.sound(level, at, "block.note_block.basedrum", 0.6F, 0.6F);
			dead = true;
			return;
		}
		if (block.startsWith("sculk")) {
			level.gameEvent(null, GameEvent.INSTRUMENT_PLAY, at);
			Fx.ring(level, ParticleTypes.SCULK_SOUL, at, velocity.normalize(), 1.0, -0.1, 16, 0);
			dead = true;
			return;
		}
		if (canPierce) { // обертон Бездны: один раз проходит сквозь стену
			canPierce = false;
			ghost = 5;
			Fx.ring(level, ParticleTypes.SCULK_SOUL, at, velocity.normalize(), 0.8, -0.1, 16, 0);
			return;
		}

		BlockPos current = BlockPos.containing(pos);
		boolean x = cell.getX() != current.getX();
		boolean y = cell.getY() != current.getY();
		boolean z = cell.getZ() != current.getZ();
		if (!x && !y && !z) {
			dead = true;
			return;
		}
		Vec3 normal = new Vec3(x ? 1 : 0, y ? 1 : 0, z ? 1 : 0).normalize();
		velocity = new Vec3(x ? -velocity.x : velocity.x, y ? -velocity.y : velocity.y, z ? -velocity.z : velocity.z);
		ricochets++;
		struck.clear();

		if (block.contains("copper")) {
			power = Math.min(2.0F, power * 1.2F);
		} else if (block.equals("bell")) {
			Fx.sound(level, at, "block.bell.use", 2.0F, 1.0F);
			Fx.burst(level, ParticleTypes.WAX_ON, at, 6.0, 30);
		} else if (block.equals("note_block")) {
			Fx.sound(level, at, "block.note_block.pling", 1.5F, 0.7F + ricochets * 0.15F);
			Fx.burst(level, ParticleTypes.NOTE, at, 0.3, 8);
		} else if (!block.contains("ice") && --bounces < 0) { // лёд не гасит волну
			finish(level);
			return;
		}

		if (!split && block.contains("amethyst")) {
			split = true;
			double cos = Math.cos(0.6), sin = Math.sin(0.6);
			Vec3 turned = new Vec3(velocity.x * cos - velocity.z * sin, velocity.y, velocity.x * sin + velocity.z * cos);
			Wave twin = new Wave(dimension, owner, tone, overtone, at, turned, bounces, power * 0.7F);
			twin.split = true;
			WaveManager.add(twin);
			Fx.sound(level, at, "block.amethyst_block.chime", 1.5F, 1.2F);
		}

		Fx.ring(level, particle(), at, normal, 0.2, 0.3, 22, 0);
		Fx.sound(level, at, "block.note_block.xylophone", 0.7F, Math.min(2.0F, 0.8F + ricochets * 0.2F));
		ParticleOptions echo = particle();
		WaveManager.later(level, 6, () -> Fx.ring(level, echo, at, normal, 1.3, -0.12, 16, 0.3));
		if (overtone != null) Impact.overtone(level, this, at);
	}

	private void strikeAround(ServerLevel level, Vec3 from) {
		AABB box = new AABB(from, pos).inflate(tone.radius + 1);
		for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
			if (struck.contains(target.getUUID())) continue;
			Vec3 center = target.position().add(0, target.getBbHeight() / 2, 0);
			Vec3 path = pos.subtract(from);
			double t = path.lengthSqr() < 1.0E-6 ? 0
					: Math.max(0, Math.min(1, center.subtract(from).dot(path) / path.lengthSqr()));
			if (center.distanceTo(from.add(path.scale(t))) > tone.radius + target.getBbWidth() / 2) continue;

			if (target.getUUID().equals(owner)) { // собственный рикошет тоже бьёт
				if (ricochets == 0) continue;
				struck.add(owner);
				target.hurtServer(level, level.damageSources().magic(), tone.damage * power * 0.5F);
			} else if (!(target instanceof Player) && target instanceof Mob mob && Impact.affects(mob)) {
				struck.add(mob.getUUID());
				Impact.strike(level, this, mob);
				if (tone == Tone.WAIL) {
					finish(level);
					return;
				}
				power *= 0.8F;
			}
		}
	}

	/** Волна рядом с настроечной колонной получает лишний отскок (запрос по POI). */
	private void resonate(ServerLevel level) {
		if (amplified) return;
		long stands = level.getPoiManager().getCountInRange(type -> type.is(ModContent.STAND_POI),
				BlockPos.containing(pos), 2, PoiManager.Occupancy.ANY);
		if (stands == 0) return;
		amplified = true;
		bounces++;
		power *= 1.15F;
		Fx.ring(level, ParticleTypes.WAX_ON, pos, velocity.normalize(), 0.5, 8.0, 20, 0);
		Fx.sound(level, pos, "block.bell.resonate", 0.8F, 1.6F);
	}

	private void finish(ServerLevel level) {
		if (dead) return;
		dead = true;
		if (tone == Tone.WAIL) {
			Impact.detonate(level, this, pos);
		} else {
			Fx.ring(level, particle(), pos, velocity.normalize(), 0.9, -0.1, 16, 0);
		}
	}
}
