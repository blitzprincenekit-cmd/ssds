package dev.bellfounders.fx;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Динамика только из ванильных частиц: count = 0 задаёт каждой свою скорость. */
public final class Fx {
	private Fx() { }

	public static void sound(ServerLevel level, Vec3 at, String id, float volume, float pitch) {
		SoundEvent event = BuiltInRegistries.SOUND_EVENT.getValue(Identifier.withDefaultNamespace(id));
		if (event != null) {
			level.playSound(null, at.x, at.y, at.z, event, SoundSource.PLAYERS, volume, pitch);
		}
	}

	public static void dot(ServerLevel level, ParticleOptions particle, Vec3 at, Vec3 velocity) {
		level.sendParticles(particle, at.x, at.y, at.z, 0, velocity.x, velocity.y, velocity.z, 1.0);
	}

	/** Любой вектор, перпендикулярный данному. */
	public static Vec3 side(Vec3 normal) {
		Vec3 other = Math.abs(normal.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
		return normal.cross(other).normalize();
	}

	/** Кольцо в плоскости: outward > 0 расширяется, < 0 схлопывается. */
	public static void ring(ServerLevel level, ParticleOptions particle, Vec3 center, Vec3 normal,
			double radius, double outward, int points, double phase) {
		Vec3 a = side(normal);
		Vec3 b = normal.cross(a).normalize();
		for (int i = 0; i < points; i++) {
			double angle = phase + i * Math.PI * 2 / points;
			Vec3 dir = a.scale(Math.cos(angle)).add(b.scale(Math.sin(angle)));
			dot(level, particle, center.add(dir.scale(radius)), dir.scale(outward));
		}
	}

	/** Сферический импульс (спираль Фибоначчи). */
	public static void burst(ServerLevel level, ParticleOptions particle, Vec3 center, double speed, int points) {
		for (int i = 0; i < points; i++) {
			double y = 1 - 2 * (i + 0.5) / points;
			double r = Math.sqrt(1 - y * y);
			double angle = i * 2.39996;
			dot(level, particle, center, new Vec3(Math.cos(angle) * r, y, Math.sin(angle) * r).scale(speed));
		}
	}

	/** Ломаная дуга между двумя точками. */
	public static void arc(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to) {
		int steps = (int) Math.max(3, from.distanceTo(to) * 3);
		Vec3 last = from;
		for (int i = 1; i <= steps; i++) {
			Vec3 next = from.add(to.subtract(from).scale((double) i / steps));
			if (i < steps) {
				next = next.add(level.getRandom().nextDouble() * 0.5 - 0.25,
						level.getRandom().nextDouble() * 0.5 - 0.25, level.getRandom().nextDouble() * 0.5 - 0.25);
			}
			for (int k = 0; k < 3; k++) {
				dot(level, particle, last.add(next.subtract(last).scale(k / 3.0)), Vec3.ZERO);
			}
			last = next;
		}
	}
}
