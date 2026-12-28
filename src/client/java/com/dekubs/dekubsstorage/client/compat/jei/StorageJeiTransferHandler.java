package com.dekubs.dekubsstorage.client.compat.jei;

import com.dekubs.dekubsstorage.client.compat.ViewerCrafting;
import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
import com.dekubs.dekubsstorage.network.FillRecipePayload;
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

public class StorageJeiTransferHandler<M extends AbstractStorageMenu> implements IRecipeTransferHandler<M, RecipeHolder<CraftingRecipe>> {
	private final Class<M> containerClass;
	private final MenuType<M> menuType;
	private final IRecipeTransferHandlerHelper helper;

	public StorageJeiTransferHandler(Class<M> containerClass, MenuType<M> menuType, IRecipeTransferHandlerHelper helper) {
		this.containerClass = containerClass;
		this.menuType = menuType;
		this.helper = helper;
	}

	@Override
	public Class<? extends M> getContainerClass() {
		return this.containerClass;
	}

	@Override
	public Optional<MenuType<M>> getMenuType() {
		return Optional.of(this.menuType);
	}

	@Override
	public IRecipeType<RecipeHolder<CraftingRecipe>> getRecipeType() {
		return RecipeTypes.CRAFTING;
	}

	@Override
	public @Nullable IRecipeTransferError transferRecipe(
		M container,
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
