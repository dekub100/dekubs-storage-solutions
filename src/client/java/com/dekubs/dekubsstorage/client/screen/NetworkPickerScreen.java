package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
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
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class NetworkPickerScreen extends Screen {
	private static final int PANEL_WIDTH = 244;
	private static final int PANEL_HEIGHT = 270;
	private static final int ROW_START_Y = 48;
	private static final int ROW_PITCH = 20;
	private static final int ROW_BUTTON_HEIGHT = 18;
	private static final int ROW_BUTTON_WIDTH = 220;
	private static final int NAV_Y = 222;
	private static final int ACTION_Y = 244;
	private static final int ACTION_BUTTON_WIDTH = 70;
	private static final int STATUS_Y = 214;
	private static final int PAGE_LABEL_Y = 228;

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
		super(Component.translatable("gui.dekubs_storage.picker.title"));
		this.target = target;
		this.pos = pos == null ? BlockPos.ZERO : pos;
		this.slot = slot;
		this.boundNetwork = boundNetwork;
		this.boundName = boundName;
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.panelLeft = (this.width - PANEL_WIDTH) / 2;
		this.panelTop = (this.height - PANEL_HEIGHT) / 2;
		int from = 0;
		int to = Math.min(this.entries.size(), StorageHubLimits.PICKER_PAGE_SIZE);
		for (int index = from; index < to; index++) {
			NetworkPickerEntry entry = this.entries.get(index);
			int rowY = this.panelTop + ROW_START_Y + (index - from) * ROW_PITCH;
			this.addRenderableWidget(Button.builder(
				rowLabel(entry),
				button -> this.select(entry.networkId())
			).bounds(this.panelLeft + 12, rowY, ROW_BUTTON_WIDTH, ROW_BUTTON_HEIGHT).build());
		}
		Button prev = this.addRenderableWidget(Button.builder(
			Component.literal("<"),
			button -> this.changePage(-1)
		).bounds(this.panelLeft + 12, this.panelTop + NAV_Y, 18, 18).build());
		Button next = this.addRenderableWidget(Button.builder(
			Component.literal(">"),
			button -> this.changePage(1)
		).bounds(this.panelLeft + 32, this.panelTop + NAV_Y, 18, 18).build());
		prev.active = this.page > 0;
		next.active = this.page + 1 < this.totalPages;

		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.picker.create"),
			button -> this.create()
		).bounds(this.panelLeft + 12, this.panelTop + ACTION_Y, ACTION_BUTTON_WIDTH, 18).build());
		if (this.boundNetwork != null) {
			this.addRenderableWidget(Button.builder(
				Component.translatable("gui.dekubs_storage.picker.disconnect"),
				button -> this.disconnect()
			).bounds(this.panelLeft + 12 + ACTION_BUTTON_WIDTH + 5, this.panelTop + ACTION_Y, ACTION_BUTTON_WIDTH, 18).build());
		}
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.picker.done"),
			button -> this.onClose()
		).bounds(this.panelLeft + 12 + 2 * (ACTION_BUTTON_WIDTH + 5), this.panelTop + ACTION_Y, ACTION_BUTTON_WIDTH, 18).build());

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
		Component current = this.boundNetwork == null
			? Component.translatable("gui.dekubs_storage.not_connected")
			: Component.empty()
				.append(NetworkNameCache.swatch(NetworkNameCache.color(this.boundNetwork, null)))
				.append(" ")
				.append(Component.translatable(
					"gui.dekubs_storage.network_name",
					NetworkNameCache.displayName(this.boundNetwork, this.boundName)
				));
		graphics.text(this.font, current, this.panelLeft + 12, this.panelTop + 28, 0xFF404040, false);
		if (this.entries.isEmpty()) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.picker.empty"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + ROW_START_Y + 30,
				0xFF606060
			);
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
		if (this.totalEntries > 0) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.picker.page", this.page + 1, this.totalPages),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + PAGE_LABEL_Y,
				0xFF404040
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
