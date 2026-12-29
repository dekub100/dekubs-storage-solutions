package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import com.dekubs.dekubsstorage.network.PickerTarget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class WirelessAccessPointScreen extends AbstractContainerScreen<WirelessAccessPointMenu> {
	private static final Identifier TEXTURE = DekubsStorage.id("textures/gui/wireless_access_point.png");
	private static final int IMAGE_WIDTH = 176;
	private static final int IMAGE_HEIGHT = 166;

	private static final int INSERT_LABEL_X = 8;
	private static final int INSERT_LABEL_Y = 38;
	private static final int NETWORK_LABEL_Y = 18;
	private static final int LABEL_COLOR = 0xFF404040;
	private static final int NETWORK_BUTTON_WIDTH = 64;
	private static final int NETWORK_BUTTON_HEIGHT = 14;

	private @Nullable Button networkButton;

	public WirelessAccessPointScreen(WirelessAccessPointMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		this.networkButton = this.addRenderableWidget(Button.builder(
			Component.translatable(
				this.menu.boundNetwork() == null ? "gui.dekubs_storage.connect" : "gui.dekubs_storage.change_network"
			),
			button -> this.openPicker()
		).bounds(
			this.leftPos + IMAGE_WIDTH - 8 - NETWORK_BUTTON_WIDTH,
			this.topPos + 14,
			NETWORK_BUTTON_WIDTH,
			NETWORK_BUTTON_HEIGHT
		).build());
		this.networkButton.visible = this.menu.canManageBinding();
		this.networkButton.active = this.menu.canManageBinding();
	}

	private void openPicker() {
		if (this.minecraft == null) {
			return;
		}
		this.minecraft.gui.setScreen(new NetworkPickerScreen(
			PickerTarget.WAP,
			this.menu.pos(),
			-1,
			this.menu.boundNetwork(),
			this.menu.cachedNetworkName(),
			this
		));
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		super.extractLabels(graphics, mouseX, mouseY);
		boolean showButton = this.networkButton != null && this.networkButton.visible;
		int labelWidth = IMAGE_WIDTH - 2 * 8 - (showButton ? NETWORK_BUTTON_WIDTH + 4 : 0);
		Component networkText = this.menu.boundNetwork() == null
			? Component.translatable("gui.dekubs_storage.not_connected")
			: Component.empty()
				.append(NetworkNameCache.swatch(NetworkNameCache.color(this.menu.boundNetwork(), null)))
				.append(" ")
				.append(Component.translatable(
					"gui.dekubs_storage.network_name",
					NetworkNameCache.displayName(this.menu.boundNetwork(), this.menu.cachedNetworkName())
				));
		Component networkLabel = GuiText.fit(networkText, this.font, Math.max(20, labelWidth));
		graphics.text(
			this.font,
			networkLabel,
			INSERT_LABEL_X,
			NETWORK_LABEL_Y,
			LABEL_COLOR,
			false
		);
		Component insertLabel = this.menu.boundNetwork() == null
			? Component.translatable("gui.dekubs_storage.wap.unbound_hint")
			: Component.translatable("gui.dekubs_storage.wap.insert");
		graphics.text(
			this.font,
			insertLabel,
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
