package dev.bellfounders.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record NoiseState(float value, long tick) {
	public static final Codec<NoiseState> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.FLOAT.fieldOf("value").forGetter(NoiseState::value),
			Codec.LONG.fieldOf("tick").forGetter(NoiseState::tick)
	).apply(i, NoiseState::new));
}
