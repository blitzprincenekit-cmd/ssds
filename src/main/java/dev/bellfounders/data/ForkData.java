package dev.bellfounders.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.bellfounders.core.Tone;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipProvider;

/** Первый тон — основной, второй — обертон (срабатывает на отскоках). */
public record ForkData(List<Tone> tones) implements TooltipProvider {
	public static final Codec<ForkData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.xmap(Tone::byId, Tone::id).listOf().optionalFieldOf("tones", List.of()).forGetter(ForkData::tones)
	).apply(i, ForkData::new));

	public ForkData {
		tones = List.copyOf(tones);
	}

	public ForkData swapped() {
		List<Tone> next = new ArrayList<>(tones);
		java.util.Collections.reverse(next);
		return new ForkData(next);
	}

	@Override
	public void addToTooltip(Item.TooltipContext context, Consumer<Component> out, TooltipFlag flag, DataComponentGetter components) {
		if (tones.isEmpty()) {
			out.accept(Component.translatable("tooltip.bellfounders.silent").withStyle(ChatFormatting.GRAY));
			return;
		}
		out.accept(Component.translatable("tooltip.bellfounders.primary",
				Component.translatable("tone.bellfounders." + tones.get(0).id())).withStyle(ChatFormatting.GOLD));
		if (tones.size() > 1) {
			out.accept(Component.translatable("tooltip.bellfounders.overtone",
					Component.translatable("tone.bellfounders." + tones.get(1).id())).withStyle(ChatFormatting.DARK_AQUA));
		}
	}
}
