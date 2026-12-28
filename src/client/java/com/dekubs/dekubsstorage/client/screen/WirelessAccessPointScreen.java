package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.anti_ad.mc.ipn.api.IPNIgnore;

@IPNIgnore
public class WirelessAccessPointScreen extends AbstractContainerScreen<WirelessAccessPointMenu> {
	private static final Identifier TEXTURE = DekubsStorage.id("textures/gui/wireless_access_point.png");
	private static final int IMAGE_WIDTH = 176;
	private static final int IMAGE_HEIGHT = 166;

	private static final int INSERT_LABEL_X = 8;
	private static final int INSERT_LABEL_Y = 38;
	private static final int NETWORK_LABEL_Y = 18;
	private static final int LABEL_COLOR = 0xFF404040;

	public WirelessAccessPointScreen(WirelessAccessPointMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		super.extractLabels(graphics, mouseX, mouseY);
		Component networkLabel = GuiText.fit(
			Component.translatable(
				"gui.dekubs_storage.network_name",
				NetworkNameCache.displayName(this.menu.boundNetwork(), this.menu.cachedNetworkName())
			),
			this.font,
			this.imageWidth - 2 * 8
		);
		graphics.text(
			this.font,
			networkLabel,
			INSERT_LABEL_X,
			NETWORK_LABEL_Y,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.wap.insert"),
			INSERT_LABEL_X,
			INSERT_LABEL_Y,
			LABEL_COLOR,
			false
		);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		graphics.blit(
			RenderPipelines.GUI_TEXTURED,
			TEXTURE,
			this.leftPos,
			this.topPos,
			0.0F,
			0.0F,
			this.imageWidth,
			this.imageHeight,
			this.imageWidth,
			this.imageHeight
		);
	}
}
