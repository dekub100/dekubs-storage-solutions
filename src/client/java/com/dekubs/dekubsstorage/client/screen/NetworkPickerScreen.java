package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.client.screen.ui.UiButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiCardButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiDraw;
import com.dekubs.dekubsstorage.client.screen.ui.UiIconButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiTheme;
import com.dekubs.dekubsstorage.network.NetworkPickerEntry;
import com.dekubs.dekubsstorage.network.NetworkPickerListPayload;
import com.dekubs.dekubsstorage.network.NetworkPickerListRequestPayload;
import com.dekubs.dekubsstorage.network.PickerCreatePayload;
import com.dekubs.dekubsstorage.network.PickerDisconnectPayload;
import com.dekubs.dekubsstorage.network.PickerResultPayload;
import com.dekubs.dekubsstorage.network.PickerSelectPayload;
import com.dekubs.dekubsstorage.network.PickerTarget;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class NetworkPickerScreen extends ScaledPanelScreen {
	private static final int PANEL_WIDTH = 300;
	private static final int PANEL_HEIGHT = 350;
	private static final int ROW_START_Y = 48;
	private static final int ROW_PITCH = 28;
	private static final int ROW_HEIGHT = 24;
	private static final int ROW_WIDTH = PANEL_WIDTH - 28;
	private static final int STATUS_Y = 276;
	private static final int NAV_ROW_Y = 290;
	private static final int PAGE_LABEL_Y = 297;
	private static final int ACTION_ROW_Y = 318;
	private static final int NAV_SIZE = 22;

	private final PickerTarget target;
	private final BlockPos pos;
	private final int slot;
	private final @Nullable UUID boundNetwork;
	private final @Nullable String boundName;
	private final @Nullable Screen parent;
	private final List<NetworkPickerEntry> entries = new ArrayList<>();
	private int page;
	private int totalPages = 1;
	private int totalEntries;
	private @Nullable StorageError statusError;
	private boolean requestedList;
	private int panelLeft;
	private int panelTop;

	public NetworkPickerScreen(
		PickerTarget target,
		BlockPos pos,
		int slot,
		@Nullable UUID boundNetwork,
		@Nullable String boundName,
		@Nullable Screen parent
	) {
		super(Component.translatable("gui.dekubs_storage.picker.title"), PANEL_WIDTH, PANEL_HEIGHT);
		this.target = target;
		this.pos = pos == null ? BlockPos.ZERO : pos;
		this.slot = slot;
		this.boundNetwork = boundNetwork;
		this.boundName = boundName;
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.updateTransform();
		this.panelLeft = (int) Math.floor((this.virtualWidth - PANEL_WIDTH) / 2.0F);
		this.panelTop = (int) Math.floor((this.virtualHeight - PANEL_HEIGHT) / 2.0F);
		int to = Math.min(this.entries.size(), StorageHubLimits.PICKER_PAGE_SIZE);
		for (int index = 0; index < to; index++) {
			NetworkPickerEntry entry = this.entries.get(index);
			int rowY = this.panelTop + ROW_START_Y + index * ROW_PITCH;
			UiCardButton row = new UiCardButton(
				this.panelLeft + 14,
				rowY,
				ROW_WIDTH,
				ROW_HEIGHT,
				rowLabel(entry),
				button -> this.select(entry.networkId())
			);
			row.setSelected(this.boundNetwork != null && this.boundNetwork.equals(entry.networkId()));
			this.addWidget(row);
		}
		UiIconButton prev = this.addWidget(new UiIconButton(
			this.panelLeft + 14,
			this.panelTop + NAV_ROW_Y,
			NAV_SIZE,
			UiTheme.ICON_ARROW_LEFT,
			Component.translatable("gui.dekubs_storage.picker.prev"),
			button -> this.changePage(-1)
		));
		prev.active = this.page > 0;
		UiIconButton next = this.addWidget(new UiIconButton(
			this.panelLeft + PANEL_WIDTH - 14 - NAV_SIZE,
			this.panelTop + NAV_ROW_Y,
			NAV_SIZE,
			UiTheme.ICON_ARROW_RIGHT,
			Component.translatable("gui.dekubs_storage.picker.next"),
			button -> this.changePage(1)
		));
		next.active = this.page + 1 < this.totalPages;

		int gap = 6;
		Component createLabel = Component.translatable("gui.dekubs_storage.picker.create");
		Component disconnectLabel = Component.translatable("gui.dekubs_storage.picker.disconnect");
		Component doneLabel = Component.translatable("gui.dekubs_storage.picker.done");
		int createWidth = Math.max(48, this.font.width(createLabel) + 20);
		int disconnectWidth = Math.max(48, this.font.width(disconnectLabel) + 20);
		int doneWidth = Math.max(44, this.font.width(doneLabel) + 20);
		int actionRight = this.panelLeft + PANEL_WIDTH - 14;
		int actionCount = this.boundNetwork == null ? 2 : 3;
		int totalWidth = createWidth + doneWidth + (this.boundNetwork == null ? 0 : disconnectWidth) + gap * (actionCount - 1);
		int x = actionRight - totalWidth;
		this.addWidget(new UiButton(
			x,
			this.panelTop + ACTION_ROW_Y,
			createWidth,
			20,
			createLabel,
			button -> this.create()
		));
		x += createWidth + gap;
		if (this.boundNetwork != null) {
			this.addWidget(new UiButton(
				x,
				this.panelTop + ACTION_ROW_Y,
				disconnectWidth,
				20,
				disconnectLabel,
				button -> this.disconnect()
			));
			x += disconnectWidth + gap;
		}
		this.addWidget(new UiButton(
			x,
			this.panelTop + ACTION_ROW_Y,
			doneWidth,
			20,
			doneLabel,
			button -> this.onClose()
		));

		if (!this.requestedList) {
			this.requestedList = true;
			this.sendListRequest(0);
		}
	}

	private static Component rowLabel(NetworkPickerEntry entry) {
		Component name = entry.name() == null || entry.name().isEmpty()
			? Component.translatable(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY)
			: Component.literal(entry.name());
		Component role = Component.translatable(
			"owner".equals(entry.role())
				? "gui.dekubs_storage.picker.role.owner"
				: "gui.dekubs_storage.picker.role.full"
		);
		return Component.empty()
			.append(NetworkNameCache.swatch(entry.color()))
			.append(" ")
			.append(name)
			.append(" (")
			.append(role)
			.append(")");
	}

	public void acceptList(@Nullable NetworkPickerListPayload payload) {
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
		this.statusError = null;
		this.rebuildWidgets();
	}

	public void acceptResult(@Nullable PickerResultPayload payload) {
		if (payload == null) {
			return;
		}
		StorageError error = payload.error() == null ? StorageError.INVALID_REQUEST : payload.error();
		this.statusError = error == StorageError.NONE ? null : error;
	}

	public void requestRefresh() {
		this.sendListRequest(this.page);
	}

	private void sendListRequest(int requestedPage) {
		ClientPlayNetworking.send(new NetworkPickerListRequestPayload(Math.max(0, requestedPage)));
	}

	private void changePage(int delta) {
		int targetPage = this.page + delta;
		if (targetPage < 0 || targetPage >= this.totalPages) {
			return;
		}
		this.statusError = null;
		this.sendListRequest(targetPage);
	}

	private void select(UUID networkId) {
		this.statusError = null;
		ClientPlayNetworking.send(new PickerSelectPayload(this.target, this.pos, this.slot, networkId));
	}

	private void create() {
		this.statusError = null;
		ClientPlayNetworking.send(new PickerCreatePayload(this.target, this.pos, this.slot));
	}

	private void disconnect() {
		this.statusError = null;
		ClientPlayNetworking.send(new PickerDisconnectPayload(this.target, this.pos, this.slot));
	}

	@Override
	protected void extractPanelBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		UiDraw.panel(graphics, this.panelLeft, this.panelTop, PANEL_WIDTH, PANEL_HEIGHT);
	}

	@Override
	protected void extractPanelContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		graphics.text(this.font, this.title, this.panelLeft + 14, this.panelTop + 12, UiTheme.TEXT, true);
		Component current = this.boundNetwork == null
			? Component.translatable("gui.dekubs_storage.not_connected")
			: Component.empty()
				.append(NetworkNameCache.swatch(NetworkNameCache.color(this.boundNetwork, null)))
				.append(" ")
				.append(Component.translatable(
					"gui.dekubs_storage.network_name",
					NetworkNameCache.displayName(this.boundNetwork, this.boundName)
				));
		graphics.text(
			this.font,
			GuiText.fit(current, this.font, PANEL_WIDTH - 28),
			this.panelLeft + 14,
			this.panelTop + 28,
			UiTheme.TEXT_MUTED,
			false
		);
		if (this.entries.isEmpty()) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.picker.empty"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 30,
				UiTheme.TEXT_MUTED
			);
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
		if (this.totalEntries > 0) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.picker.page", this.page + 1, this.totalPages),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + PAGE_LABEL_Y,
				UiTheme.TEXT_MUTED
			);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			if (this.parent != null) {
				this.minecraft.gui.setScreen(this.parent);
			} else {
				super.onClose();
			}
		}
	}
}
