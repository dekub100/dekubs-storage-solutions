package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.network.RenameNetworkPayload;
import com.dekubs.dekubsstorage.network.ShareAddPayload;
import com.dekubs.dekubsstorage.network.ShareListPayload;
import com.dekubs.dekubsstorage.network.ShareListRequestPayload;
import com.dekubs.dekubsstorage.network.ShareRemovePayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class ShareManagementScreen extends Screen {
	private static final int PANEL_WIDTH = 240;
	private static final int PANEL_HEIGHT = 232;
	private static final int ROWS_PER_PAGE = 5;
	private static final int ROW_START_Y = 80;
	private static final int ROW_PITCH = 20;
	private static final int ROW_BUTTON_WIDTH = 66;
	private static final int ROW_BUTTON_HEIGHT = 16;
	private static final int NAME_WIDTH = 140;
	private static final int RENAME_Y = 26;
	private static final int ADD_Y = 52;
	private static final int STATUS_Y = 182;
	private static final int PAGE_LABEL_Y = 194;
	private static final int NAV_Y = 206;

	private final Screen parent;
	private final UUID networkId;
	private final List<ShareListPayload.ShareEntry> entries = new ArrayList<>();
	private int page;
	private @Nullable StorageError statusError;
	private String inputText = "";
	private String renameText = "";
	private boolean renameInitialized;
	private @Nullable String pendingAddName;
	private @Nullable String pendingRename;
	private boolean requested;
	private int panelLeft;
	private int panelTop;
	private EditBox renameField;
	private EditBox nameField;
	private Button prevButton;
	private Button nextButton;

	public ShareManagementScreen(Screen parent, UUID networkId) {
		super(Component.translatable("gui.dekubs_storage.share.title"));
		this.parent = parent;
		this.networkId = networkId;
	}

	@Override
	protected void init() {
		this.panelLeft = (this.width - PANEL_WIDTH) / 2;
		this.panelTop = (this.height - PANEL_HEIGHT) / 2;
		this.renameField = new EditBox(
			this.font,
			this.panelLeft + 12,
			this.panelTop + RENAME_Y,
			146,
			18,
			Component.translatable("gui.dekubs_storage.share.rename")
		);
		this.renameField.setMaxLength(NetworkRecord.MAX_NAME_LENGTH);
		this.renameField.setHint(Component.translatable("gui.dekubs_storage.share.rename_hint"));
		this.renameField.setValue(this.renameText);
		this.renameField.setResponder(value -> this.renameText = value);
		this.addRenderableWidget(this.renameField);
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.share.rename_button"),
			button -> this.sendRename()
		).bounds(this.panelLeft + 162, this.panelTop + RENAME_Y - 1, 66, 20).build());

		this.nameField = new EditBox(
			this.font,
			this.panelLeft + 12,
			this.panelTop + ADD_Y,
			146,
			18,
			Component.translatable("gui.dekubs_storage.share.name")
		);
		this.nameField.setMaxLength(StorageHubLimits.MAX_PLAYER_NAME_LENGTH);
		this.nameField.setHint(Component.translatable("gui.dekubs_storage.share.name_hint"));
		this.nameField.setValue(this.inputText);
		this.nameField.setResponder(value -> this.inputText = value);
		this.addRenderableWidget(this.nameField);
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.share.add"),
			button -> this.sendAdd()
		).bounds(this.panelLeft + 162, this.panelTop + ADD_Y - 1, 66, 20).build());

		int totalPages = this.totalPages();
		this.page = Math.max(0, Math.min(this.page, totalPages - 1));
		int from = this.page * ROWS_PER_PAGE;
		int to = Math.min(from + ROWS_PER_PAGE, this.entries.size());
		for (int index = from; index < to; index++) {
			ShareListPayload.ShareEntry entry = this.entries.get(index);
			int rowY = this.panelTop + ROW_START_Y + (index - from) * ROW_PITCH;
			this.addRenderableWidget(Button.builder(
				Component.translatable("gui.dekubs_storage.share.remove"),
				button -> this.sendRemove(entry.playerId())
			).bounds(this.panelLeft + 162, rowY, ROW_BUTTON_WIDTH, ROW_BUTTON_HEIGHT).build());
		}

		this.prevButton = this.addRenderableWidget(Button.builder(
			Component.literal("<"),
			button -> this.changePage(-1)
		).bounds(this.panelLeft + 12, this.panelTop + NAV_Y, 18, 18).build());
		this.nextButton = this.addRenderableWidget(Button.builder(
			Component.literal(">"),
			button -> this.changePage(1)
		).bounds(this.panelLeft + 32, this.panelTop + NAV_Y, 18, 18).build());
		this.prevButton.active = this.page > 0;
		this.nextButton.active = this.page + 1 < totalPages;
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.share.close"),
			button -> this.onClose()
		).bounds(this.panelLeft + 162, this.panelTop + NAV_Y, 66, 18).build());

		this.setInitialFocus(this.nameField);
		if (!this.requested) {
			this.requested = true;
			ClientPlayNetworking.send(new ShareListRequestPayload(this.networkId));
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.extractTransparentBackground(graphics);
		int left = this.panelLeft;
		int top = this.panelTop;
		int right = left + PANEL_WIDTH;
		int bottom = top + PANEL_HEIGHT;
		graphics.fill(left - 2, top - 2, right + 2, bottom + 2, 0xFF1E1E1E);
		graphics.fill(left, top, right, bottom, 0xFFC6C6C6);
		graphics.fill(left, top, right, top + 2, 0xFFFFFFFF);
		graphics.fill(left, top, left + 2, bottom, 0xFFFFFFFF);
		graphics.fill(left, bottom - 2, right, bottom, 0xFF555555);
		graphics.fill(right - 2, top, right, bottom, 0xFF555555);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.panelLeft + 12, this.panelTop + 10, 0xFF404040, false);
		if (this.entries.isEmpty()) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.share.empty"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 40,
				0xFF606060
			);
		} else {
			int from = this.page * ROWS_PER_PAGE;
			int to = Math.min(from + ROWS_PER_PAGE, this.entries.size());
			for (int index = from; index < to; index++) {
				ShareListPayload.ShareEntry entry = this.entries.get(index);
				int rowY = this.panelTop + ROW_START_Y + (index - from) * ROW_PITCH;
				String name = this.font.plainSubstrByWidth(entry.name(), NAME_WIDTH);
				graphics.text(this.font, Component.literal(name), this.panelLeft + 14, rowY + 4, 0xFF404040, false);
			}
		}
		if (this.statusError != null && this.statusError != StorageError.NONE) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.statusError.translationKey()),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + STATUS_Y,
				0xFFAA0000
			);
		}
		int totalPages = this.totalPages();
		if (totalPages > 1) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.share.page", this.page + 1, totalPages),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + PAGE_LABEL_Y,
				0xFF404040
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
		String customName = payload.customName() == null ? "" : payload.customName();
		if (!this.renameInitialized) {
			this.renameText = customName;
			this.renameInitialized = true;
		}
		if (this.pendingAddName != null && error == StorageError.NONE) {
			this.inputText = "";
		}
		if (this.pendingRename != null && error == StorageError.NONE) {
			this.renameText = customName;
		}
		this.pendingAddName = null;
		this.pendingRename = null;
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
		this.pendingRename = null;
		this.statusError = null;
		ClientPlayNetworking.send(new ShareAddPayload(this.networkId, name));
	}

	private void sendRemove(UUID playerId) {
		this.pendingAddName = null;
		this.pendingRename = null;
		this.statusError = null;
		ClientPlayNetworking.send(new ShareRemovePayload(this.networkId, playerId));
	}

	private void sendRename() {
		String name = this.renameText == null ? "" : this.renameText.trim();
		this.pendingRename = name;
		this.pendingAddName = null;
		this.statusError = null;
		ClientPlayNetworking.send(new RenameNetworkPayload(this.networkId, name));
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
