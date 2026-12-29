package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.config.ClientConfig;
import com.dekubs.dekubsstorage.config.ModConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class ConfigScreen extends Screen {
	private static final int PANEL_WIDTH = 260;
	private static final int PANEL_HEIGHT = 190;
	private static final int LABEL_X = 14;
	private static final int CONTROL_X = 140;
	private static final int CONTROL_WIDTH = 96;
	private static final int FIELD_WIDTH = 60;
	private static final int ROW_HEIGHT = 22;
	private static final int FIRST_ROW_Y = 30;
	private static final int LABEL_COLOR = 0xFF404040;
	private static final int ERROR_COLOR = 0xFFAA0000;

	private final Screen parent;
	private int panelLeft;
	private int panelTop;
	private EditBox maxSharedField;
	private Button liveRefreshButton;
	private EditBox intervalField;
	private Button rememberSortButton;
	private boolean liveRefreshEnabled;
	private boolean rememberSortMode;
	private boolean soundsEnabled;
	private @Nullable String errorText;

	public ConfigScreen(Screen parent) {
		super(Component.translatable("gui.dekubs_storage.config.title"));
		this.parent = parent;
		ModConfig config = ModConfig.get();
		this.liveRefreshEnabled = config.liveRefreshEnabled();
		this.rememberSortMode = config.rememberSortMode();
		this.soundsEnabled = ClientConfig.get().soundsEnabled();
	}

	@Override
	protected void init() {
		this.panelLeft = (this.width - PANEL_WIDTH) / 2;
		this.panelTop = (this.height - PANEL_HEIGHT) / 2;
		ModConfig config = ModConfig.get();

		this.maxSharedField = new EditBox(
			this.font,
			this.panelLeft + CONTROL_X,
			this.panelTop + FIRST_ROW_Y,
			FIELD_WIDTH,
			18,
			Component.translatable("gui.dekubs_storage.config.max_shared")
		);
		this.maxSharedField.setMaxLength(3);
		this.maxSharedField.setValue(Integer.toString(config.maxSharedPlayers()));
		this.addRenderableWidget(this.maxSharedField);

		this.liveRefreshButton = this.addRenderableWidget(Button.builder(
			this.toggleLabel(this.liveRefreshEnabled),
			button -> {
				this.liveRefreshEnabled = !this.liveRefreshEnabled;
				button.setMessage(this.toggleLabel(this.liveRefreshEnabled));
			}
		).bounds(
			this.panelLeft + CONTROL_X,
			this.panelTop + FIRST_ROW_Y + ROW_HEIGHT,
			CONTROL_WIDTH,
			20
		).build());

		this.intervalField = new EditBox(
			this.font,
			this.panelLeft + CONTROL_X,
			this.panelTop + FIRST_ROW_Y + 2 * ROW_HEIGHT,
			FIELD_WIDTH,
			18,
			Component.translatable("gui.dekubs_storage.config.live_refresh_interval")
		);
		this.intervalField.setMaxLength(3);
		this.intervalField.setValue(Integer.toString(config.liveRefreshIntervalTicks()));
		this.addRenderableWidget(this.intervalField);

		this.rememberSortButton = this.addRenderableWidget(Button.builder(
			this.toggleLabel(this.rememberSortMode),
			button -> {
				this.rememberSortMode = !this.rememberSortMode;
				button.setMessage(this.toggleLabel(this.rememberSortMode));
			}
		).bounds(
			this.panelLeft + CONTROL_X,
			this.panelTop + FIRST_ROW_Y + 3 * ROW_HEIGHT,
			CONTROL_WIDTH,
			20
		).build());

		this.addRenderableWidget(Button.builder(
			this.toggleLabel(this.soundsEnabled),
			button -> {
				this.soundsEnabled = !this.soundsEnabled;
				button.setMessage(this.toggleLabel(this.soundsEnabled));
			}
		).bounds(
			this.panelLeft + CONTROL_X,
			this.panelTop + FIRST_ROW_Y + 4 * ROW_HEIGHT,
			CONTROL_WIDTH,
			20
		).build());

		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.config.save"),
			button -> this.saveAndClose()
		).bounds(this.panelLeft + 56, this.panelTop + 158, 70, 20).build());
		this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.config.cancel"),
			button -> this.onClose()
		).bounds(this.panelLeft + 134, this.panelTop + 158, 70, 20).build());
	}

	private Component toggleLabel(boolean enabled) {
		return Component.translatable(enabled ? "gui.dekubs_storage.config.on" : "gui.dekubs_storage.config.off");
	}

	private void saveAndClose() {
		int maxShared;
		int interval;
		try {
			maxShared = Integer.parseInt(this.maxSharedField.getValue().trim());
			interval = Integer.parseInt(this.intervalField.getValue().trim());
		} catch (NumberFormatException exception) {
			this.errorText = "gui.dekubs_storage.config.invalid";
			return;
		}
		if (maxShared < ModConfig.MIN_SHARED_PLAYERS
			|| maxShared > ModConfig.MAX_SHARED_PLAYERS
			|| interval < ModConfig.MIN_LIVE_REFRESH_INTERVAL_TICKS
			|| interval > ModConfig.MAX_LIVE_REFRESH_INTERVAL_TICKS) {
			this.errorText = "gui.dekubs_storage.config.invalid";
			return;
		}
		ModConfig config = ModConfig.get();
		config.setMaxSharedPlayers(maxShared);
		config.setLiveRefreshEnabled(this.liveRefreshEnabled);
		config.setLiveRefreshIntervalTicks(interval);
		config.setRememberSortMode(this.rememberSortMode);
		config.save();
		ClientConfig clientConfig = ClientConfig.get();
		clientConfig.setSoundsEnabled(this.soundsEnabled);
		clientConfig.save();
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
		graphics.text(this.font, this.title, this.panelLeft + LABEL_X, this.panelTop + 10, LABEL_COLOR, false);
		int labelX = this.panelLeft + LABEL_X;
		int firstLabelY = this.panelTop + FIRST_ROW_Y + 5;
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.max_shared"),
			labelX,
			firstLabelY,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.live_refresh"),
			labelX,
			firstLabelY + ROW_HEIGHT,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.live_refresh_interval"),
			labelX,
			firstLabelY + 2 * ROW_HEIGHT,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.remember_sort"),
			labelX,
			firstLabelY + 3 * ROW_HEIGHT,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.config.sounds"),
			labelX,
			firstLabelY + 4 * ROW_HEIGHT,
			LABEL_COLOR,
			false
		);
		if (this.errorText != null) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.errorText),
				this.panelLeft + PANEL_WIDTH / 2,
				this.panelTop + 142,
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
