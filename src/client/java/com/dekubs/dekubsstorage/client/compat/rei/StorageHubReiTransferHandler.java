package com.dekubs.dekubsstorage.client.compat.rei;

import com.dekubs.dekubsstorage.client.compat.ViewerCrafting;
import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.network.FillRecipePayload;
import java.util.ArrayList;
import java.util.List;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.compat.GuiGraphics;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandler;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.SimpleGridMenuDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.world.item.ItemStack;

public class StorageHubReiTransferHandler implements TransferHandler {
	@Override
	public Result handle(Context context) {
		if (!(context.getContainerScreen() instanceof StorageHubScreen screen)) {
			return Result.createNotApplicable();
		}
		Display display = context.getDisplay();
		if (!BuiltinPlugin.CRAFTING.equals(display.getCategoryIdentifier())) {
			return Result.createNotApplicable();
		}
		StorageHubMenu menu = screen.getMenu();
		List<EntryIngredient> inputs = display.getInputEntries();
		int width = display instanceof SimpleGridMenuDisplay grid ? grid.getWidth() : 3;
		List<Integer> missing = new ArrayList<>();
		for (int index = 0; index < inputs.size(); index++) {
			EntryIngredient ingredient = inputs.get(index);
			boolean found = false;
			boolean hasCandidate = false;
			for (EntryStack<?> entry : ingredient) {
				if (entry.getValueType() != ItemStack.class) {
					continue;
				}
				ItemStack candidate = (ItemStack) entry.getValue();
				if (candidate == null || candidate.isEmpty()) {
					continue;
				}
				hasCandidate = true;
				if (ViewerCrafting.hasAvailable(menu, candidate)) {
					found = true;
					break;
				}
			}
			if (hasCandidate && !found) {
				missing.add(gridSlotForInput(index, width));
			}
		}
		if (context.isActuallyCrafting()) {
			if (!missing.isEmpty()) {
				return Result.createSuccessful()
					.blocksFurtherHandling()
					.color(0x67AAAA00)
					.renderer((graphics, mouseX, mouseY, delta, widgets, bounds, recipeDisplay) ->
						this.renderMissing(graphics, missing, widgets)
					);
			}
			display.getDisplayLocation().ifPresent(location ->
				ClientPlayNetworking.send(new FillRecipePayload(menu.networkId(), location, context.isStackedCrafting()))
			);
			return Result.createSuccessful().blocksFurtherHandling();
		}
		if (!missing.isEmpty()) {
			return Result.createSuccessful()
				.blocksFurtherHandling(false)
				.color(0x67AAAA00)
				.renderer((graphics, mouseX, mouseY, delta, widgets, bounds, recipeDisplay) ->
					this.renderMissing(graphics, missing, widgets)
				);
		}
		return Result.createSuccessful().blocksFurtherHandling(false);
	}

	private void renderMissing(GuiGraphics graphics, List<Integer> missing, List<Widget> widgets) {
		int index = 0;
		for (Widget widget : widgets) {
			if (widget instanceof Slot slot && slot.getNoticeMark() == Slot.INPUT) {
				if (missing.contains(index++)) {
					Rectangle bounds = slot.getInnerBounds();
					graphics.fill(bounds.x, bounds.y, bounds.getMaxX(), bounds.getMaxY(), 0x40FF0000);
				}
			}
		}
	}

	private static int gridSlotForInput(int inputIndex, int width) {
		if (width <= 1) {
			return inputIndex * 3;
		}
		if (width == 2) {
			return (inputIndex % 2) + (inputIndex / 2) * 3;
		}
		return inputIndex;
	}
}
