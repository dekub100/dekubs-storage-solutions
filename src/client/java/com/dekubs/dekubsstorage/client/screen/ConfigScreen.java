package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.SyncedServerConfig;
import com.dekubs.dekubsstorage.client.screen.ui.UiButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiDraw;
import com.dekubs.dekubsstorage.client.screen.ui.UiTextField;
import com.dekubs.dekubsstorage.client.screen.ui.UiTheme;
import com.dekubs.dekubsstorage.config.ClientConfig;
import com.dekubs.dekubsstorage.config.ServerConfig;
import com.dekubs.dekubsstorage.network.ServerConfigRequestPayload;
import com.dekubs.dekubsstorage.network.ServerConfigSync;
import com.dekubs.dekubsstorage.network.ServerConfigUpdatePayload;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class ConfigScreen extends Screen {
	private enum EntryType {
		HEADING,
		NOTE,
		SETTING
	}

	private enum SettingKey {
		REMEMBER_SORT,
		SOUNDS,
		MAX_SHARED,
		LIVE_REFRESH,
		LIVE_INTERVAL
	}

	private record ListEntry(EntryType type, @Nullable SettingKey key, int height, Component title) {
	}

	private record PositionedEntry(ListEntry entry, int top) {
	}

	private static final int HEADER_HEIGHT = 34;
	private static final int FOOTER_HEIGHT = 42;
	private static final int HEADER_TITLE_X = 16;
	private static final int HEADER_TITLE_Y = 12;
	private static final int BODY_PADDING_X = 20;
	private static final int BODY_PADDING_Y = 4;
	private static final int CONTROL_WIDTH = 84;
	private static final int TEXT_FIELD_WIDTH = 72;
	private static final int CONTROL_HEIGHT = 20;
	private static final int TEXT_FIELD_HEIGHT = 22;
	private static final int SECTION_HEIGHT = 28;
	private static final int NOTE_HEIGHT = 20;
	private static final int SETTING_HEIGHT = 42;
	private static final int FOOTER_MARGIN = 16;
	private static final int SAVE_WIDTH = 70;
	private static final int EXIT_WIDTH = 140;
	private static final int FOOTER_BUTTON_GAP = 8;

	private final Screen parent;
	private final List<ListEntry> entries = new ArrayList<>();
	private final List<PositionedEntry> positioned = new ArrayList<>();
	private UiTextField searchField;
	private boolean initializing;
	private boolean focusSearchAfterRebuild;
	private int scrollIndex;
	private boolean localMode;
	private boolean canEditServer;
	private int maxSharedPlayers;
	private boolean liveRefreshEnabled;
	private int liveRefreshIntervalTicks;
	private boolean rememberSortMode;
	private boolean soundsEnabled;
	private String maxSharedText;
	private String intervalText;
	private String searchText = "";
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
		this.maxSharedText = Integer.toString(this.maxSharedPlayers);
		this.intervalText = Integer.toString(this.liveRefreshIntervalTicks);
	}

	public void acceptServerConfig() {
		if (this.localMode) {
			return;
		}
		this.maxSharedPlayers = SyncedServerConfig.maxSharedPlayers();
		this.liveRefreshEnabled = SyncedServerConfig.liveRefreshEnabled();
		this.liveRefreshIntervalTicks = SyncedServerConfig.liveRefreshIntervalTicks();
		this.canEditServer = SyncedServerConfig.canEditServerConfig();
		this.maxSharedText = Integer.toString(this.maxSharedPlayers);
		this.intervalText = Integer.toString(this.liveRefreshIntervalTicks);
		this.rebuildWidgets();
	}

	private int footerTop() {
		return this.height - FOOTER_HEIGHT;
	}

	private Component settingLabel(SettingKey key) {
		return Component.translatable(switch (key) {
			case REMEMBER_SORT -> "gui.dekubs_storage.config.remember_sort";
			case SOUNDS -> "gui.dekubs_storage.config.sounds";
			case MAX_SHARED -> "gui.dekubs_storage.config.max_shared";
			case LIVE_REFRESH -> "gui.dekubs_storage.config.live_refresh";
			case LIVE_INTERVAL -> "gui.dekubs_storage.config.live_refresh_interval";
		});
	}

	private Component settingDescription(SettingKey key) {
		return Component.translatable(switch (key) {
			case REMEMBER_SORT -> "gui.dekubs_storage.config.remember_sort.description";
			case SOUNDS -> "gui.dekubs_storage.config.sounds.description";
			case MAX_SHARED -> "gui.dekubs_storage.config.max_shared.description";
			case LIVE_REFRESH -> "gui.dekubs_storage.config.live_refresh.description";
			case LIVE_INTERVAL -> "gui.dekubs_storage.config.live_refresh_interval.description";
		});
	}

	private boolean matchesSearch(SettingKey key) {
		String query = this.searchText == null ? "" : this.searchText.trim().toLowerCase(Locale.ROOT);
		if (query.isEmpty()) {
			return true;
		}
		return this.settingLabel(key).getString().toLowerCase(Locale.ROOT).contains(query)
			|| this.settingDescription(key).getString().toLowerCase(Locale.ROOT).contains(query);
	}

	private void rebuildEntries() {
		this.entries.clear();
		List<ListEntry> client = new ArrayList<>();
		for (SettingKey key : new SettingKey[] {SettingKey.REMEMBER_SORT, SettingKey.SOUNDS}) {
			if (this.matchesSearch(key)) {
				client.add(new ListEntry(EntryType.SETTING, key, SETTING_HEIGHT, this.settingLabel(key)));
			}
		}
		if (!client.isEmpty()) {
			this.entries.add(new ListEntry(
				EntryType.HEADING,
				null,
				SECTION_HEIGHT,
				Component.translatable("gui.dekubs_storage.config.client_section")
			));
			this.entries.addAll(client);
		}
		List<ListEntry> server = new ArrayList<>();
		for (SettingKey key : new SettingKey[] {SettingKey.MAX_SHARED, SettingKey.LIVE_REFRESH, SettingKey.LIVE_INTERVAL}) {
			if (this.matchesSearch(key)) {
				server.add(new ListEntry(EntryType.SETTING, key, SETTING_HEIGHT, this.settingLabel(key)));
			}
		}
		if (!server.isEmpty()) {
			this.entries.add(new ListEntry(
				EntryType.HEADING,
				null,
				SECTION_HEIGHT,
				Component.translatable("gui.dekubs_storage.config.server_section")
			));
			if (!this.localMode && !this.canEditServer) {
				this.entries.add(new ListEntry(
					EntryType.NOTE,
					null,
					NOTE_HEIGHT,
					Component.translatable("gui.dekubs_storage.config.server_read_only")
				));
			}
			this.entries.addAll(server);
		}
	}

	private void layoutEntries() {
		this.positioned.clear();
		int bottom = this.footerTop() - BODY_PADDING_Y;
		int y = HEADER_HEIGHT + BODY_PADDING_Y;
		for (int index = this.scrollIndex; index < this.entries.size(); index++) {
			ListEntry entry = this.entries.get(index);
			if (!this.positioned.isEmpty() && y + entry.height() > bottom) {
				break;
			}
			this.positioned.add(new PositionedEntry(entry, y));
			y += entry.height();
		}
	}

	@Override
	protected void init() {
		this.initializing = true;
		this.rebuildEntries();
		this.scrollIndex = Math.max(0, Math.min(this.scrollIndex, Math.max(0, this.entries.size() - 1)));
		this.layoutEntries();
		if (!this.localMode && !this.requested) {
			this.requested = true;
			ClientPlayNetworking.send(ServerConfigRequestPayload.INSTANCE);
		}

		int exitX = this.width - FOOTER_MARGIN - EXIT_WIDTH;
		int saveX = exitX - FOOTER_BUTTON_GAP - SAVE_WIDTH;
		int buttonY = this.footerTop() + (FOOTER_HEIGHT - CONTROL_HEIGHT) / 2;
		int searchWidth = Math.max(40, Math.min(240, saveX - FOOTER_MARGIN - 12));
		this.searchField = new UiTextField(
			this.font,
			FOOTER_MARGIN,
			this.footerTop() + (FOOTER_HEIGHT - TEXT_FIELD_HEIGHT) / 2,
			searchWidth,
			TEXT_FIELD_HEIGHT,
			UiTheme.ICON_SEARCH,
			Component.translatable("gui.dekubs_storage.config.search")
		);
		this.searchField.setMaxLength(StorageHubLimits.MAX_QUERY_LENGTH);
		this.searchField.setHint(Component.translatable("gui.dekubs_storage.config.search_hint").withStyle(UiTextField.SEARCH_HINT_STYLE));
		this.searchField.setValue(this.searchText);
		this.searchField.setResponder(value -> {
			this.searchText = value;
			if (this.initializing) {
				return;
			}
			this.scrollIndex = 0;
			this.focusSearchAfterRebuild = true;
			this.rebuildWidgets();
		});
		this.addRenderableWidget(this.searchField);

		for (PositionedEntry positionedEntry : this.positioned) {
			ListEntry entry = positionedEntry.entry();
			if (entry.type() != EntryType.SETTING || entry.key() == null) {
				continue;
			}
			SettingKey key = entry.key();
			int top = positionedEntry.top();
			if (key == SettingKey.REMEMBER_SORT || key == SettingKey.SOUNDS || key == SettingKey.LIVE_REFRESH) {
				boolean value = switch (key) {
					case REMEMBER_SORT -> this.rememberSortMode;
					case SOUNDS -> this.soundsEnabled;
					case LIVE_REFRESH -> this.liveRefreshEnabled;
					default -> false;
				};
				UiButton toggle = new UiButton(
					this.width - BODY_PADDING_X - CONTROL_WIDTH,
					top + (SETTING_HEIGHT - CONTROL_HEIGHT) / 2,
					CONTROL_WIDTH,
					CONTROL_HEIGHT,
					this.toggleLabel(value),
					button -> this.toggleSetting(key, (UiButton) button)
				);
				toggle.setOffStyle(!value);
				if (key == SettingKey.LIVE_REFRESH) {
					toggle.active = this.canEditServer;
				}
				this.addRenderableWidget(toggle);
			} else if (key == SettingKey.MAX_SHARED) {
				UiTextField field = new UiTextField(
					this.font,
					this.width - BODY_PADDING_X - TEXT_FIELD_WIDTH,
					top + (SETTING_HEIGHT - TEXT_FIELD_HEIGHT) / 2,
					TEXT_FIELD_WIDTH,
					TEXT_FIELD_HEIGHT,
					null,
					this.settingLabel(key)
				);
				field.setMaxLength(3);
				field.setValue(this.maxSharedText);
				field.setResponder(value -> this.maxSharedText = value);
				field.setEditable(this.canEditServer);
				this.addRenderableWidget(field);
			} else if (key == SettingKey.LIVE_INTERVAL) {
				UiTextField field = new UiTextField(
					this.font,
					this.width - BODY_PADDING_X - TEXT_FIELD_WIDTH,
					top + (SETTING_HEIGHT - TEXT_FIELD_HEIGHT) / 2,
					TEXT_FIELD_WIDTH,
					TEXT_FIELD_HEIGHT,
					null,
					this.settingLabel(key)
				);
				field.setMaxLength(3);
				field.setValue(this.intervalText);
				field.setResponder(value -> this.intervalText = value);
				field.setEditable(this.canEditServer);
				this.addRenderableWidget(field);
			}
		}

		this.addRenderableWidget(new UiButton(
			saveX,
			buttonY,
			SAVE_WIDTH,
			CONTROL_HEIGHT,
			Component.translatable("gui.dekubs_storage.config.save"),
			button -> this.saveAndClose()
		));
		this.addRenderableWidget(new UiButton(
			exitX,
			buttonY,
			EXIT_WIDTH,
			CONTROL_HEIGHT,
			Component.translatable("gui.dekubs_storage.config.exit"),
			button -> this.onClose()
		));
		this.initializing = false;
		if (this.focusSearchAfterRebuild) {
			this.focusSearchAfterRebuild = false;
			this.setInitialFocus(this.searchField);
		}
	}

	private void toggleSetting(SettingKey key, UiButton button) {
		boolean value;
		switch (key) {
			case REMEMBER_SORT -> {
				this.rememberSortMode = !this.rememberSortMode;
				value = this.rememberSortMode;
			}
			case SOUNDS -> {
				this.soundsEnabled = !this.soundsEnabled;
				value = this.soundsEnabled;
			}
			case LIVE_REFRESH -> {
				if (!this.canEditServer) {
					return;
				}
				this.liveRefreshEnabled = !this.liveRefreshEnabled;
				value = this.liveRefreshEnabled;
			}
			default -> {
				return;
			}
		}
		button.setMessage(this.toggleLabel(value));
		button.setOffStyle(!value);
	}

	private Component toggleLabel(boolean enabled) {
		return Component.translatable(enabled ? "gui.dekubs_storage.config.on" : "gui.dekubs_storage.config.off");
	}

	private void saveAndClose() {
		int maxShared = this.maxSharedPlayers;
		int interval = this.liveRefreshIntervalTicks;
		if (this.canEditServer) {
			try {
				maxShared = Integer.parseInt(this.maxSharedText.trim());
				interval = Integer.parseInt(this.intervalText.trim());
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
		this.errorText = null;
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

	private boolean contentFitsBody() {
		int available = this.footerTop() - BODY_PADDING_Y - HEADER_HEIGHT - BODY_PADDING_Y;
		int total = 0;
		for (ListEntry entry : this.entries) {
			total += entry.height();
		}
		return total <= available;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (!this.contentFitsBody() && this.entries.size() > 1) {
			int delta = scrollY > 0.0 ? -1 : (scrollY < 0.0 ? 1 : 0);
			if (delta != 0) {
				int next = Math.max(0, Math.min(this.scrollIndex + delta, this.entries.size() - 1));
				if (next != this.scrollIndex) {
					this.scrollIndex = next;
					this.rebuildWidgets();
					return true;
				}
			}
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		int footerTop = this.footerTop();
		graphics.fill(0, HEADER_HEIGHT, this.width, footerTop, UiTheme.OVERLAY);
		UiDraw.divider(graphics, HEADER_TITLE_X, HEADER_HEIGHT, this.width - HEADER_TITLE_X * 2);
		UiDraw.divider(graphics, FOOTER_MARGIN, footerTop, this.width - FOOTER_MARGIN * 2);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractRenderState(graphics, mouseX, mouseY, a);
		Component title = GuiText.fit(this.title, this.font, this.width - HEADER_TITLE_X * 2);
		graphics.text(this.font, title, HEADER_TITLE_X, HEADER_TITLE_Y, UiTheme.TEXT, true);
		if (this.entries.isEmpty()) {
			graphics.centeredText(
				this.font,
				Component.translatable("gui.dekubs_storage.config.no_matches"),
				this.width / 2,
				HEADER_HEIGHT + 30,
				UiTheme.TEXT_MUTED
			);
		}
		for (PositionedEntry positionedEntry : this.positioned) {
			ListEntry entry = positionedEntry.entry();
			int top = positionedEntry.top();
			if (entry.type() == EntryType.HEADING) {
				graphics.text(this.font, entry.title(), BODY_PADDING_X, top + 10, UiTheme.TEXT, true);
			} else if (entry.type() == EntryType.NOTE) {
				graphics.text(this.font, entry.title(), BODY_PADDING_X, top + 6, UiTheme.TEXT_MUTED, false);
			} else if (entry.key() != null) {
				int controlX = entry.key() == SettingKey.MAX_SHARED || entry.key() == SettingKey.LIVE_INTERVAL
					? this.width - BODY_PADDING_X - TEXT_FIELD_WIDTH
					: this.width - BODY_PADDING_X - CONTROL_WIDTH;
				int labelWidth = Math.max(40, controlX - BODY_PADDING_X - 16);
				Component label = GuiText.fit(this.settingLabel(entry.key()), this.font, labelWidth);
				Component description = GuiText.fit(this.settingDescription(entry.key()), this.font, labelWidth);
				graphics.text(this.font, label, BODY_PADDING_X, top + 7, UiTheme.TEXT, false);
				graphics.text(this.font, description, BODY_PADDING_X, top + 19, UiTheme.TEXT_MUTED, false);
			}
		}
		if (this.errorText != null) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.errorText),
				this.width / 2,
				this.footerTop() - 14,
				UiTheme.TEXT_ERROR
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
