package com.dekubs.dekubsstorage.client.compat.emi;

import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.network.FillRecipePayload;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.VanillaEmiRecipeCategories;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.Widget;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jspecify.annotations.Nullable;

public class StorageHubEmiRecipeHandler implements EmiRecipeHandler<StorageHubMenu> {
	@Override
	public EmiPlayerInventory getInventory(AbstractContainerScreen<StorageHubMenu> screen) {
		List<EmiStack> stacks = new ArrayList<>();
		StorageHubMenu menu = screen.getMenu();
		for (StorageHubStatePayload.GridEntry entry : menu.clientViewerEntries()) {
			if (entry == null || entry.key() == null || entry.key().isEmpty() || entry.count() <= 0) {
				continue;
			}
			stacks.add(EmiStack.of(entry.key(), entry.count()));
		}
		for (int index = StorageHubMenu.PLAYER_SLOT_START;
			index < StorageHubMenu.PLAYER_SLOT_END && index < menu.slots.size();
			index++) {
			ItemStack stack = menu.slots.get(index).getItem();
			if (!stack.isEmpty()) {
				stacks.add(EmiStack.of(stack));
			}
		}
		for (Slot slot : menu.getInputGridSlots()) {
			ItemStack stack = slot.getItem();
			if (!stack.isEmpty()) {
				stacks.add(EmiStack.of(stack));
			}
		}
		return new EmiPlayerInventory(stacks);
	}

	@Override
	public boolean supportsRecipe(EmiRecipe recipe) {
		return recipe != null
			&& recipe.getCategory() == VanillaEmiRecipeCategories.CRAFTING
			&& recipeId(recipe) != null;
	}

	@Override
	public boolean canCraft(EmiRecipe recipe, EmiCraftContext<StorageHubMenu> context) {
		return this.supportsRecipe(recipe) && context.getInventory().canCraft(recipe);
	}

	@Override
	public boolean craft(EmiRecipe recipe, EmiCraftContext<StorageHubMenu> context) {
		Identifier recipeId = recipeId(recipe);
		if (recipeId == null) {
			return false;
		}
		ClientPlayNetworking.send(new FillRecipePayload(
			context.getScreenHandler().networkId(),
			recipeId,
			context.getAmount() > 1
		));
		return true;
	}

	@Override
	public void render(EmiRecipe recipe, EmiCraftContext<StorageHubMenu> context, List<Widget> widgets, GuiGraphicsExtractor draw) {
		List<Boolean> availability = context.getInventory().getCraftAvailability(recipe);
		List<EmiIngredient> inputs = recipe.getInputs();
		if (availability.size() != inputs.size()) {
			return;
		}
		Map<EmiIngredient, Boolean> available = new IdentityHashMap<>();
		for (int index = 0; index < inputs.size(); index++) {
			available.put(inputs.get(index), availability.get(index));
		}
		for (Widget widget : widgets) {
			if (!(widget instanceof SlotWidget slotWidget) || slotWidget.getRecipe() != null) {
				continue;
			}
			Boolean canCraft = available.get(slotWidget.getStack());
			if (canCraft != null && !canCraft && !slotWidget.getStack().isEmpty()) {
				Bounds bounds = slotWidget.getBounds();
				draw.fill(bounds.x(), bounds.y(), bounds.x() + bounds.width(), bounds.y() + bounds.height(), 0x44FF0000);
			}
		}
	}

	private static @Nullable Identifier recipeId(EmiRecipe recipe) {
		RecipeHolder<?> backing = recipe.getBackingRecipe();
		return backing == null ? null : backing.id().identifier();
	}
}
