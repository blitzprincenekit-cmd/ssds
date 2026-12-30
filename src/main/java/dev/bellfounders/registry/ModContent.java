package dev.bellfounders.registry;

import com.google.common.collect.ImmutableSet;
import dev.bellfounders.Bellfounders;
import dev.bellfounders.block.ResonanceStandBlock;
import dev.bellfounders.core.Tone;
import dev.bellfounders.data.ForkData;
import dev.bellfounders.data.NoiseState;
import dev.bellfounders.item.ResonatorItem;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModContent {
	private ModContent() { }

	public static final DataComponentType<ForkData> FORK = Registry.register(
			BuiltInRegistries.DATA_COMPONENT_TYPE, Bellfounders.id("fork"),
			DataComponentType.<ForkData>builder()
					.persistent(ForkData.CODEC)
					.networkSynchronized(StreamCodec.<RegistryFriendlyByteBuf, ForkData>of(
							(buf, data) -> {
								buf.writeVarInt(data.tones().size());
								data.tones().forEach(tone -> buf.writeUtf(tone.id()));
							},
							buf -> {
								int count = buf.readVarInt();
								List<Tone> tones = new ArrayList<>();
								for (int i = 0; i < count && i < 2; i++) {
									tones.add(Tone.byId(buf.readUtf()));
								}
								return new ForkData(tones);
							}))
					.build());

	public static final AttachmentType<NoiseState> NOISE = AttachmentRegistry.create(
			Bellfounders.id("noise"), b -> b.persistent(NoiseState.CODEC));

	private static final TagKey<Item> REPAIRS = TagKey.create(Registries.ITEM, Bellfounders.id("repairs_resonator"));

	public static final Item RESONATOR = item("resonator", ResonatorItem::new,
			new Item.Properties().durability(200).repairable(REPAIRS));
	public static final Item BLANK_REED = item("blank_reed", Item::new, new Item.Properties().stacksTo(16));
	public static final Map<Tone, Item> REEDS = new EnumMap<>(Tone.class);

	public static final Block STAND = block("resonance_stand", ResonanceStandBlock::new,
			BlockBehaviour.Properties.ofFullCopy(Blocks.LODESTONE).noOcclusion());

	public static final ResourceKey<PoiType> STAND_POI =
			ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, Bellfounders.id("resonance_stand"));

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Bellfounders.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties props) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Bellfounders.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(props.setId(key)));
		item(name, p -> new BlockItem(block, p), new Item.Properties().useBlockDescriptionPrefix());
		return block;
	}

	/** Записывает тоны и обновляет модель (два «камня» на вилке). */
	public static void setTones(ItemStack stack, ForkData data) {
		String first = data.tones().isEmpty() ? "none" : data.tones().get(0).id();
		String second = data.tones().size() < 2 ? "none" : data.tones().get(1).id();
		stack.set(FORK, data);
		stack.set(DataComponents.CUSTOM_MODEL_DATA,
				new CustomModelData(List.of(), List.of(), List.of(first, second), List.of()));
	}

	public static void init() {
		for (Tone tone : Tone.values()) {
			REEDS.put(tone, item("reed_" + tone.id(), Item::new, new Item.Properties().stacksTo(1)));
		}

		PoiTypes.register(STAND_POI, ImmutableSet.copyOf(STAND.getStateDefinition().getPossibleStates()), 0, 1);
		ItemComponentTooltipProviderRegistry.addLast(FORK);

		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Bellfounders.id("main"), FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.bellfounders"))
				.icon(() -> new ItemStack(RESONATOR))
				.displayItems((params, out) -> {
					out.accept(RESONATOR);
					out.accept(BLANK_REED);
					REEDS.values().forEach(out::accept);
					out.accept(STAND);
				})
				.build());
	}
}
