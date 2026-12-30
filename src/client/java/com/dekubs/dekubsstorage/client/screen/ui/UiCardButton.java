package com.dekubs.dekubsstorage.client.screen.ui;

import com.dekubs.dekubsstorage.client.screen.GuiText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public class UiCardButton extends Button {
	private boolean selected;
	private @Nullable Component tooltipText;
	private boolean manualTooltip;

	public UiCardButton(int x, int y, int width, int height, Component message, OnPress onPress) {
		super(x, y, width, height, message, onPress, Button.DEFAULT_NARRATION);
	}

	public void setSelected(boolean selected) {
		this.selected = selected;
	}

	public void setTooltipText(Component tooltip) {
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

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		UiDraw.card(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());
		if (this.isHoveredOrFocused()) {
			graphics.fill(this.getX() + 3, this.getY() + 3, this.getRight() - 3, this.getBottom() - 3, UiTheme.CARD_HOVER);
		}
		if (this.selected) {
			int x = this.getX();
			int y = this.getY();
			int right = this.getRight();
			int bottom = this.getBottom();
			graphics.fill(x + 3, y + 1, right - 3, y + 2, UiTheme.ACCENT);
			graphics.fill(x + 3, bottom - 2, right - 3, bottom - 1, UiTheme.ACCENT);
			graphics.fill(x + 1, y + 3, x + 2, bottom - 3, UiTheme.ACCENT);
			graphics.fill(right - 2, y + 3, right - 1, bottom - 3, UiTheme.ACCENT);
		}
		Font font = Minecraft.getInstance().font;
		Component message = GuiText.fit(this.getMessage(), font, Math.max(8, this.getWidth() - 20));
		int textX = this.getX() + 10;
		int textY = this.getY() + Math.max(2, (this.getHeight() - 8) / 2);
		graphics.text(font, message, textX, textY, UiTheme.TEXT, true);
	}
}
