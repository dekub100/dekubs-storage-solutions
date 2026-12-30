package com.dekubs.dekubsstorage.client.compat.rei;

import com.dekubs.dekubsstorage.client.screen.AbstractStorageScreen;
import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessAccessPointScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessTerminalScreen;
import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModItems;
import dev.architectury.event.CompoundEventResult;
import java.util.List;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.screen.ClickArea;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import net.minecraft.world.item.ItemStack;

public class StorageHubReiPlugin implements REIClientPlugin {
	private static final int CRAFT_AREA_X = AbstractStorageMenu.VIEWER_CRAFT_AREA_LEFT;
	private static final int CRAFT_AREA_Y = AbstractStorageMenu.VIEWER_CRAFT_AREA_TOP;
	private static final int CRAFT_AREA_WIDTH = AbstractStorageMenu.VIEWER_CRAFT_AREA_WIDTH;
	private static final int CRAFT_AREA_HEIGHT = AbstractStorageMenu.VIEWER_CRAFT_AREA_HEIGHT;

	@Override
	public void registerCategories(CategoryRegistry registry) {
		registry.addWorkstations(BuiltinPlugin.CRAFTING, EntryStacks.of(ModBlocks.STORAGE_HUB_ITEM));
		registry.addWorkstations(BuiltinPlugin.CRAFTING, EntryStacks.of(ModItems.WIRELESS_TERMINAL));
	}

	@Override
	public void registerTransferHandlers(TransferHandlerRegistry registry) {
		registry.register(new StorageReiTransferHandler());
	}

	@Override
	public void registerScreens(ScreenRegistry registry) {
		registry.registerFocusedStack((screen, point) -> {
			if (screen instanceof AbstractStorageScreen<?> storage) {
				ItemStack stack = storage.hoveredItemAt(point.x, point.y);
				if (stack != null && !stack.isEmpty()) {
					return CompoundEventResult.interruptTrue(EntryStack.of(VanillaEntryTypes.ITEM, stack));
				}
			}
			return CompoundEventResult.pass();
		});
		registerScreen(registry, StorageHubScreen.class);
		registerScreen(registry, WirelessTerminalScreen.class);
		registry.registerDraggableStackVisitor(new AccessPointReiGhostHandler());
	}

	private static <S extends AbstractStorageScreen<?>> void registerScreen(ScreenRegistry registry, Class<S> screenClass) {
		registry.registerClickArea(screenClass, context -> {
			S screen = context.getScreen();
			Point mouse = context.getMousePosition();
			int x = screen.renderedLogicalX(CRAFT_AREA_X);
			int y = screen.renderedLogicalY(CRAFT_AREA_Y);
			int width = screen.renderedLogicalSize(CRAFT_AREA_WIDTH);
			int height = screen.renderedLogicalSize(CRAFT_AREA_HEIGHT);
			if (mouse.x >= x && mouse.x < x + width && mouse.y >= y && mouse.y < y + height) {
				return ClickArea.Result.success().category(BuiltinPlugin.CRAFTING);
			}
			return ClickArea.Result.fail();
		});
		registry.exclusionZones().register(screenClass, screen -> List.of(new Rectangle(
			screen.renderedX(),
			screen.renderedY(),
			screen.renderedWidth(),
			screen.renderedHeight()
		)));
	}
}
