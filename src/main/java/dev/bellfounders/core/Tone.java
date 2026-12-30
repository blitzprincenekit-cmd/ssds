package dev.bellfounders.core;

/** Характер волны. Порядок полей: урон, блоков/тик, тиков жизни, отскоки, гул, радиус, отдача. */
public enum Tone {
	BELL(4, 1.1F, 30, 2, 12, 1.0F, 0.20F),
	GUST(1, 1.4F, 30, 5, 10, 1.2F, 0.70F),
	FROST(3, 0.9F, 32, 2, 12, 1.1F, 0.20F),
	WAIL(8, 0.6F, 40, 1, 30, 1.5F, 0.45F),
	STORM(5, 1.6F, 22, 1, 22, 1.0F, 0.30F),
	ABYSS(10, 2.0F, 12, 0, 55, 1.3F, 0.55F);

	public final int damage, life, bounces, noise;
	public final float speed, radius, recoil;

	Tone(int damage, float speed, int life, int bounces, int noise, float radius, float recoil) {
		this.damage = damage;
		this.speed = speed;
		this.life = life;
		this.bounces = bounces;
		this.noise = noise;
		this.radius = radius;
		this.recoil = recoil;
	}

	public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
	public static Tone byId(String id) { return valueOf(id.toUpperCase(java.util.Locale.ROOT)); }
}
