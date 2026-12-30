package com.dekubs.dekubsstorage.client.compat.jei;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.client.screen.AbstractStorageScreen;
import com.dekubs.dekubsstorage.client.screen.StorageHubScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessAccessPointScreen;
import com.dekubs.dekubsstorage.client.screen.WirelessTerminalScreen;
import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.menu.WirelessTerminalMenu;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModItems;
import com.dekubs.dekubsstorage.registry.ModMenus;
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
	private static final int CRAFT_AREA_X = AbstractStorageMenu.VIEWER_CRAFT_AREA_LEFT;
	private static final int CRAFT_AREA_Y = AbstractStorageMenu.VIEWER_CRAFT_AREA_TOP;
	private static final int CRAFT_AREA_WIDTH = AbstractStorageMenu.VIEWER_CRAFT_AREA_WIDTH;
	private static final int CRAFT_AREA_HEIGHT = AbstractStorageMenu.VIEWER_CRAFT_AREA_HEIGHT;

	@Override
	public Identifier getPluginUid() {
		return DekubsStorage.id("jei");
	}

	@Override
	public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
		IRecipeTransferHandlerHelper helper = registration.getTransferHelper();
		registration.addRecipeTransferHandler(
			new StorageJeiTransferHandler<>(StorageHubMenu.class, ModMenus.STORAGE_HUB, helper),
			RecipeTypes.CRAFTING
		);
		registration.addRecipeTransferHandler(
			new StorageJeiTransferHandler<>(WirelessTerminalMenu.class, ModMenus.WIRELESS_TERMINAL, helper),
			RecipeTypes.CRAFTING
		);
	}

	@Override
	public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
		registration.addCraftingStation(RecipeTypes.CRAFTING, ModBlocks.STORAGE_HUB_ITEM);
		registration.addCraftingStation(RecipeTypes.CRAFTING, ModItems.WIRELESS_TERMINAL);
	}

	@Override
	public void registerGuiHandlers(IGuiHandlerRegistration registration) {
		registerGuiHandler(registration, StorageHubScreen.class);
		registerGuiHandler(registration, WirelessTerminalScreen.class);
		registration.addGhostIngredientHandler(WirelessAccessPointScreen.class, new AccessPointJeiGhostHandler());
	}

	private static <S extends AbstractStorageScreen<?>> void registerGuiHandler(IGuiHandlerRegistration registration, Class<S> screenClass) {
		registration.addGuiContainerHandler(screenClass, new IGuiContainerHandler<S>() {
			@Override
			public List<Rect2i> getGuiExtraAreas(S screen) {
				return List.of(new Rect2i(screen.renderedX(), screen.renderedY(), screen.renderedWidth(), screen.renderedHeight()));
			}

			@Override
			public Collection<IGuiClickableArea> getGuiClickableAreas(S screen, double mouseX, double mouseY) {
				int x = screen.renderedLogicalX(CRAFT_AREA_X);
				int y = screen.renderedLogicalY(CRAFT_AREA_Y);
				int width = screen.renderedLogicalSize(CRAFT_AREA_WIDTH);
				int height = screen.renderedLogicalSize(CRAFT_AREA_HEIGHT);
				return List.of(IGuiClickableArea.createBasic(x, y, width, height, RecipeTypes.CRAFTING));
			}
		});
	}
}
