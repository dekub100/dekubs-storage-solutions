package com.dekubs.dekubsstorage.client.compat.emi;

import com.dekubs.dekubsstorage.client.screen.WirelessAccessPointScreen;
import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

public class AccessPointEmiGhostHandler implements EmiDragDropHandler<WirelessAccessPointScreen> {
	@Override
	public boolean dropStack(WirelessAccessPointScreen screen, EmiIngredient ingredient, int x, int y) {
		ItemStack stack = firstStack(ingredient);
		if (stack.isEmpty() || !bounds(screen).contains(x, y)) {
			return false;
		}
		screen.sendFilter(stack);
		return true;
	}

	@Override
	public void render(
		WirelessAccessPointScreen screen,
		EmiIngredient dragged,
		GuiGraphicsExtractor graphics,
		int mouseX,
		int mouseY,
		float delta
	) {
		if (firstStack(dragged).isEmpty()) {
			return;
		}
		Bounds bounds = bounds(screen);
		graphics.fill(
			bounds.x(),
			bounds.y(),
			bounds.x() + bounds.width(),
			bounds.y() + bounds.height(),
			0x8822BB33
		);
	}

	private static ItemStack firstStack(EmiIngredient ingredient) {
		if (ingredient == null) {
			return ItemStack.EMPTY;
		}
		for (EmiStack stack : ingredient.getEmiStacks()) {
			ItemStack item = stack.getItemStack();
			if (!item.isEmpty()) {
				return item.copyWithCount(1);
			}
		}
		return ItemStack.EMPTY;
	}

	private static Bounds bounds(WirelessAccessPointScreen screen) {
		return new Bounds(
			screen.filterSlotX(),
			screen.filterSlotY(),
			WirelessAccessPointScreen.FILTER_SLOT_SIZE,
			WirelessAccessPointScreen.FILTER_SLOT_SIZE
		);
	}
}
