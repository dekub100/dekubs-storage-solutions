package com.dekubs.dekubsstorage.client.screen.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public class UiIconButton extends Button {
	private Identifier icon;
	private boolean selected;
	private @Nullable Component tooltipText;
	private boolean manualTooltip;

	public UiIconButton(int x, int y, int size, Identifier icon, Component narration, OnPress onPress) {
		super(x, y, size, size, narration, onPress, Button.DEFAULT_NARRATION);
		this.icon = icon;
		this.setNarration(narration);
	}

	public void setIcon(Identifier icon) {
		this.icon = icon;
	}

	public void setNarration(Component narration) {
		this.setMessage(narration);
		this.tooltipText = narration;
		if (!this.manualTooltip) {
			super.setTooltip(Tooltip.create(narration));
		}
	}

	public void setTooltipText(Component tooltip, Component narration) {
		this.setMessage(narration);
		this.tooltipText = tooltip;
		if (!this.manualTooltip) {
			super.setTooltip(Tooltip.create(tooltip));
		}
	}

	public void setManualTooltip(boolean manualTooltip) {
		this.manualTooltip = manualTooltip;
		super.setTooltip(manualTooltip || this.tooltipText == null ? null : Tooltip.create(this.tooltipText));
	}

	public @Nullable Component tooltipText() {
		return this.tooltipText;
	}

	public void setSelected(boolean selected) {
		this.selected = selected;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		Identifier sprite = !this.active
			? UiTheme.BUTTON_DISABLED
			: (this.selected || this.isHoveredOrFocused() ? UiTheme.BUTTON_HOVERED : UiTheme.BUTTON);
		UiDraw.buttonSprite(graphics, sprite, this.getX(), this.getY(), this.getWidth(), this.getHeight());
		int iconX = this.getX() + (this.getWidth() - UiTheme.ICON_SIZE) / 2;
		int iconY = this.getY() + (this.getHeight() - UiTheme.ICON_SIZE) / 2;
		UiDraw.icon(graphics, this.icon, iconX, iconY, this.active ? UiTheme.ICON : UiTheme.ICON_DISABLED);
	}
}
