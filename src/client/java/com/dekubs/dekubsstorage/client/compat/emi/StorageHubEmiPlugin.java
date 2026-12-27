package com.dekubs.dekubsstorage.client.compat.emi;

import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModMenus;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.api.widget.Bounds;
import net.minecraft.world.item.ItemStack;

public class StorageHubEmiPlugin implements EmiPlugin {
	@Override
	public void register(EmiRegistry registry) {
		registry.addWorkstation(VanillaEmiRecipeCategories.CRAFTING, EmiStack.of(ModBlocks.STORAGE_HUB_ITEM));
		registry.addRecipeHandler(ModMenus.STORAGE_HUB, new StorageHubEmiRecipeHandler());
		registry.addScreenBoundsProvider(
			StorageHubScreen.class,
			screen -> new Bounds(screen.renderedX(), screen.renderedY(), screen.renderedWidth(), screen.renderedHeight())
		);
		registry.addGenericExclusionArea((screen, consumer) -> {
			if (screen instanceof StorageHubScreen hub) {
				consumer.accept(new Bounds(hub.renderedX(), hub.renderedY(), hub.renderedWidth(), hub.renderedHeight()));
			}
		});
		registry.addGenericStackProvider((screen, x, y) -> {
			if (screen instanceof StorageHubScreen hub) {
				ItemStack stack = hub.hoveredItemAt(x, y);
				if (stack != null && !stack.isEmpty()) {
					return new EmiStackInteraction(EmiStack.of(stack), null, false);
				}
			}
			return EmiStackInteraction.EMPTY;
		});
	}
}
