package com.dekubs.dekubsstorage.client.compat.jei;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import java.util.Collection;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;

@JeiPlugin
public class StorageHubJeiPlugin implements IModPlugin {
	private static final int CRAFT_AREA_X = StorageHubMenu.CRAFT_GRID_LEFT;
	private static final int CRAFT_AREA_Y = StorageHubMenu.CRAFT_GRID_TOP;
	private static final int CRAFT_AREA_WIDTH = 96;
	private static final int CRAFT_AREA_HEIGHT = 54;

	@Override
	public Identifier getPluginUid() {
		return DekubsStorage.id("jei");
	}

	@Override
	public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
		IRecipeTransferHandlerHelper helper = registration.getTransferHelper();
		registration.addRecipeTransferHandler(new StorageHubJeiTransferHandler(helper), RecipeTypes.CRAFTING);
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.STORAGE_HUB_ITEM);
	}

	@Override
	public void registerGuiHandlers(IGuiHandlerRegistration registration) {
		registration.addGuiContainerHandler(StorageHubScreen.class, new IGuiContainerHandler<>() {
			@Override
			public List<Rect2i> getGuiExtraAreas(StorageHubScreen screen) {
				return List.of(new Rect2i(screen.renderedX(), screen.renderedY(), screen.renderedWidth(), screen.renderedHeight()));
			}

			@Override
			public Collection<IGuiClickableArea> getGuiClickableAreas(StorageHubScreen screen, double mouseX, double mouseY) {
				int x = screen.renderedLogicalX(CRAFT_AREA_X);
				int y = screen.renderedLogicalY(CRAFT_AREA_Y);
				int width = screen.renderedLogicalSize(CRAFT_AREA_WIDTH);
				int height = screen.renderedLogicalSize(CRAFT_AREA_HEIGHT);
				return List.of(IGuiClickableArea.createBasic(x, y, width, height, RecipeTypes.CRAFTING));
			}
		});
	}
}
