package com.dekubs.dekubsstorage.client.compat.rei;

import com.dekubs.dekubsstorage.client.screen.WirelessAccessPointScreen;
import java.util.stream.Stream;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.drag.DraggableStack;
import me.shedaniel.rei.api.client.gui.drag.DraggableStackVisitor;
import me.shedaniel.rei.api.client.gui.drag.DraggedAcceptorResult;
import me.shedaniel.rei.api.client.gui.drag.DraggingContext;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;

public class AccessPointReiGhostHandler implements DraggableStackVisitor<WirelessAccessPointScreen> {
	@Override
	public <R extends Screen> boolean isHandingScreen(R screen) {
		return screen instanceof WirelessAccessPointScreen;
	}

	@Override
	public Stream<BoundsProvider> getDraggableAcceptingBounds(
		DraggingContext<WirelessAccessPointScreen> context,
		DraggableStack stack
	) {
		if (!supports(stack)) {
			return Stream.empty();
		}
		return Stream.of(BoundsProvider.ofRectangle(area(context.getScreen())));
	}

	@Override
	public DraggedAcceptorResult acceptDraggedStack(
		DraggingContext<WirelessAccessPointScreen> context,
		DraggableStack stack
	) {
		ItemStack item = itemStack(stack);
		if (item.isEmpty()) {
			return DraggedAcceptorResult.PASS;
		}
		WirelessAccessPointScreen screen = context.getScreen();
		Point position = context.getCurrentPosition();
		if (position == null || !area(screen).contains(position)) {
			return DraggedAcceptorResult.PASS;
		}
		screen.sendFilter(item.copyWithCount(1));
		return DraggedAcceptorResult.ACCEPTED;
	}

	private static boolean supports(DraggableStack stack) {
		if (stack == null) {
			return false;
		}
		EntryStack<?> entry = stack.get();
		return entry != null && entry.getType() == VanillaEntryTypes.ITEM;
	}

	private static ItemStack itemStack(DraggableStack stack) {
		if (!supports(stack)) {
			return ItemStack.EMPTY;
		}
		ItemStack item = stack.get().castValue();
		return item == null ? ItemStack.EMPTY : item;
	}

	private static Rectangle area(WirelessAccessPointScreen screen) {
		return new Rectangle(
			screen.filterSlotX(),
			screen.filterSlotY(),
			WirelessAccessPointScreen.FILTER_SLOT_SIZE,
			WirelessAccessPointScreen.FILTER_SLOT_SIZE
		);
	}
}
