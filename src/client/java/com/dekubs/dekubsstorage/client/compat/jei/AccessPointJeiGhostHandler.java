package com.dekubs.dekubsstorage.client.compat.jei;

import com.dekubs.dekubsstorage.client.screen.WirelessAccessPointScreen;
import java.util.List;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.ItemStack;

public class AccessPointJeiGhostHandler implements IGhostIngredientHandler<WirelessAccessPointScreen> {
	@Override
	public <I> List<Target<I>> getTargetsTyped(
		WirelessAccessPointScreen screen,
		ITypedIngredient<I> ingredient,
		boolean doStart
	) {
		if (ingredient == null || ingredient.getType() != VanillaTypes.ITEM_STACK) {
			return List.of();
		}
		return List.of(new Target<I>() {
			@Override
			public Rect2i getArea() {
				return new Rect2i(
					screen.filterSlotX(),
					screen.filterSlotY(),
					WirelessAccessPointScreen.FILTER_SLOT_SIZE,
					WirelessAccessPointScreen.FILTER_SLOT_SIZE
				);
			}

			@Override
			public void accept(I ingredient) {
				if (ingredient instanceof ItemStack stack && !stack.isEmpty()) {
					screen.sendFilter(stack.copyWithCount(1));
				}
			}
		});
	}

	@Override
	public void onComplete() {
	}
}
