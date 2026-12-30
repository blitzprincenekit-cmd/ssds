package dev.bellfounders.core;

/** «Гул» считается по времени при обращении, без тиков. */
public final class Noise {
	private Noise() { }

	public static final float MAX = 100, ALERT = 50, DECAY_PER_SECOND = 3;

	public static float current(float stored, long storedTick, long now) {
		return Math.max(0, stored - Math.max(0, now - storedTick) * DECAY_PER_SECOND / 20.0F);
	}
}
