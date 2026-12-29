package com.dekubs.dekubsstorage.advancement;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

public class ModActionTrigger extends SimpleCriterionTrigger<ModActionTrigger.Conditions> {
	@Override
	public Codec<Conditions> codec() {
		return Conditions.CODEC;
	}

	public void trigger(ServerPlayer player) {
		this.trigger(player, conditions -> true);
	}

	public record Conditions(Optional<Holder<LootItemCondition>> player) implements SimpleCriterionTrigger.SimpleInstance {
		public static final Codec<Conditions> CODEC = LootItemCondition.CODEC.optionalFieldOf("player")
			.xmap(Conditions::new, Conditions::player)
			.codec();
	}
}
