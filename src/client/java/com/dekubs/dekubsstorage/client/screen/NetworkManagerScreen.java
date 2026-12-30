package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.client.screen.ui.UiButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiCardButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiDraw;
import com.dekubs.dekubsstorage.client.screen.ui.UiIconButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiTextField;
import com.dekubs.dekubsstorage.client.screen.ui.UiTheme;
import com.dekubs.dekubsstorage.menu.NetworkManagerMenu;
import com.dekubs.dekubsstorage.network.ManagerColorPayload;
import com.dekubs.dekubsstorage.network.ManagerCreatePayload;
import com.dekubs.dekubsstorage.network.ManagerDeletePayload;
import com.dekubs.dekubsstorage.network.ManagerListPayload;
import com.dekubs.dekubsstorage.network.ManagerListRequestPayload;
import com.dekubs.dekubsstorage.network.ManagerResultPayload;
import com.dekubs.dekubsstorage.network.RenameNetworkPayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class NetworkManagerScreen extends ScaledPanelScreen implements MenuAccess<NetworkManagerMenu> {
	private enum Mode {
		NONE,
		RENAME,
		COLOR,
		DELETE
	}

	private static final int PANEL_WIDTH = 420;
	private static final int PANEL_HEIGHT = 330;
	private static final int ROW_START_Y = 36;
	private static final int ROW_PITCH = 30;
	private static final int ROW_HEIGHT = 26;
	private static final int CREATE_BUTTON_WIDTH = 104;
	private static final int CREATE_BUTTON_HEIGHT = 20;
	private static final int ACTION_BUTTON_HEIGHT = 20;
	private static final int SHARE_BUTTON_WIDTH = 42;
	private static final int RENAME_BUTTON_WIDTH = 46;
	private static final int COLOR_BUTTON_WIDTH = 42;
	private static final int DELETE_BUTTON_WIDTH = 46;
	private static final int BLOCKS_BUTTON_WIDTH = 46;
	private static final int ACTION_GAP = 4;
	private static final int ROW_LEFT_PADDING = 14;
	private static final int ROW_RIGHT_PADDING = 14;
	private static final int ROW_TEXT_LEFT_OFFSET = 24;
	private static final int STATUS_Y = 279;
	private static final int PAGE_LABEL_Y = 289;
	private static final int FOOTER_Y = 300;
	private static final int NAV_BUTTON_SIZE = 22;
	private static final int DONE_BUTTON_WIDTH = 60;
	private static final int RENAME_MODAL_WIDTH = 268;
	private static final int RENAME_MODAL_HEIGHT = 112;
	private static final int COLOR_MODAL_WIDTH = 256;
	private static final int COLOR_MODAL_HEIGHT = 196;
	private static final int DELETE_MODAL_WIDTH = 300;
	private static final int DELETE_MODAL_HEIGHT = 128;
	private static final int COLOR_BUTTON_WIDTH_GRID = 52;
	private static final int COLOR_BUTTON_HEIGHT_GRID = 22;
	private static final int COLOR_GRID_GAP = 4;
	private static final int MODAL_ICON_SIZE = 22;

	private final NetworkManagerMenu menu;
	private final List<ManagerListPayload.ManagerEntry> entries = new ArrayList<>();
	private int page;
	private int totalPages = 1;
	private int totalEntries;
	private @Nullable StorageError statusError;
	private boolean requested;
	private int panelLeft;
	private int panelTop;
	private Mode mode = Mode.NONE;
	private @Nullable UUID activeNetworkId;
	private String activeNetworkName = "";
	private NetworkColor activeNetworkColor = NetworkColor.DEFAULT;
	private String renameText = "";
	private int modalLeft;
	private int modalTop;
	private int modalWidth;
	private int modalHeight;
	private UiTextField renameField;

	public NetworkManagerScreen(NetworkManagerMenu menu, net.minecraft.world.entity.player.Inventory inventory, Component title) {
		super(title, PANEL_WIDTH, PANEL_HEIGHT);
		this.menu = menu;
	}

	@Override
	public NetworkManagerMenu getMenu() {
		return this.menu;
	}

	@Override
	protected void init() {
		this.updateTransform();
		this.panelLeft = (int) Math.floor((this.virtualWidth - PANEL_WIDTH) / 2.0F);
		this.panelTop = (int) Math.floor((this.virtualHeight - PANEL_HEIGHT) / 2.0F);
		if (this.mode == Mode.NONE) {
			this.addNormalWidgets();
		} else {
			this.addModalWidgets();
		}
		if (!this.requested) {
			this.requested = true;
			this.sendListRequest(0);
		}
	}

	private int ownerActionAreaWidth() {
		return SHARE_BUTTON_WIDTH + RENAME_BUTTON_WIDTH + COLOR_BUTTON_WIDTH + DELETE_BUTTON_WIDTH
			+ BLOCKS_BUTTON_WIDTH + 4 * ACTION_GAP;
	}

	private void addNormalWidgets() {
		int rightEdge = this.panelLeft + PANEL_WIDTH - ROW_RIGHT_PADDING;
		this.addWidget(new UiButton(
			rightEdge - CREATE_BUTTON_WIDTH,
			this.panelTop + 8,
			CREATE_BUTTON_WIDTH,
			CREATE_BUTTON_HEIGHT,
			Component.translatable("gui.dekubs_storage.manager.create"),
			button -> this.sendCreate()
		));

		int to = Math.min(this.entries.size(), StorageHubLimits.MANAGER_PAGE_SIZE);
		for (int index = 0; index < to; index++) {
			ManagerListPayload.ManagerEntry entry = this.entries.get(index);
			int rowY = this.panelTop + ROW_START_Y + index * ROW_PITCH;
			int actionY = rowY + 3;
			if ("owner".equals(entry.role())) {
				int buttonX = rightEdge - this.ownerActionAreaWidth();
				this.addWidget(new UiButton(
					buttonX,
					actionY,
					SHARE_BUTTON_WIDTH,
					ACTION_BUTTON_HEIGHT,
					Component.translatable("gui.dekubs_storage.manager.share"),
					button -> this.openShare(entry)
				));
				buttonX += SHARE_BUTTON_WIDTH + ACTION_GAP;
				this.addWidget(new UiButton(
					buttonX,
					actionY,
					RENAME_BUTTON_WIDTH,
					ACTION_BUTTON_HEIGHT,
					Component.translatable("gui.dekubs_storage.manager.rename"),
					button -> this.openRename(entry)
				));
				buttonX += RENAME_BUTTON_WIDTH + ACTION_GAP;
				this.addWidget(new UiButton(
					buttonX,
					actionY,
					COLOR_BUTTON_WIDTH,
					ACTION_BUTTON_HEIGHT,
					Component.translatable("gui.dekubs_storage.manager.color"),
					button -> this.openColor(entry)
				));
				buttonX += COLOR_BUTTON_WIDTH + ACTION_GAP;
				this.addWidget(new UiButton(
					buttonX,
					actionY,
					DELETE_BUTTON_WIDTH,
					ACTION_BUTTON_HEIGHT,
					Component.translatable("gui.dekubs_storage.manager.delete"),
					button -> this.openDelete(entry)
				));
			}
			this.addWidget(new UiButton(
				rightEdge - BLOCKS_BUTTON_WIDTH,
				actionY,
				BLOCKS_BUTTON_WIDTH,
				ACTION_BUTTON_HEIGHT,
				Component.translatable("gui.dekubs_storage.manager.blocks"),
				button -> this.openBlocks(entry)
			));
		}

		UiIconButton prev = this.addWidget(new UiIconButton(
			this.panelLeft + ROW_LEFT_PADDING,
			this.panelTop + FOOTER_Y,
			NAV_BUTTON_SIZE,
			UiTheme.ICON_ARROW_LEFT,
			Component.translatable("gui.dekubs_storage.manager.prev"),
			button -> this.changePage(-1)
		));
		prev.active = this.page > 0;
		UiIconButton next = this.addWidget(new UiIconButton(
			this.panelLeft + ROW_LEFT_PADDING + NAV_BUTTON_SIZE + 4,
			this.panelTop + FOOTER_Y,
			NAV_BUTTON_SIZE,
			UiTheme.ICON_ARROW_RIGHT,
			Component.translatable("gui.dekubs_storage.manager.next"),
			button -> this.changePage(1)
		));
		next.active = this.page + 1 < this.totalPages;
		this.addWidget(new UiButton(
			rightEdge - DONE_BUTTON_WIDTH,
			this.panelTop + FOOTER_Y + 1,
			DONE_BUTTON_WIDTH,
			20,
			Component.translatable("gui.dekubs_storage.manager.done"),
			button -> this.onClose()
		));
	}

	private void addModalWidgets() {
		this.modalWidth = switch (this.mode) {
			case RENAME -> RENAME_MODAL_WIDTH;
			case COLOR -> COLOR_MODAL_WIDTH;
			case DELETE -> DELETE_MODAL_WIDTH;
			case NONE -> 0;
		};
		this.modalHeight = switch (this.mode) {
			case RENAME -> RENAME_MODAL_HEIGHT;
			case COLOR -> COLOR_MODAL_HEIGHT;
			case DELETE -> DELETE_MODAL_HEIGHT;
			case NONE -> 0;
		};
		this.modalLeft = (int) Math.floor((this.virtualWidth - this.modalWidth) / 2.0F);
		this.modalTop = (int) Math.floor((this.virtualHeight - this.modalHeight) / 2.0F);
		switch (this.mode) {
			case RENAME -> {
				this.renameField = new UiTextField(
					this.font,
					this.modalLeft + 16,
					this.modalTop + 40,
					this.modalWidth - 32,
					22,
					null,
					Component.translatable("gui.dekubs_storage.manager.rename_title")
				);
				this.renameField.setMaxLength(NetworkRecord.MAX_NAME_LENGTH);
				this.renameField.setHint(Component.translatable("gui.dekubs_storage.manager.rename_hint"));
				this.renameField.setValue(this.renameText);
				this.renameField.setResponder(value -> this.renameText = value);
				this.addWidget(this.renameField);
				int buttonY = this.modalTop + this.modalHeight - 16 - MODAL_ICON_SIZE;
				this.addWidget(new UiIconButton(
					this.modalLeft + this.modalWidth - 16 - MODAL_ICON_SIZE - 4 - MODAL_ICON_SIZE,
					buttonY,
					MODAL_ICON_SIZE,
					UiTheme.ICON_CHECK,
					Component.translatable("gui.dekubs_storage.manager.rename_save"),
					button -> this.sendRename()
				));
				this.addWidget(new UiIconButton(
					this.modalLeft + this.modalWidth - 16 - MODAL_ICON_SIZE,
					buttonY,
					MODAL_ICON_SIZE,
					UiTheme.ICON_CLOSE,
					Component.translatable("gui.dekubs_storage.manager.cancel"),
					button -> this.closeModal()
				));
				this.setInitialFocus(this.renameField);
			}
			case COLOR -> {
				int gridLeft = this.modalLeft + (COLOR_MODAL_WIDTH - (4 * COLOR_BUTTON_WIDTH_GRID + 3 * COLOR_GRID_GAP)) / 2;
				NetworkColor[] colors = NetworkColor.values();
				for (int index = 0; index < colors.length; index++) {
					NetworkColor color = colors[index];
					int column = index % 4;
					int row = index / 4;
					int x = gridLeft + column * (COLOR_BUTTON_WIDTH_GRID + COLOR_GRID_GAP);
					int y = this.modalTop + 40 + row * (COLOR_BUTTON_HEIGHT_GRID + COLOR_GRID_GAP);
					UiCardButton button = new UiCardButton(
						x,
						y,
						COLOR_BUTTON_WIDTH_GRID,
						COLOR_BUTTON_HEIGHT_GRID,
						Component.literal("\u25A0").withColor(color.textRgb()),
						clicked -> this.sendColor(color)
					);
					button.setSelected(color == this.activeNetworkColor);
					button.setTooltipText(Component.translatable(color.translationKey()));
					this.addWidget(button);
				}
				this.addWidget(new UiIconButton(
					this.modalLeft + (COLOR_MODAL_WIDTH - MODAL_ICON_SIZE) / 2,
					this.modalTop + COLOR_MODAL_HEIGHT - 16 - MODAL_ICON_SIZE,
					MODAL_ICON_SIZE,
					UiTheme.ICON_CLOSE,
					Component.translatable("gui.dekubs_storage.manager.cancel"),
					button -> this.closeModal()
				));
			}
			case DELETE -> {
				int buttonY = this.modalTop + DELETE_MODAL_HEIGHT - 16 - MODAL_ICON_SIZE;
				int buttonX = this.modalLeft + (DELETE_MODAL_WIDTH - (2 * MODAL_ICON_SIZE + 8)) / 2;
				this.addWidget(new UiIconButton(
					buttonX,
					buttonY,
					MODAL_ICON_SIZE,
					UiTheme.ICON_CHECK,
					Component.translatable("gui.dekubs_storage.manager.delete_confirm"),
					button -> this.sendDelete()
				));
				this.addWidget(new UiIconButton(
					buttonX + MODAL_ICON_SIZE + 8,
					buttonY,
					MODAL_ICON_SIZE,
					UiTheme.ICON_CLOSE,
					Component.translatable("gui.dekubs_storage.manager.cancel"),
					button -> this.closeModal()
				));
			}
			case NONE -> {
			}
		}
	}

	private void sendListRequest(int requestedPage) {
		ClientPlayNetworking.send(new ManagerListRequestPayload(Math.max(0, requestedPage)));
	}

	public void requestRefresh() {
		this.sendListRequest(this.page);
	}

	public void acceptList(@Nullable ManagerListPayload payload) {
		if (payload == null) {
			return;
		}
		List<ManagerListPayload.ManagerEntry> incoming = payload.entries() == null ? List.of() : payload.entries();
		int newPage = Math.max(0, payload.page());
		int newTotalPages = Math.max(1, payload.totalPages());
		int newTotalEntries = Math.max(0, payload.totalEntries());
		this.statusError = null;
		if (this.page == newPage
			&& this.totalPages == newTotalPages
			&& this.totalEntries == newTotalEntries
			&& this.entries.equals(incoming)) {
			this.menu.setPage(this.page);
			return;
		}
		this.entries.clear();
		this.entries.addAll(incoming);
		this.page = newPage;
		this.totalPages = newTotalPages;
		this.totalEntries = newTotalEntries;
		this.menu.setPage(this.page);
		if (this.mode != Mode.NONE && this.activeNetworkId != null
			&& this.entries.stream().noneMatch(entry -> this.activeNetworkId.equals(entry.networkId()))) {
			this.mode = Mode.NONE;
		}
		this.rebuildWidgets();
	}

	public void acceptResult(@Nullable ManagerResultPayload payload) {
		if (payload == null) {
			return;
		}
		StorageError error = payload.error() == null ? StorageError.INVALID_REQUEST : payload.error();
		this.statusError = error == StorageError.NONE ? null : error;
	}

	private void changePage(int delta) {
		int target = this.page + delta;
		if (target < 0 || target >= this.totalPages) {
			return;
		}
		this.statusError = null;
		this.sendListRequest(target);
	}

	private void sendCreate() {
		this.statusError = null;
		ClientPlayNetworking.send(ManagerCreatePayload.INSTANCE);
	}

	private void openShare(ManagerListPayload.ManagerEntry entry) {
		if (this.minecraft == null) {
			return;
		}
		this.setScreen(new ShareManagementScreen(this, entry.networkId()));
	}

	private void openBlocks(ManagerListPayload.ManagerEntry entry) {
		if (this.minecraft == null) {
			return;
		}
		this.setScreen(new NetworkEndpointsScreen(this, entry.networkId()));
	}

	private void setScreen(Screen screen) {
		if (this.minecraft != null) {
			this.minecraft.gui.setScreen(screen);
		}
	}

	private void openRename(ManagerListPayload.ManagerEntry entry) {
		this.activeNetworkId = entry.networkId();
		this.activeNetworkName = this.displayName(entry);
		this.renameText = entry.name() == null ? "" : entry.name();
		this.mode = Mode.RENAME;
		this.statusError = null;
		this.rebuildWidgets();
	}

	private void openColor(ManagerListPayload.ManagerEntry entry) {
		this.activeNetworkId = entry.networkId();
		this.activeNetworkName = this.displayName(entry);
		this.activeNetworkColor = entry.color();
		this.mode = Mode.COLOR;
		this.statusError = null;
		this.rebuildWidgets();
	}

	private void openDelete(ManagerListPayload.ManagerEntry entry) {
		this.activeNetworkId = entry.networkId();
		this.activeNetworkName = this.displayName(entry);
		this.mode = Mode.DELETE;
		this.statusError = null;
		this.rebuildWidgets();
	}

	private void closeModal() {
		this.mode = Mode.NONE;
		this.activeNetworkId = null;
		this.statusError = null;
		this.rebuildWidgets();
	}

	private void sendRename() {
		if (this.activeNetworkId == null) {
			return;
		}
		String name = this.renameText == null ? "" : this.renameText.trim();
		UUID target = this.activeNetworkId;
		this.mode = Mode.NONE;
		this.activeNetworkId = null;
		this.statusError = null;
		ClientPlayNetworking.send(new RenameNetworkPayload(target, name));
		this.rebuildWidgets();
	}

	private void sendColor(NetworkColor color) {
		if (this.activeNetworkId == null) {
			return;
		}
		UUID target = this.activeNetworkId;
		this.mode = Mode.NONE;
		this.activeNetworkId = null;
		this.statusError = null;
		ClientPlayNetworking.send(new ManagerColorPayload(target, color));
		this.rebuildWidgets();
	}

	private void sendDelete() {
		if (this.activeNetworkId == null) {
			return;
		}
		UUID target = this.activeNetworkId;
		this.mode = Mode.NONE;
		this.activeNetworkId = null;
		this.statusError = null;
		ClientPlayNetworking.send(new ManagerDeletePayload(target));
		this.rebuildWidgets();
	}

	private String displayName(ManagerListPayload.ManagerEntry entry) {
		return entry.name() == null || entry.name().isEmpty()
			? Component.translatable(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY).getString()
			: entry.name();
	}

	@Override
	protected void extractPanelBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		UiDraw.panel(graphics, this.panelLeft, this.panelTop, PANEL_WIDTH, PANEL_HEIGHT);
		if (this.mode == Mode.NONE) {
			int to = Math.min(this.entries.size(), StorageHubLimits.MANAGER_PAGE_SIZE);
			for (int index = 0; index < to; index++) {
				int rowY = this.panelTop + ROW_START_Y + index * ROW_PITCH;
				int rowLeft = this.panelLeft + ROW_LEFT_PADDING;
				int rowWidth = PANEL_WIDTH - ROW_LEFT_PADDING - ROW_RIGHT_PADDING;
				UiDraw.card(graphics, rowLeft, rowY, rowWidth, ROW_HEIGHT);
				if (mouseX >= rowLeft && mouseX < rowLeft + rowWidth && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT) {
					graphics.fill(rowLeft + 3, rowY + 3, rowLeft + rowWidth - 3, rowY + ROW_HEIGHT - 3, UiTheme.CARD_HOVER);
				}
				ManagerListPayload.ManagerEntry entry = this.entries.get(index);
				int swatchX = rowLeft + 8;
				int swatchY = rowY + 8;
				graphics.fill(swatchX - 1, swatchY - 1, swatchX + 11, swatchY + 11, UiTheme.TEXT_DARK);
				graphics.fill(swatchX, swatchY, swatchX + 10, swatchY + 10, entry.color().argb());
			}
		} else {
			graphics.fill(0, 0, (int) Math.ceil(this.virtualWidth), (int) Math.ceil(this.virtualHeight), UiTheme.OVERLAY);
			UiDraw.panel(graphics, this.modalLeft, this.modalTop, this.modalWidth, this.modalHeight);
		}
	}

	@Override
	protected void extractPanelContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.text(this.font, this.title, this.panelLeft + ROW_LEFT_PADDING, this.panelTop + 12, UiTheme.TEXT, true);
		if (this.mode == Mode.NONE) {
			this.renderRows(graphics);
			if (this.statusError != null && this.statusError != StorageError.NONE) {
				graphics.centeredText(
					this.font,
					Component.translatable(this.statusError.translationKey()),
					this.panelLeft + PANEL_WIDTH / 2,
					this.panelTop + STATUS_Y,
					UiTheme.TEXT_ERROR
				);
			}
			if (this.totalEntries > 0 || this.totalPages > 1) {
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.page", this.page + 1, this.totalPages),
					this.panelLeft + PANEL_WIDTH / 2,
					this.panelTop + PAGE_LABEL_Y,
					UiTheme.TEXT_MUTED
				);
			}
		} else {
			this.renderModalText(graphics);
		}
	}

	private void renderRows(GuiGraphicsExtractor graphics) {
		if (this.entries.isEmpty()) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.manager.empty"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 48,
				UiTheme.TEXT_MUTED
			);
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.manager.empty_hint"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 64,
				UiTheme.TEXT_MUTED
			);
			return;
		}
		int to = Math.min(this.entries.size(), StorageHubLimits.MANAGER_PAGE_SIZE);
		int rowLeft = this.panelLeft + ROW_LEFT_PADDING;
		int rowRight = this.panelLeft + PANEL_WIDTH - ROW_RIGHT_PADDING;
		int textLeft = rowLeft + ROW_TEXT_LEFT_OFFSET;
		for (int index = 0; index < to; index++) {
			ManagerListPayload.ManagerEntry entry = this.entries.get(index);
			int reservedWidth = "owner".equals(entry.role()) ? this.ownerActionAreaWidth() : BLOCKS_BUTTON_WIDTH;
			int actionStart = rowRight - reservedWidth;
			int textRight = actionStart - 6;
			int textWidth = Math.max(20, textRight - textLeft);
			int rowY = this.panelTop + ROW_START_Y + index * ROW_PITCH;
			Component capacityText = Component.translatable(
				"gui.dekubs_storage.manager.capacity",
				formatLong(entry.stored()),
				formatLong(entry.capacity())
			);
			int capacityWidth = this.font.width(capacityText);
			int nameWidth = Math.max(0, textWidth - capacityWidth - 4);
			String name = this.font.plainSubstrByWidth(this.displayName(entry), nameWidth);
			graphics.text(
				this.font,
				Component.literal(name),
				textLeft,
				rowY + 5,
				UiTheme.TEXT,
				false
			);
			if (capacityWidth <= textWidth) {
				graphics.text(
					this.font,
					capacityText,
					textRight - capacityWidth,
					rowY + 5,
					UiTheme.TEXT_MUTED,
					false
				);
			}
			Component role = Component.translatable(
				"owner".equals(entry.role())
					? "gui.dekubs_storage.manager.role.owner"
					: "gui.dekubs_storage.manager.role.full"
			);
			Component info = Component.translatable(
				"gui.dekubs_storage.manager.info",
				role,
				entry.hubCount(),
				entry.diskCount()
			);
			String infoText = this.font.plainSubstrByWidth(info.getString(), textWidth);
			graphics.text(
				this.font,
				Component.literal(infoText),
				textLeft,
				rowY + 15,
				UiTheme.TEXT_MUTED,
				false
			);
		}
	}

	private void renderModalText(GuiGraphicsExtractor graphics) {
		switch (this.mode) {
			case RENAME -> {
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.rename_title"),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 12,
					UiTheme.TEXT
				);
				String target = this.font.plainSubstrByWidth(this.activeNetworkName, this.modalWidth - 32);
				graphics.centeredText(
					this.font,
					Component.literal(target),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 24,
					UiTheme.TEXT_MUTED
				);
			}
			case COLOR -> {
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.color_title"),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 12,
					UiTheme.TEXT
				);
				graphics.centeredText(
					this.font,
					Component.literal(this.font.plainSubstrByWidth(this.activeNetworkName, this.modalWidth - 32)),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 24,
					UiTheme.TEXT_MUTED
				);
			}
			case DELETE -> {
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.delete_title"),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 12,
					UiTheme.TEXT
				);
				graphics.centeredText(
					this.font,
					Component.literal(this.font.plainSubstrByWidth(this.activeNetworkName, this.modalWidth - 32)),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 26,
					UiTheme.TEXT_MUTED
				);
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.delete_warning"),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 44,
					UiTheme.TEXT_ERROR
				);
			}
			case NONE -> {
			}
		}
		if (this.statusError != null && this.statusError != StorageError.NONE) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.statusError.translationKey()),
				this.modalLeft + this.modalWidth / 2,
				this.modalTop + this.modalHeight - 42,
				UiTheme.TEXT_ERROR
			);
		}
	}

	private static String formatLong(long value) {
		return String.format(Locale.ROOT, "%,d", value);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (this.mode != Mode.NONE) {
			this.closeModal();
			return;
		}
		if (this.minecraft != null && this.minecraft.player != null) {
			this.minecraft.player.closeContainer();
		} else {
			super.onClose();
		}
	}
}
