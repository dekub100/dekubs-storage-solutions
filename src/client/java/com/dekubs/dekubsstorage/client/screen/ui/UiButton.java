package com.dekubs.dekubsstorage.client.screen.ui;

import com.dekubs.dekubsstorage.client.screen.GuiText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class UiButton extends Button {
	private boolean offStyle;

	public UiButton(int x, int y, int width, int height, Component message, OnPress onPress) {
		super(x, y, width, height, message, onPress, Button.DEFAULT_NARRATION);
	}

	public void setOffStyle(boolean offStyle) {
		this.offStyle = offStyle;
	}

	public boolean offStyle() {
		return this.offStyle;
	}

	@Override
	protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		boolean disabled = !this.active || this.offStyle;
		Identifier sprite = disabled
			? UiTheme.BUTTON_DISABLED
			: (this.isHoveredOrFocused() ? UiTheme.BUTTON_HOVERED : UiTheme.BUTTON);
		UiDraw.buttonSprite(graphics, sprite, this.getX(), this.getY(), this.getWidth(), this.getHeight());
		Font font = Minecraft.getInstance().font;
		Component message = GuiText.fit(this.getMessage(), font, Math.max(4, this.getWidth() - 4));
		int textX = this.getX() + Math.max(2, (this.getWidth() - font.width(message)) / 2);
		int textY = this.getY() + Math.max(1, (this.getHeight() - 8) / 2);
		int color = disabled ? UiTheme.BUTTON_TEXT_DISABLED : UiTheme.BUTTON_TEXT;
		graphics.text(font, message, textX, textY, color, !disabled);
	}
}
