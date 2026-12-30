package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.client.screen.ui.UiButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiDraw;
import com.dekubs.dekubsstorage.client.screen.ui.UiIconButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiTextField;
import com.dekubs.dekubsstorage.client.screen.ui.UiTheme;
import com.dekubs.dekubsstorage.network.ShareAddPayload;
import com.dekubs.dekubsstorage.network.ShareListPayload;
import com.dekubs.dekubsstorage.network.ShareListRequestPayload;
import com.dekubs.dekubsstorage.network.ShareRemovePayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class ShareManagementScreen extends ScaledPanelScreen {
	private static final int PANEL_WIDTH = 320;
	private static final int PANEL_HEIGHT = 300;
	private static final int ROWS_PER_PAGE = 5;
	private static final int ROW_START_Y = 76;
	private static final int ROW_PITCH = 30;
	private static final int ROW_HEIGHT = 26;
	private static final int ROW_BUTTON_WIDTH = 66;
	private static final int ROW_BUTTON_HEIGHT = 20;
	private static final int STATUS_Y = 230;
	private static final int PAGE_LABEL_Y = 242;
	private static final int FOOTER_Y = 264;
	private static final int NAV_SIZE = 22;

	private final Screen parent;
	private final UUID networkId;
	private final List<ShareListPayload.ShareEntry> entries = new ArrayList<>();
	private int page;
	private @Nullable StorageError statusError;
	private String inputText = "";
	private @Nullable String pendingAddName;
	private boolean requested;
	private int panelLeft;
	private int panelTop;
	private UiTextField nameField;
	private UiIconButton prevButton;
	private UiIconButton nextButton;

	public ShareManagementScreen(Screen parent, UUID networkId) {
		super(Component.translatable("gui.dekubs_storage.share.title"), PANEL_WIDTH, PANEL_HEIGHT);
		this.parent = parent;
		this.networkId = networkId;
	}

	@Override
	protected void init() {
		this.updateTransform();
		this.panelLeft = (int) Math.floor((this.virtualWidth - PANEL_WIDTH) / 2.0F);
		this.panelTop = (int) Math.floor((this.virtualHeight - PANEL_HEIGHT) / 2.0F);
		this.nameField = new UiTextField(
			this.font,
			this.panelLeft + 14,
			this.panelTop + 44,
			218,
			22,
			null,
			Component.translatable("gui.dekubs_storage.share.name")
		);
		this.nameField.setMaxLength(StorageHubLimits.MAX_PLAYER_NAME_LENGTH);
		this.nameField.setHint(Component.translatable("gui.dekubs_storage.share.name_hint"));
		this.nameField.setValue(this.inputText);
		this.nameField.setResponder(value -> this.inputText = value);
		this.addWidget(this.nameField);
		this.addWidget(new UiButton(
			this.panelLeft + 238,
			this.panelTop + 45,
			68,
			20,
			Component.translatable("gui.dekubs_storage.share.add"),
			button -> this.sendAdd()
		));

		int totalPages = this.totalPages();
		this.page = Math.max(0, Math.min(this.page, totalPages - 1));
		int from = this.page * ROWS_PER_PAGE;
		int to = Math.min(from + ROWS_PER_PAGE, this.entries.size());
		for (int index = from; index < to; index++) {
			ShareListPayload.ShareEntry entry = this.entries.get(index);
			int rowY = this.panelTop + ROW_START_Y + (index - from) * ROW_PITCH;
			this.addWidget(new UiButton(
				this.panelLeft + PANEL_WIDTH - 14 - 8 - ROW_BUTTON_WIDTH,
				rowY + 3,
				ROW_BUTTON_WIDTH,
				ROW_BUTTON_HEIGHT,
				Component.translatable("gui.dekubs_storage.share.remove"),
				button -> this.sendRemove(entry.playerId())
			));
		}

		this.prevButton = this.addWidget(new UiIconButton(
			this.panelLeft + 14,
			this.panelTop + FOOTER_Y,
			NAV_SIZE,
			UiTheme.ICON_ARROW_LEFT,
			Component.translatable("gui.dekubs_storage.share.prev"),
			button -> this.changePage(-1)
		));
		this.nextButton = this.addWidget(new UiIconButton(
			this.panelLeft + 40,
			this.panelTop + FOOTER_Y,
			NAV_SIZE,
			UiTheme.ICON_ARROW_RIGHT,
			Component.translatable("gui.dekubs_storage.share.next"),
			button -> this.changePage(1)
		));
		this.prevButton.active = this.page > 0;
		this.nextButton.active = this.page + 1 < totalPages;
		this.addWidget(new UiButton(
			this.panelLeft + PANEL_WIDTH - 14 - 64,
			this.panelTop + FOOTER_Y + 1,
			64,
			20,
			Component.translatable("gui.dekubs_storage.share.close"),
			button -> this.onClose()
		));

		this.setInitialFocus(this.nameField);
		if (!this.requested) {
			this.requested = true;
			ClientPlayNetworking.send(new ShareListRequestPayload(this.networkId));
		}
	}

	@Override
	protected void extractPanelBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		UiDraw.panel(graphics, this.panelLeft, this.panelTop, PANEL_WIDTH, PANEL_HEIGHT);
		int from = this.page * ROWS_PER_PAGE;
		int to = Math.min(from + ROWS_PER_PAGE, this.entries.size());
		for (int index = from; index < to; index++) {
			int rowY = this.panelTop + ROW_START_Y + (index - from) * ROW_PITCH;
			UiDraw.card(graphics, this.panelLeft + 14, rowY, PANEL_WIDTH - 28, ROW_HEIGHT);
			if (mouseX >= this.panelLeft + 14 && mouseX < this.panelLeft + PANEL_WIDTH - 14
				&& mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
				graphics.fill(this.panelLeft + 17, rowY + 3, this.panelLeft + PANEL_WIDTH - 17, rowY + ROW_HEIGHT - 3, UiTheme.CARD_HOVER);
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
				Component.translatable("gui.dekubs_storage.share.empty"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 40,
				UiTheme.TEXT_MUTED
			);
		} else {
			int from = this.page * ROWS_PER_PAGE;
			int to = Math.min(from + ROWS_PER_PAGE, this.entries.size());
			for (int index = from; index < to; index++) {
				ShareListPayload.ShareEntry entry = this.entries.get(index);
				int rowY = this.panelTop + ROW_START_Y + (index - from) * ROW_PITCH;
				String name = this.font.plainSubstrByWidth(entry.name(), 180);
				graphics.text(this.font, Component.literal(name), this.panelLeft + 24, rowY + 9, UiTheme.TEXT, false);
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
		int totalPages = this.totalPages();
		if (totalPages > 1) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.share.page", this.page + 1, totalPages),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + PAGE_LABEL_Y,
				UiTheme.TEXT_MUTED
			);
		}
	}

	public void acceptShareList(@Nullable ShareListPayload payload) {
		if (payload == null || payload.networkId() == null || !payload.networkId().equals(this.networkId)) {
			return;
		}
		this.entries.clear();
		if (payload.entries() != null) {
			this.entries.addAll(payload.entries());
		}
		StorageError error = payload.error() == null ? StorageError.INVALID_REQUEST : payload.error();
		if (this.pendingAddName != null && error == StorageError.NONE) {
			this.inputText = "";
		}
		this.pendingAddName = null;
		this.statusError = error == StorageError.NONE ? null : error;
		this.page = Math.max(0, Math.min(this.page, this.totalPages() - 1));
		this.rebuildWidgets();
	}

	private int totalPages() {
		return Math.max(1, (this.entries.size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
	}

	private void changePage(int delta) {
		int target = this.page + delta;
		if (target < 0 || target >= this.totalPages()) {
			return;
		}
		this.page = target;
		this.rebuildWidgets();
	}

	private void sendAdd() {
		String name = this.inputText == null ? "" : this.inputText.trim();
		if (name.isEmpty()) {
			this.statusError = StorageError.INVALID_REQUEST;
			return;
		}
		this.inputText = name;
		this.pendingAddName = name;
		this.statusError = null;
		ClientPlayNetworking.send(new ShareAddPayload(this.networkId, name));
	}

	private void sendRemove(UUID playerId) {
		this.pendingAddName = null;
		this.statusError = null;
		ClientPlayNetworking.send(new ShareRemovePayload(this.networkId, playerId));
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.gui.setScreen(this.parent);
		}
	}
}
