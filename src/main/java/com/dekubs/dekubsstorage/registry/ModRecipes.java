package com.dekubs.dekubsstorage.registry;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.recipe.DiskUpgradeRecipe;
import net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class ModRecipes {
	private static boolean registered;

	private ModRecipes() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		RecipeSerializer<DiskUpgradeRecipe> serializer = Registry.register(
			BuiltInRegistries.RECIPE_SERIALIZER,
			DekubsStorage.id("disk_upgrade"),
			DiskUpgradeRecipe.SERIALIZER
		);
		RecipeSynchronization.synchronizeRecipeSerializer(serializer);
	}
}
