package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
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
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class NetworkManagerScreen extends Screen implements MenuAccess<NetworkManagerMenu> {
	private enum Mode {
		NONE,
		RENAME,
		COLOR,
		DELETE
	}

	private static final int PANEL_WIDTH = 340;
	private static final int PANEL_HEIGHT = 264;
	private static final int ROW_START_Y = 36;
	private static final int ROW_PITCH = 23;
	private static final int ROW_HEIGHT = 21;
	private static final int ROW_ACTION_Y_OFFSET = 2;
	private static final int ACTION_BUTTON_HEIGHT = 16;
	private static final int RENAME_BUTTON_WIDTH = 44;
	private static final int COLOR_BUTTON_WIDTH = 38;
	private static final int DELETE_BUTTON_WIDTH = 38;
	private static final int ACTION_GAP = 4;
	private static final int ROW_TEXT_LEFT = 28;
	private static final int ROW_TEXT_RIGHT = PANEL_WIDTH - 10 - (RENAME_BUTTON_WIDTH + COLOR_BUTTON_WIDTH + DELETE_BUTTON_WIDTH + 2 * ACTION_GAP);
	private static final int CREATE_BUTTON_WIDTH = 104;
	private static final int CREATE_BUTTON_HEIGHT = 18;
	private static final int FOOTER_Y = 238;
	private static final int PAGE_Y = 244;
	private static final int STATUS_Y = 224;
	private static final int NAV_BUTTON_SIZE = 18;
	private static final int DONE_BUTTON_WIDTH = 54;
	private static final int RENAME_MODAL_WIDTH = 240;
	private static final int RENAME_MODAL_HEIGHT = 104;
	private static final int COLOR_MODAL_WIDTH = 228;
	private static final int COLOR_MODAL_HEIGHT = 174;
	private static final int DELETE_MODAL_WIDTH = 260;
	private static final int DELETE_MODAL_HEIGHT = 96;
	private static final int COLOR_BUTTON_WIDTH_GRID = 48;
	private static final int COLOR_BUTTON_HEIGHT_GRID = 22;
	private static final int COLOR_GRID_GAP = 4;
	private static final int LABEL_COLOR = 0xFF404040;
	private static final int MUTED_COLOR = 0xFF606060;
	private static final int ERROR_COLOR = 0xFFAA0000;
	private static final int PANEL_COLOR = 0xFFC6C6C6;
	private static final int PANEL_LIGHT = 0xFFFFFFFF;
	private static final int PANEL_SHADOW = 0xFF555555;
	private static final int PANEL_BORDER = 0xFF1E1E1E;
	private static final int ROW_LINE_COLOR = 0xFFB0B0B0;
	private static final int ROW_SWATCH_BORDER = 0xFF404040;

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
	private String renameText = "";
	private int modalLeft;
	private int modalTop;
	private int modalWidth;
	private int modalHeight;
	private EditBox renameField;

	public NetworkManagerScreen(NetworkManagerMenu menu, net.minecraft.world.entity.player.Inventory inventory, Component title) {
		super(title);
		this.menu = menu;
	}

	@Override
	public NetworkManagerMenu getMenu() {
		return this.menu;
	}

	@Override
	protected void init() {
		this.panelLeft = (this.width - PANEL_WIDTH) / 2;
		this.panelTop = (this.height - PANEL_HEIGHT) / 2;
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

	private void addNormalWidgets() {
		int rightEdge = this.panelLeft + PANEL_WIDTH - 10;
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.manager.create"),
			button -> this.sendCreate()
		).bounds(
			rightEdge - CREATE_BUTTON_WIDTH,
			this.panelTop + 8,
			CREATE_BUTTON_WIDTH,
			CREATE_BUTTON_HEIGHT
		).build());

		int from = this.page * StorageHubLimits.MANAGER_PAGE_SIZE;
		int to = Math.min(from + StorageHubLimits.MANAGER_PAGE_SIZE, this.entries.size());
		for (int index = from; index < to; index++) {
			ManagerListPayload.ManagerEntry entry = this.entries.get(index);
			if (!"owner".equals(entry.role())) {
				continue;
			}
			int rowY = this.panelTop + ROW_START_Y + (index - from) * ROW_PITCH + ROW_ACTION_Y_OFFSET;
			int buttonX = rightEdge - (RENAME_BUTTON_WIDTH + COLOR_BUTTON_WIDTH + DELETE_BUTTON_WIDTH + 2 * ACTION_GAP);
			this.addRenderableWidget(Button.builder(
				Component.translatable("gui.dekubs_storage.manager.rename"),
				button -> this.openRename(entry)
			).bounds(buttonX, rowY, RENAME_BUTTON_WIDTH, ACTION_BUTTON_HEIGHT).build());
			buttonX += RENAME_BUTTON_WIDTH + ACTION_GAP;
			this.addRenderableWidget(Button.builder(
				Component.translatable("gui.dekubs_storage.manager.color"),
				button -> this.openColor(entry)
			).bounds(buttonX, rowY, COLOR_BUTTON_WIDTH, ACTION_BUTTON_HEIGHT).build());
			buttonX += COLOR_BUTTON_WIDTH + ACTION_GAP;
			this.addRenderableWidget(Button.builder(
				Component.translatable("gui.dekubs_storage.manager.delete"),
				button -> this.openDelete(entry)
			).bounds(buttonX, rowY, DELETE_BUTTON_WIDTH, ACTION_BUTTON_HEIGHT).build());
		}

		Button prev = this.addRenderableWidget(Button.builder(
			Component.literal("<"),
			button -> this.changePage(-1)
		).bounds(this.panelLeft + 10, this.panelTop + FOOTER_Y, NAV_BUTTON_SIZE, NAV_BUTTON_SIZE).build());
		prev.active = this.page > 0;
		Button next = this.addRenderableWidget(Button.builder(
			Component.literal(">"),
			button -> this.changePage(1)
		).bounds(this.panelLeft + 10 + NAV_BUTTON_SIZE + 4, this.panelTop + FOOTER_Y, NAV_BUTTON_SIZE, NAV_BUTTON_SIZE).build());
		next.active = this.page + 1 < this.totalPages;
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.manager.done"),
			button -> this.onClose()
		).bounds(rightEdge - DONE_BUTTON_WIDTH, this.panelTop + FOOTER_Y, DONE_BUTTON_WIDTH, NAV_BUTTON_SIZE).build());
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
		this.modalLeft = (this.width - this.modalWidth) / 2;
		this.modalTop = (this.height - this.modalHeight) / 2;
		switch (this.mode) {
			case RENAME -> {
				this.renameField = new EditBox(
					this.font,
					this.modalLeft + 10,
					this.modalTop + 32,
					this.modalWidth - 20,
					18,
					Component.translatable("gui.dekubs_storage.manager.rename_title")
				);
				this.renameField.setMaxLength(NetworkRecord.MAX_NAME_LENGTH);
				this.renameField.setHint(Component.translatable("gui.dekubs_storage.manager.rename_hint"));
				this.renameField.setValue(this.renameText);
				this.renameField.setResponder(value -> this.renameText = value);
				this.addRenderableWidget(this.renameField);
				this.addRenderableWidget(Button.builder(
					Component.translatable("gui.dekubs_storage.manager.rename_save"),
					button -> this.sendRename()
				).bounds(this.modalLeft + 46, this.modalTop + 64, 68, 18).build());
				this.addRenderableWidget(Button.builder(
					Component.translatable("gui.dekubs_storage.manager.cancel"),
					button -> this.closeModal()
				).bounds(this.modalLeft + 126, this.modalTop + 64, 68, 18).build());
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
					int y = this.modalTop + 30 + row * (COLOR_BUTTON_HEIGHT_GRID + COLOR_GRID_GAP);
					this.addRenderableWidget(Button.builder(
						Component.literal("\u25A0").withColor(color.rgb()),
						button -> this.sendColor(color)
					).bounds(x, y, COLOR_BUTTON_WIDTH_GRID, COLOR_BUTTON_HEIGHT_GRID).build());
				}
				this.addRenderableWidget(Button.builder(
					Component.translatable("gui.dekubs_storage.manager.cancel"),
					button -> this.closeModal()
				).bounds(
					this.modalLeft + (COLOR_MODAL_WIDTH - 68) / 2,
					this.modalTop + COLOR_MODAL_HEIGHT - 28,
					68,
					18
				).build());
			}
			case DELETE -> {
				this.addRenderableWidget(Button.builder(
					Component.translatable("gui.dekubs_storage.manager.delete_confirm"),
					button -> this.sendDelete()
				).bounds(this.modalLeft + 62, this.modalTop + 60, 62, 18).build());
				this.addRenderableWidget(Button.builder(
					Component.translatable("gui.dekubs_storage.manager.cancel"),
					button -> this.closeModal()
				).bounds(this.modalLeft + 136, this.modalTop + 60, 62, 18).build());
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
		this.entries.clear();
		if (payload.entries() != null) {
			this.entries.addAll(payload.entries());
		}
		this.page = Math.max(0, payload.page());
		this.totalPages = Math.max(1, payload.totalPages());
		this.totalEntries = Math.max(0, payload.totalEntries());
		this.menu.setPage(this.page);
		this.statusError = null;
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
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.extractTransparentBackground(graphics);
		int left = this.panelLeft;
		int top = this.panelTop;
		int right = left + PANEL_WIDTH;
		int bottom = top + PANEL_HEIGHT;
		graphics.fill(left - 2, top - 2, right + 2, bottom + 2, PANEL_BORDER);
		graphics.fill(left, top, right, bottom, PANEL_COLOR);
		graphics.fill(left, top, right, top + 2, PANEL_LIGHT);
		graphics.fill(left, top, left + 2, bottom, PANEL_LIGHT);
		graphics.fill(left, bottom - 2, right, bottom, PANEL_SHADOW);
		graphics.fill(right - 2, top, right, bottom, PANEL_SHADOW);
		graphics.fill(left + 2, top + 29, right - 2, top + 30, PANEL_SHADOW);
		if (this.mode != Mode.NONE) {
			graphics.fill(0, 0, this.width, this.height, 0x66000000);
			int mRight = this.modalLeft + this.modalWidth;
			int mBottom = this.modalTop + this.modalHeight;
			graphics.fill(this.modalLeft - 2, this.modalTop - 2, mRight + 2, mBottom + 2, PANEL_BORDER);
			graphics.fill(this.modalLeft, this.modalTop, mRight, mBottom, PANEL_COLOR);
			graphics.fill(this.modalLeft, this.modalTop, mRight, this.modalTop + 2, PANEL_LIGHT);
			graphics.fill(this.modalLeft, this.modalTop, this.modalLeft + 2, mBottom, PANEL_LIGHT);
			graphics.fill(this.modalLeft, mBottom - 2, mRight, mBottom, PANEL_SHADOW);
			graphics.fill(mRight - 2, this.modalTop, mRight, mBottom, PANEL_SHADOW);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		graphics.text(this.font, this.title, this.panelLeft + 12, this.panelTop + 11, LABEL_COLOR, false);
		if (this.mode == Mode.NONE) {
			this.renderRows(graphics);
			if (this.statusError != null && this.statusError != StorageError.NONE) {
				graphics.centeredText(
					this.font,
					Component.translatable(this.statusError.translationKey()),
					this.panelLeft + PANEL_WIDTH / 2,
					this.panelTop + STATUS_Y,
					ERROR_COLOR
				);
			}
			if (this.totalEntries > 0 || this.totalPages > 1) {
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.page", this.page + 1, this.totalPages),
					this.panelLeft + PANEL_WIDTH / 2,
					this.panelTop + PAGE_Y,
					LABEL_COLOR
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
				MUTED_COLOR
			);
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.manager.empty_hint"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 64,
				MUTED_COLOR
			);
			return;
		}
		int from = this.page * StorageHubLimits.MANAGER_PAGE_SIZE;
		int to = Math.min(from + StorageHubLimits.MANAGER_PAGE_SIZE, this.entries.size());
		for (int index = from; index < to; index++) {
			ManagerListPayload.ManagerEntry entry = this.entries.get(index);
			int rowOffset = (index - from) * ROW_PITCH;
			int rowY = this.panelTop + ROW_START_Y + rowOffset;
			if (index > from) {
				graphics.fill(
					this.panelLeft + 8,
					rowY - 1,
					this.panelLeft + PANEL_WIDTH - 8,
					rowY,
					ROW_LINE_COLOR
				);
			}
			int swatchX = this.panelLeft + 12;
			int swatchY = rowY + 6;
			graphics.fill(swatchX - 1, swatchY - 1, swatchX + 11, swatchY + 11, ROW_SWATCH_BORDER);
			graphics.fill(swatchX, swatchY, swatchX + 10, swatchY + 10, entry.color().argb());

			int textWidth = Math.max(20, ROW_TEXT_RIGHT - ROW_TEXT_LEFT);
			Component capacityText = Component.translatable(
				"gui.dekubs_storage.manager.capacity",
				formatLong(entry.stored()),
				formatLong(entry.capacity())
			);
			String capacityString = capacityText.getString();
			int capacityWidth = this.font.width(capacityString);
			int nameWidth = Math.max(0, textWidth - capacityWidth - 4);
			String name = this.font.plainSubstrByWidth(this.displayName(entry), nameWidth);
			graphics.text(
				this.font,
				Component.literal(name),
				this.panelLeft + ROW_TEXT_LEFT,
				rowY + 2,
				LABEL_COLOR,
				false
			);
			graphics.text(
				this.font,
				capacityText,
				this.panelLeft + ROW_TEXT_RIGHT - capacityWidth,
				rowY + 2,
				LABEL_COLOR,
				false
			);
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
				this.panelLeft + ROW_TEXT_LEFT,
				rowY + 11,
				MUTED_COLOR,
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
					LABEL_COLOR
				);
				String target = this.font.plainSubstrByWidth(this.activeNetworkName, this.modalWidth - 20);
				graphics.centeredText(
					this.font,
					Component.literal(target),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 20,
					MUTED_COLOR
				);
			}
			case COLOR -> {
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.color_title"),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 10,
					LABEL_COLOR
				);
				graphics.centeredText(
					this.font,
					Component.literal(this.font.plainSubstrByWidth(this.activeNetworkName, this.modalWidth - 20)),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 19,
					MUTED_COLOR
				);
			}
			case DELETE -> {
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.delete_title"),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 12,
					LABEL_COLOR
				);
				graphics.centeredText(
					this.font,
					Component.literal(this.font.plainSubstrByWidth(this.activeNetworkName, this.modalWidth - 20)),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 24,
					MUTED_COLOR
				);
				graphics.centeredText(
					this.font,
					Component.translatable("gui.dekubs_storage.manager.delete_warning"),
					this.modalLeft + this.modalWidth / 2,
					this.modalTop + 38,
					ERROR_COLOR
				);
			}
			case NONE -> {
			}
		}
		if (this.statusError != null && this.statusError != StorageError.NONE) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.statusError.translationKey()),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + STATUS_Y,
				ERROR_COLOR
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
