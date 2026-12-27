package com.dekubs.dekubsstorage.client.compat.rei;

import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import dev.architectury.event.CompoundEventResult;
import java.util.List;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.screen.ClickArea;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import net.minecraft.world.item.ItemStack;

public class StorageHubReiPlugin implements REIClientPlugin {
	private static final int CRAFT_AREA_X = StorageHubMenu.CRAFT_GRID_LEFT;
	private static final int CRAFT_AREA_Y = StorageHubMenu.CRAFT_GRID_TOP;
	private static final int CRAFT_AREA_WIDTH = 96;
	private static final int CRAFT_AREA_HEIGHT = 54;

	@Override
	public void registerCategories(CategoryRegistry registry) {
		registry.addWorkstations(BuiltinPlugin.CRAFTING, EntryStacks.of(ModBlocks.STORAGE_HUB_ITEM));
	}

	@Override
	public void registerTransferHandlers(TransferHandlerRegistry registry) {
		registry.register(new StorageHubReiTransferHandler());
	}

	@Override
	public void registerScreens(ScreenRegistry registry) {
		registry.registerFocusedStack((screen, point) -> {
			if (screen instanceof StorageHubScreen hub) {
				ItemStack stack = hub.hoveredItemAt(point.x, point.y);
				if (stack != null && !stack.isEmpty()) {
					return CompoundEventResult.interruptTrue(EntryStack.of(VanillaEntryTypes.ITEM, stack));
				}
			}
			return CompoundEventResult.pass();
		});
		registry.registerClickArea(StorageHubScreen.class, context -> {
			StorageHubScreen screen = context.getScreen();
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
		registry.exclusionZones().register(StorageHubScreen.class, screen -> List.of(new Rectangle(
			screen.renderedX(),
			screen.renderedY(),
			screen.renderedWidth(),
			screen.renderedHeight()
		)));
	}
}
