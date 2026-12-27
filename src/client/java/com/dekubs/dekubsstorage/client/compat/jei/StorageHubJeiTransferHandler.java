package com.dekubs.dekubsstorage.client.compat.jei;

import com.dekubs.dekubsstorage.client.compat.ViewerCrafting;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.network.FillRecipePayload;
import com.dekubs.dekubsstorage.registry.ModMenus;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jspecify.annotations.Nullable;

public class StorageHubJeiTransferHandler implements IRecipeTransferHandler<StorageHubMenu, RecipeHolder<CraftingRecipe>> {
	private final IRecipeTransferHandlerHelper helper;

	public StorageHubJeiTransferHandler(IRecipeTransferHandlerHelper helper) {
		this.helper = helper;
	}

	@Override
	public Class<? extends StorageHubMenu> getContainerClass() {
		return StorageHubMenu.class;
	}

	@Override
	public Optional<MenuType<StorageHubMenu>> getMenuType() {
		return Optional.of(ModMenus.STORAGE_HUB);
	}

	@Override
	public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
		return RecipeTypes.CRAFTING;
	}

	@Override
	public @Nullable IRecipeTransferError transferRecipe(
		StorageHubMenu container,
		RecipeHolder<CraftingRecipe> recipe,
		IRecipeSlotsView recipeSlots,
		Player player,
		boolean maxTransfer,
		boolean doTransfer
	) {
		List<IRecipeSlotView> missing = new ArrayList<>();
		for (IRecipeSlotView slotView : recipeSlots.getSlotViews()) {
			RecipeIngredientRole role = slotView.getRole();
			if (role != RecipeIngredientRole.INPUT) {
				continue;
			}
			List<ItemStack> candidates = slotView.getIngredients(VanillaTypes.ITEM_STACK).filter(stack -> !stack.isEmpty()).toList();
			if (candidates.isEmpty()) {
				continue;
			}
			boolean found = false;
			for (ItemStack candidate : candidates) {
				if (ViewerCrafting.hasAvailable(container, candidate)) {
					found = true;
					break;
				}
			}
			if (!found) {
				missing.add(slotView);
			}
		}
		if (doTransfer) {
			if (!missing.isEmpty()) {
				return this.helper.createUserErrorForMissingSlots(
					Component.translatable("gui.dekubs_storage.error.missing_ingredients"),
					missing
				);
			}
			ClientPlayNetworking.send(new FillRecipePayload(container.networkId(), recipe.id().identifier(), maxTransfer));
		}
		if (!missing.isEmpty()) {
			return this.helper.createUserErrorForMissingSlots(
				Component.translatable("gui.dekubs_storage.error.missing_ingredients"),
				missing
			);
		}
		return null;
	}
}
