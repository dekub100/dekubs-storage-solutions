package com.dekubs.dekubsstorage.client.compat.emi;

import com.dekubs.dekubsstorage.client.screen.AbstractStorageScreen;
import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessAccessPointScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessTerminalScreen;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModItems;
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
		registry.addWorkstation(VanillaEmiRecipeCategories.CRAFTING, EmiStack.of(ModItems.WIRELESS_TERMINAL));
		registry.addRecipeHandler(ModMenus.STORAGE_HUB, new StorageEmiRecipeHandler<>());
		registry.addRecipeHandler(ModMenus.WIRELESS_TERMINAL, new StorageEmiRecipeHandler<>());
		registerScreenBounds(registry, StorageHubScreen.class);
		registerScreenBounds(registry, WirelessTerminalScreen.class);
		registry.addDragDropHandler(WirelessAccessPointScreen.class, new AccessPointEmiGhostHandler());
		registry.addGenericExclusionArea((screen, consumer) -> {
			if (screen instanceof AbstractStorageScreen<?> storage) {
				consumer.accept(new Bounds(storage.renderedX(), storage.renderedY(), storage.renderedWidth(), storage.renderedHeight()));
			}
		});
		registry.addGenericStackProvider((screen, x, y) -> {
			if (screen instanceof AbstractStorageScreen<?> storage) {
				ItemStack stack = storage.hoveredItemAt(x, y);
				if (stack != null && !stack.isEmpty()) {
					return new EmiStackInteraction(EmiStack.of(stack), null, false);
				}
			}
			return EmiStackInteraction.EMPTY;
		});
	}

	private static <S extends AbstractStorageScreen<?>> void registerScreenBounds(EmiRegistry registry, Class<S> screenClass) {
		registry.addScreenBoundsProvider(
			screenClass,
			screen -> new Bounds(screen.renderedX(), screen.renderedY(), screen.renderedWidth(), screen.renderedHeight())
		);
	}
}
