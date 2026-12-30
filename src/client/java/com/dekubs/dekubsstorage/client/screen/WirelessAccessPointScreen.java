package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.client.screen.ui.UiButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiDraw;
import com.dekubs.dekubsstorage.client.screen.ui.UiTheme;
import com.dekubs.dekubsstorage.menu.WirelessAccessPointMenu;
import com.dekubs.dekubsstorage.network.AccessPointFilterPayload;
import com.dekubs.dekubsstorage.network.PickerTarget;
import com.dekubs.dekubsstorage.network.SetAccessPointFilterPayload;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class WirelessAccessPointScreen extends AbstractContainerScreen<WirelessAccessPointMenu> {
	public static final int FILTER_SLOT_SIZE = 16;
	private static final int IMAGE_WIDTH = 176;
	private static final int IMAGE_HEIGHT = 166;

	private static final int INSERT_LABEL_X = 8;
	private static final int INSERT_LABEL_Y = 38;
	private static final int NETWORK_LABEL_Y = 18;
	private static final int NETWORK_BUTTON_WIDTH = 64;
	private static final int NETWORK_BUTTON_HEIGHT = 20;
	private static final int FILTER_SLOT_X = 134;
	private static final int FILTER_SLOT_Y = 58;
	private static final int FILTER_LABEL_Y = 61;

	private @Nullable Button networkButton;

	public WirelessAccessPointScreen(WirelessAccessPointMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
	}

	@Override
	protected void init() {
		super.init();
		this.networkButton = this.addRenderableWidget(new UiButton(
			this.leftPos + IMAGE_WIDTH - 8 - NETWORK_BUTTON_WIDTH,
			this.topPos + 12,
			NETWORK_BUTTON_WIDTH,
			NETWORK_BUTTON_HEIGHT,
			Component.translatable(
				this.menu.boundNetwork() == null ? "gui.dekubs_storage.connect" : "gui.dekubs_storage.change_network"
			),
			button -> this.openPicker()
		));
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

	public int filterSlotX() {
		return this.leftPos + FILTER_SLOT_X;
	}

	public int filterSlotY() {
		return this.topPos + FILTER_SLOT_Y;
	}

	public void sendFilter(ItemStack stack) {
		ItemStack normalized = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1);
		ClientPlayNetworking.send(new SetAccessPointFilterPayload(this.menu.pos(), normalized));
	}

	public void acceptFilter(AccessPointFilterPayload payload) {
		if (payload == null || !payload.pos().equals(this.menu.pos())) {
			return;
		}
		this.menu.setClientFilter(payload.filter());
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.text(this.font, this.title, INSERT_LABEL_X, 6, UiTheme.TEXT, false);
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
		graphics.text(this.font, networkLabel, INSERT_LABEL_X, NETWORK_LABEL_Y, UiTheme.TEXT, false);
		Component insertLabel = this.menu.boundNetwork() == null
			? Component.translatable("gui.dekubs_storage.wap.unbound_hint")
			: Component.translatable("gui.dekubs_storage.wap.insert");
		graphics.text(
			this.font,
			GuiText.fit(insertLabel, this.font, 68),
			INSERT_LABEL_X,
			INSERT_LABEL_Y,
			UiTheme.TEXT,
			false
		);
		Component filterLabel = Component.translatable("gui.dekubs_storage.wap.filter");
		graphics.text(
			this.font,
			filterLabel,
			FILTER_SLOT_X - 6 - this.font.width(filterLabel),
			FILTER_LABEL_Y,
			UiTheme.TEXT,
			false
		);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		UiDraw.panel(graphics, this.leftPos, this.topPos, IMAGE_WIDTH, IMAGE_HEIGHT);
		for (Slot slot : this.menu.slots) {
			if (slot.isActive()) {
				UiDraw.slot(graphics, this.leftPos + slot.x - 1, this.topPos + slot.y - 1);
			}
		}
		UiDraw.slot(graphics, this.leftPos + FILTER_SLOT_X - 1, this.topPos + FILTER_SLOT_Y - 1);
	}

	@Override
	public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractContents(graphics, mouseX, mouseY, a);
		ItemStack filter = this.menu.filter();
		if (!filter.isEmpty()) {
			graphics.item(filter, this.filterSlotX(), this.filterSlotY());
		}
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		ItemStack filter = this.menu.filter();
		if (!filter.isEmpty()
			&& this.isHovering(FILTER_SLOT_X, FILTER_SLOT_Y, FILTER_SLOT_SIZE, FILTER_SLOT_SIZE, mouseX, mouseY)) {
			List<Component> lines = new ArrayList<>();
			lines.add(Component.translatable("tooltip.dekubs_storage.wap.filter", filter.getHoverName()));
			lines.add(Component.translatable("tooltip.dekubs_storage.wap.filter.clear").withStyle(ChatFormatting.GRAY));
			graphics.setTooltipForNextFrame(
				this.font,
				lines,
				filter.getTooltipImage(),
				mouseX,
				mouseY,
				filter.get(DataComponents.TOOLTIP_STYLE),
				true
			);
			return;
		}
		super.extractTooltip(graphics, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int button = event.button();
		if ((button == InputConstants.MOUSE_BUTTON_LEFT || button == InputConstants.MOUSE_BUTTON_RIGHT)
			&& this.isHovering(FILTER_SLOT_X, FILTER_SLOT_Y, FILTER_SLOT_SIZE, FILTER_SLOT_SIZE, event.x(), event.y())) {
			ItemStack carried = this.menu.getCarried();
			this.sendFilter(carried.isEmpty() ? ItemStack.EMPTY : carried.copyWithCount(1));
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	protected void slotClicked(Slot slot, int slotId, int buttonNum, ContainerInput containerInput) {
		if (containerInput == ContainerInput.QUICK_MOVE
			&& slot != null
			&& slot.index >= WirelessAccessPointMenu.PLAYER_SLOT_START
			&& slot.index < WirelessAccessPointMenu.PLAYER_SLOT_END
			&& slot.hasItem()) {
			this.sendFilter(slot.getItem().copyWithCount(1));
			return;
		}
		super.slotClicked(slot, slotId, buttonNum, containerInput);
	}
}
