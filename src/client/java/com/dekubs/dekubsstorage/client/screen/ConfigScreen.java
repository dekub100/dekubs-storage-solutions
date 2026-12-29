package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.SyncedServerConfig;
import com.dekubs.dekubsstorage.config.ClientConfig;
import com.dekubs.dekubsstorage.config.ServerConfig;
import com.dekubs.dekubsstorage.network.ServerConfigRequestPayload;
import com.dekubs.dekubsstorage.network.ServerConfigSync;
import com.dekubs.dekubsstorage.network.ServerConfigUpdatePayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class ConfigScreen extends Screen {
	private static final int PANEL_WIDTH = 260;
	private static final int PANEL_HEIGHT = 232;
	private static final int LABEL_X = 14;
	private static final int CONTROL_X = 140;
	private static final int CONTROL_WIDTH = 96;
	private static final int FIELD_WIDTH = 60;
	private static final int ROW_HEIGHT = 22;
	private static final int TITLE_Y = 10;
	private static final int CLIENT_HEADER_Y = 26;
	private static final int CLIENT_FIRST_ROW_Y = 40;
	private static final int SERVER_HEADER_Y = 90;
	private static final int SERVER_FIRST_ROW_Y = 104;
	private static final int NOTE_Y = 176;
	private static final int BUTTON_Y = 202;
	private static final int LABEL_COLOR = 0xFF404040;
	private static final int MUTED_COLOR = 0xFF606060;
	private static final int ERROR_COLOR = 0xFFAA0000;

	private final Screen parent;
	private int panelLeft;
	private int panelTop;
	private EditBox maxSharedField;
	private Button liveRefreshButton;
	private EditBox intervalField;
	private Button rememberSortButton;
	private Button soundsButton;
	private boolean localMode;
	private boolean canEditServer;
	private int maxSharedPlayers;
	private boolean liveRefreshEnabled;
	private int liveRefreshIntervalTicks;
	private boolean rememberSortMode;
	private boolean soundsEnabled;
	private boolean requested;
	private @Nullable String errorText;

	public ConfigScreen(Screen parent) {
		super(Component.translatable("gui.dekubs_storage.config.title"));
		this.parent = parent;
		ClientConfig clientConfig = ClientConfig.get();
		this.rememberSortMode = clientConfig.rememberSortMode();
		this.soundsEnabled = clientConfig.soundsEnabled();
		Minecraft client = Minecraft.getInstance();
		this.localMode = client == null || client.getConnection() == null || client.hasSingleplayerServer();
		if (this.localMode) {
			ServerConfig serverConfig = ServerConfig.get();
			this.maxSharedPlayers = serverConfig.maxSharedPlayers();
			this.liveRefreshEnabled = serverConfig.liveRefreshEnabled();
			this.liveRefreshIntervalTicks = serverConfig.liveRefreshIntervalTicks();
			this.canEditServer = true;
		} else {
			this.maxSharedPlayers = SyncedServerConfig.maxSharedPlayers();
			this.liveRefreshEnabled = SyncedServerConfig.liveRefreshEnabled();
			this.liveRefreshIntervalTicks = SyncedServerConfig.liveRefreshIntervalTicks();
			this.canEditServer = SyncedServerConfig.canEditServerConfig();
		}
	}

	public void acceptServerConfig() {
		if (this.localMode) {
			return;
		}
		this.maxSharedPlayers = SyncedServerConfig.maxSharedPlayers();
		this.liveRefreshEnabled = SyncedServerConfig.liveRefreshEnabled();
		this.liveRefreshIntervalTicks = SyncedServerConfig.liveRefreshIntervalTicks();
		this.canEditServer = SyncedServerConfig.canEditServerConfig();
		this.rebuildWidgets();
	}

	@Override
	protected void init() {
		this.panelLeft = (this.width - PANEL_WIDTH) / 2;
		this.panelTop = (this.height - PANEL_HEIGHT) / 2;
		if (!this.localMode && !this.requested) {
			this.requested = true;
			ClientPlayNetworking.send(ServerConfigRequestPayload.INSTANCE);
		}

		this.rememberSortButton = this.addRenderableWidget(Button.builder(
			this.toggleLabel(this.rememberSortMode),
			button -> {
				this.rememberSortMode = !this.rememberSortMode;
				button.setMessage(this.toggleLabel(this.rememberSortMode));
			}
		).bounds(
			this.panelLeft + CONTROL_X,
			this.panelTop + CLIENT_FIRST_ROW_Y,
			CONTROL_WIDTH,
			20
		).build());

		this.soundsButton = this.addRenderableWidget(Button.builder(
			this.toggleLabel(this.soundsEnabled),
			button -> {
				this.soundsEnabled = !this.soundsEnabled;
				button.setMessage(this.toggleLabel(this.soundsEnabled));
			}
		).bounds(
			this.panelLeft + CONTROL_X,
			this.panelTop + CLIENT_FIRST_ROW_Y + ROW_HEIGHT,
			CONTROL_WIDTH,
			20
		).build());

		this.maxSharedField = new EditBox(
			this.font,
			this.panelLeft + CONTROL_X,
			this.panelTop + SERVER_FIRST_ROW_Y,
			FIELD_WIDTH,
			18,
			Component.translatable("gui.dekubs_storage.config.max_shared")
		);
		this.maxSharedField.setMaxLength(3);
		this.maxSharedField.setValue(Integer.toString(this.maxSharedPlayers));
		this.maxSharedField.setEditable(this.canEditServer);
		this.addRenderableWidget(this.maxSharedField);

		this.liveRefreshButton = this.addRenderableWidget(Button.builder(
			this.toggleLabel(this.liveRefreshEnabled),
			button -> {
				this.liveRefreshEnabled = !this.liveRefreshEnabled;
				button.setMessage(this.toggleLabel(this.liveRefreshEnabled));
			}
		).bounds(
			this.panelLeft + CONTROL_X,
			this.panelTop + SERVER_FIRST_ROW_Y + ROW_HEIGHT,
			CONTROL_WIDTH,
			20
		).build());
		this.liveRefreshButton.active = this.canEditServer;

		this.intervalField = new EditBox(
			this.font,
			this.panelLeft + CONTROL_X,
			this.panelTop + SERVER_FIRST_ROW_Y + 2 * ROW_HEIGHT,
			FIELD_WIDTH,
			18,
			Component.translatable("gui.dekubs_storage.config.live_refresh_interval")
		);
		this.intervalField.setMaxLength(3);
		this.intervalField.setValue(Integer.toString(this.liveRefreshIntervalTicks));
		this.intervalField.setEditable(this.canEditServer);
		this.addRenderableWidget(this.intervalField);

		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.config.save"),
			button -> this.saveAndClose()
		).bounds(this.panelLeft + 56, this.panelTop + BUTTON_Y, 70, 20).build());
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.config.cancel"),
			button -> this.onClose()
		).bounds(this.panelLeft + 134, this.panelTop + BUTTON_Y, 70, 20).build());
	}

	private Component toggleLabel(boolean enabled) {
		return Component.translatable(enabled ? "gui.dekubs_storage.config.on" : "gui.dekubs_storage.config.off");
	}

	private void saveAndClose() {
		int maxShared = this.maxSharedPlayers;
		int interval = this.liveRefreshIntervalTicks;
		if (this.canEditServer) {
			try {
				maxShared = Integer.parseInt(this.maxSharedField.getValue().trim());
				interval = Integer.parseInt(this.intervalField.getValue().trim());
			} catch (NumberFormatException exception) {
				this.errorText = "gui.dekubs_storage.config.invalid";
				return;
			}
			if (maxShared < ServerConfig.MIN_SHARED_PLAYERS
				|| maxShared > ServerConfig.MAX_SHARED_PLAYERS
				|| interval < ServerConfig.MIN_LIVE_REFRESH_INTERVAL_TICKS
				|| interval > ServerConfig.MAX_LIVE_REFRESH_INTERVAL_TICKS) {
				this.errorText = "gui.dekubs_storage.config.invalid";
				return;
			}
		}
		ClientConfig clientConfig = ClientConfig.get();
		clientConfig.setSoundsEnabled(this.soundsEnabled);
		clientConfig.setRememberSortMode(this.rememberSortMode);
		clientConfig.save();
		if (this.canEditServer) {
			this.maxSharedPlayers = maxShared;
			this.liveRefreshIntervalTicks = interval;
			if (this.localMode) {
				ServerConfig config = ServerConfig.get();
				config.setMaxSharedPlayers(maxShared);
				config.setLiveRefreshEnabled(this.liveRefreshEnabled);
				config.setLiveRefreshIntervalTicks(interval);
				config.save();
				IntegratedServer server = this.minecraft == null ? null : this.minecraft.getSingleplayerServer();
				if (server != null) {
					server.execute(() -> {
						ServerConfig.reload();
						ServerConfigSync.broadcast(server);
					});
				} else {
					ServerConfig.reload();
				}
			} else {
				ClientPlayNetworking.send(new ServerConfigUpdatePayload(
					maxShared,
					this.liveRefreshEnabled,
					interval
				));
			}
		}
		this.onClose();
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
		graphics.text(this.font, this.title, this.panelLeft + LABEL_X, this.panelTop + TITLE_Y, LABEL_COLOR, false);
		int labelX = this.panelLeft + LABEL_X;
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.client_section"),
			labelX,
			this.panelTop + CLIENT_HEADER_Y,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.remember_sort"),
			labelX,
			this.panelTop + CLIENT_FIRST_ROW_Y + 5,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.sounds"),
			labelX,
			this.panelTop + CLIENT_FIRST_ROW_Y + ROW_HEIGHT + 5,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.server_section"),
			labelX,
			this.panelTop + SERVER_HEADER_Y,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.max_shared"),
			labelX,
			this.panelTop + SERVER_FIRST_ROW_Y + 5,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.live_refresh"),
			labelX,
			this.panelTop + SERVER_FIRST_ROW_Y + ROW_HEIGHT + 5,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.live_refresh_interval"),
			labelX,
			this.panelTop + SERVER_FIRST_ROW_Y + 2 * ROW_HEIGHT + 5,
			LABEL_COLOR,
			false
		);
		if (!this.localMode && !this.canEditServer) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.config.server_read_only"),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + NOTE_Y,
				MUTED_COLOR
			);
		}
		if (this.errorText != null) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.errorText),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + NOTE_Y,
				ERROR_COLOR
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
			this.minecraft.gui.setScreen(this.parent);
		}
	}
}
