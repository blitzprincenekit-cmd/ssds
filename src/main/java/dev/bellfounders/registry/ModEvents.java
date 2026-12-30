package dev.bellfounders.registry;

import dev.bellfounders.Bellfounders;
import dev.bellfounders.core.Tone;
import dev.bellfounders.fx.Fx;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.advancement.v1.AdvancementEvents;
import net.fabricmc.fabric.api.advancement.v1.FabricAdvancementBuilder;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.advancements.AdvancementRequirements;
import net.minecraft.advancements.triggers.CriteriaTriggers;
import net.minecraft.advancements.triggers.ImpossibleTrigger;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class ModEvents {
	private ModEvents() { }

	private static final Identifier ENCHANTER = Identifier.withDefaultNamespace("story/enchant_item");
	private static final String SOCKETED = "bellfounders:socketed";

	public static void register() {
		// Тон записывается, только если пережить удар источника с пустым язычком во второй руке
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damage, blocked) -> {
			if (!(entity instanceof ServerPlayer player) || blocked || damage <= 0 || !player.isAlive()) return;
			ItemStack off = player.getOffhandItem();
			if (!off.is(ModContent.BLANK_REED)) return;
			Tone tone = heard(source);
			if (tone != null) capture(player, off, tone);
		});

		// Первый и самый безопасный тон — деревенский колокол
		UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
			ItemStack stack = player.getItemInHand(hand);
			if (player.isSpectator() || !stack.is(ModContent.BLANK_REED)
					|| !level.getBlockState(hit.getBlockPos()).is(Blocks.BELL)) {
				return InteractionResult.PASS;
			}
			if (player instanceof ServerPlayer server) capture(server, stack, Tone.BELL);
			return InteractionResult.SUCCESS;
		});

		// Альтернативный (OR) скрытый критерий «Чародея»: ванильный прогресс не усложняется
		AdvancementEvents.MODIFY.register((id, builder, source, registries) -> {
			if (!ENCHANTER.equals(id)) return;
			FabricAdvancementBuilder access = (FabricAdvancementBuilder) (Object) builder;
			List<List<String>> groups = new ArrayList<>(access.getRequirements().requirements());
			if (groups.size() != 1) return;
			List<String> anyOf = new ArrayList<>(groups.get(0));
			anyOf.add(SOCKETED);
			builder.addCriterion(SOCKETED,
					CriteriaTriggers.IMPOSSIBLE.createCriterion(new ImpossibleTrigger.TriggerInstance()));
			builder.requirements(new AdvancementRequirements(List.of(anyOf)));
		});
	}

	private static String typeOf(Entity entity) {
		return entity == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString();
	}

	private static Tone heard(DamageSource source) {
		String cause = typeOf(source.getEntity());
		String direct = typeOf(source.getDirectEntity());
		if (source.getMsgId().equals("sonic_boom")) return Tone.ABYSS;
		if (source.getMsgId().equals("lightningBolt")) return Tone.STORM;
		if (cause.equals("minecraft:breeze")) return Tone.GUST;
		if (cause.equals("minecraft:frostbite")) return Tone.FROST;
		if (cause.equals("minecraft:ghast") && direct.equals("minecraft:fireball")) return Tone.WAIL;
		return null;
	}

	private static void capture(ServerPlayer player, ItemStack blank, Tone tone) {
		blank.shrink(1);
		player.getInventory().placeItemBackInInventory(new ItemStack(ModContent.REEDS.get(tone)), Prediction.SERVER_ONLY);
		Vec3 feet = player.position();
		for (int i = 0; i < 24; i++) { // спираль вокруг игрока
			double a = i * 0.8;
			Fx.dot(player.level(), ParticleTypes.END_ROD, feet.add(Math.cos(a), i * 0.09, Math.sin(a)),
					new Vec3(-Math.sin(a) * 0.08, 0.02, Math.cos(a) * 0.08));
		}
		Fx.sound(player.level(), feet, "block.amethyst_block.resonate", 1.0F, 1.0F);
		award(player, Bellfounders.id("tone_" + tone.id()), "heard");
		award(player, Bellfounders.id("chorus"), tone.id());
	}

	public static void award(ServerPlayer player, Identifier id, String criterion) {
		var holder = player.level().getServer().getAdvancements().get(id);
		if (holder != null) player.getAdvancements().award(holder, criterion);
	}

	public static void onSocketed(ServerPlayer player) {
		award(player, ENCHANTER, SOCKETED);
	}
}
