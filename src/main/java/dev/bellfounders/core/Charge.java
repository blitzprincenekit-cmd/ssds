package dev.bellfounders.core;

/** Окно заряда: рано — слабо, вовремя — чистый тон, долго — перегрузка. */
public enum Charge {
	NONE(0, 0, 0), WEAK(0.6F, 1.0F, 0), PURE(1.25F, 0.7F, 1), LATE(1.0F, 1.2F, 0), OVERLOAD(0, 0, 0);

	public static final int MIN = 8, PURE_FROM = 20, LATE_FROM = 32, OVERLOAD_AT = 50;

	public final float power, noiseFactor;
	public final int extraBounces;

	Charge(float power, float noiseFactor, int extraBounces) {
		this.power = power;
		this.noiseFactor = noiseFactor;
		this.extraBounces = extraBounces;
	}

	public static Charge of(int ticks) {
		if (ticks < MIN) return NONE;
		if (ticks < PURE_FROM) return WEAK;
		if (ticks < LATE_FROM) return PURE;
		if (ticks < OVERLOAD_AT) return LATE;
		return OVERLOAD;
	}
}
