package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.client.screen.ui.UiButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiDraw;
import com.dekubs.dekubsstorage.client.screen.ui.UiIconButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiTheme;
import com.dekubs.dekubsstorage.network.ManagerEndpointsPayload;
import com.dekubs.dekubsstorage.network.ManagerEndpointsRequestPayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.storage.EndpointType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class NetworkEndpointsScreen extends ScaledPanelScreen {
	private static final int PANEL_WIDTH = 360;
	private static final int PANEL_HEIGHT = 300;
	private static final int ROW_START_Y = 56;
	private static final int ROW_PITCH = 32;
	private static final int ROW_HEIGHT = 28;
	private static final int STATUS_Y = 230;
	private static final int PAGE_LABEL_Y = 242;
	private static final int FOOTER_Y = 264;
	private static final int NAV_SIZE = 22;
	private static final int BACK_BUTTON_WIDTH = 60;

	private final Screen parent;
	private final UUID networkId;
	private final List<ManagerEndpointsPayload.ManagerEndpointEntry> entries = new ArrayList<>();
	private int page;
	private int totalPages = 1;
	private int totalEntries;
	private @Nullable StorageError statusError;
	private boolean requested;
	private int panelLeft;
	private int panelTop;
	private UiIconButton prevButton;
	private UiIconButton nextButton;

	public NetworkEndpointsScreen(Screen parent, UUID networkId) {
		super(Component.translatable("gui.dekubs_storage.endpoints.title"), PANEL_WIDTH, PANEL_HEIGHT);
		this.parent = parent;
		this.networkId = networkId;
	}

	@Override
	protected void init() {
		this.updateTransform();
		this.panelLeft = (int) Math.floor((this.virtualWidth - PANEL_WIDTH) / 2.0F);
		this.panelTop = (int) Math.floor((this.virtualHeight - PANEL_HEIGHT) / 2.0F);
		this.totalPages = Math.max(1, this.totalPages);
		this.page = Math.max(0, Math.min(this.page, this.totalPages - 1));
		this.prevButton = this.addWidget(new UiIconButton(
			this.panelLeft + 14,
			this.panelTop + FOOTER_Y,
			NAV_SIZE,
			UiTheme.ICON_ARROW_LEFT,
			Component.translatable("gui.dekubs_storage.endpoints.prev"),
			button -> this.changePage(-1)
		));
		this.nextButton = this.addWidget(new UiIconButton(
			this.panelLeft + 40,
			this.panelTop + FOOTER_Y,
			NAV_SIZE,
			UiTheme.ICON_ARROW_RIGHT,
			Component.translatable("gui.dekubs_storage.endpoints.next"),
			button -> this.changePage(1)
		));
		this.prevButton.active = this.page > 0;
		this.nextButton.active = this.page + 1 < this.totalPages;
		this.addWidget(new UiButton(
			this.panelLeft + PANEL_WIDTH - 14 - BACK_BUTTON_WIDTH,
			this.panelTop + FOOTER_Y + 1,
			BACK_BUTTON_WIDTH,
			20,
			Component.translatable("gui.dekubs_storage.endpoints.back"),
			button -> this.onClose()
		));
		if (!this.requested) {
			this.requested = true;
			this.sendRequest(0);
		}
	}

	private void sendRequest(int requestedPage) {
		ClientPlayNetworking.send(new ManagerEndpointsRequestPayload(this.networkId, Math.max(0, requestedPage)));
	}

	public void requestRefresh() {
		this.sendRequest(this.page);
	}

	public void acceptEndpoints(@Nullable ManagerEndpointsPayload payload) {
		if (payload == null || payload.networkId() == null || !payload.networkId().equals(this.networkId)) {
			return;
		}
		this.entries.clear();
		if (payload.entries() != null) {
			this.entries.addAll(payload.entries());
		}
		this.page = Math.max(0, payload.page());
		this.totalPages = Math.max(1, payload.totalPages());
		this.totalEntries = Math.max(0, payload.totalEntries());
		StorageError error = payload.error() == null ? StorageError.INVALID_REQUEST : payload.error();
		this.statusError = error == StorageError.NONE ? null : error;
		this.rebuildWidgets();
	}

	private void changePage(int delta) {
		int target = this.page + delta;
		if (target < 0 || target >= this.totalPages) {
			return;
		}
		this.page = target;
		this.statusError = null;
		this.sendRequest(target);
		this.rebuildWidgets();
	}

	@Override
	protected void extractPanelBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		UiDraw.panel(graphics, this.panelLeft, this.panelTop, PANEL_WIDTH, PANEL_HEIGHT);
		int to = Math.min(this.entries.size(), StorageHubLimits.MANAGER_ENDPOINT_PAGE_SIZE);
		for (int index = 0; index < to; index++) {
			int rowY = this.panelTop + ROW_START_Y + index * ROW_PITCH;
			int rowLeft = this.panelLeft + 14;
			int rowWidth = PANEL_WIDTH - 28;
			UiDraw.card(graphics, rowLeft, rowY, rowWidth, ROW_HEIGHT);
			if (mouseX >= rowLeft && mouseX < rowLeft + rowWidth
				&& mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
				graphics.fill(rowLeft + 3, rowY + 3, rowLeft + rowWidth - 3, rowY + ROW_HEIGHT - 3, UiTheme.CARD_HOVER);
			}
		}
	}

	@Override
	protected void extractPanelContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.text(this.font, this.title, this.panelLeft + 14, this.panelTop + 12, UiTheme.TEXT, true);
		Component network = Component.empty()
			.append(NetworkNameCache.swatch(NetworkNameCache.color(this.networkId, null)))
			.append(" ")
			.append(Component.translatable(
				"gui.dekubs_storage.network_name",
				NetworkNameCache.displayName(this.networkId, null)
			));
		graphics.text(
			this.font,
			GuiText.fit(network, this.font, PANEL_WIDTH - 28),
			this.panelLeft + 14,
			this.panelTop + 28,
			UiTheme.TEXT_MUTED,
			false
		);
		if (this.entries.isEmpty()) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.endpoints.empty"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 40,
				UiTheme.TEXT_MUTED
			);
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.endpoints.empty_hint"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 56,
				UiTheme.TEXT_MUTED
			);
		} else {
			int to = Math.min(this.entries.size(), StorageHubLimits.MANAGER_ENDPOINT_PAGE_SIZE);
			for (int index = 0; index < to; index++) {
				ManagerEndpointsPayload.ManagerEndpointEntry entry = this.entries.get(index);
				int rowY = this.panelTop + ROW_START_Y + index * ROW_PITCH;
				int textLeft = this.panelLeft + 22;
				int textWidth = PANEL_WIDTH - 28 - 16;
				graphics.text(
					this.font,
					this.typeLabel(entry.type()),
					textLeft,
					rowY + 5,
					UiTheme.TEXT,
					false
				);
				if (entry.type() == EndpointType.STORAGE_HUB) {
					Component disks = Component.translatable("gui.dekubs_storage.endpoints.disks", entry.diskCount());
					int disksWidth = this.font.width(disks);
					graphics.text(
						this.font,
						disks,
						textLeft + textWidth - disksWidth,
						rowY + 5,
						UiTheme.TEXT_MUTED,
						false
					);
				}
				Component coordinates = Component.translatable(
					"gui.dekubs_storage.endpoints.coords",
					this.dimensionLabel(entry.location().dimension()),
					entry.location().pos().getX(),
					entry.location().pos().getY(),
					entry.location().pos().getZ()
				);
				graphics.text(
					this.font,
					GuiText.fit(coordinates, this.font, textWidth),
					textLeft,
					rowY + 16,
					UiTheme.TEXT_MUTED,
					false
				);
			}
		}
		if (this.statusError != null && this.statusError != StorageError.NONE) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.statusError.translationKey()),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + STATUS_Y,
				UiTheme.TEXT_ERROR
			);
		}
		if (this.totalPages > 1) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.endpoints.page", this.page + 1, this.totalPages),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + PAGE_LABEL_Y,
				UiTheme.TEXT_MUTED
			);
		}
	}

	private Component typeLabel(EndpointType type) {
		return switch (type) {
			case STORAGE_HUB -> Component.translatable("gui.dekubs_storage.endpoint.storage_hub");
			case WIRELESS_ACCESS_POINT -> Component.translatable("gui.dekubs_storage.endpoint.wireless_access_point");
		};
	}

	private Component dimensionLabel(Identifier dimension) {
		return switch (dimension.toString()) {
			case "minecraft:overworld" -> Component.translatable("gui.dekubs_storage.dimension.overworld");
			case "minecraft:the_nether" -> Component.translatable("gui.dekubs_storage.dimension.nether");
			case "minecraft:the_end" -> Component.translatable("gui.dekubs_storage.dimension.end");
			default -> Component.literal(dimension.toString());
		};
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			if (this.parent instanceof NetworkManagerScreen manager) {
				manager.requestRefresh();
			}
			this.minecraft.gui.setScreen(this.parent);
		} else {
			super.onClose();
		}
	}
}
