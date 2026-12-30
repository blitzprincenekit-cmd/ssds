package dev.bellfounders.wave;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/** Работает только пока есть волны или отложенные вспышки; игроков не перебирает. */
public final class WaveManager {
	private WaveManager() { }

	private record Task(ResourceKey<Level> dimension, long at, Runnable action) { }

	private static final int MAX_WAVES = 48;
	private static final List<Wave> WAVES = new ArrayList<>();
	private static final List<Wave> NEW_WAVES = new ArrayList<>();
	private static final List<Task> TASKS = new ArrayList<>();

	static void add(Wave wave) {
		if (WAVES.size() + NEW_WAVES.size() < MAX_WAVES) NEW_WAVES.add(wave);
	}

	static void later(ServerLevel level, int delay, Runnable action) {
		TASKS.add(new Task(level.dimension(), level.getGameTime() + delay, action));
	}

	public static void register() {
		ServerTickEvents.END_LEVEL_TICK.register(level -> {
			if (WAVES.isEmpty() && NEW_WAVES.isEmpty() && TASKS.isEmpty()) return;
			WAVES.addAll(NEW_WAVES);
			NEW_WAVES.clear();
			for (Wave wave : WAVES) {
				if (wave.dimension == level.dimension() && !wave.dead) wave.tick(level);
			}
			WAVES.removeIf(wave -> wave.dead);

			long now = level.getGameTime();
			List<Task> due = TASKS.stream()
					.filter(t -> t.dimension() == level.dimension() && t.at() <= now).toList();
			TASKS.removeAll(due);
			due.forEach(t -> t.action().run());
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			WAVES.clear();
			NEW_WAVES.clear();
			TASKS.clear();
			Impact.clear();
		});
	}
}
