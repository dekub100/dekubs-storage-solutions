package com.dekubs.dekubsstorage.client.screen.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class UiDraw {
	private UiDraw() {
	}

	public static void panel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, UiTheme.PANEL, x, y, width, height);
	}

	public static void well(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, UiTheme.WELL, x, y, width, height);
	}

	public static void card(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, UiTheme.CARD, x, y, width, height);
	}

	public static void slot(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, UiTheme.SLOT, x, y, UiTheme.SLOT_SIZE, UiTheme.SLOT_SIZE);
	}

	public static void buttonSprite(GuiGraphicsExtractor graphics, Identifier sprite, int x, int y, int width, int height) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, x, y, width, height);
	}

	public static void icon(GuiGraphicsExtractor graphics, Identifier icon, int x, int y, int color) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, icon, x, y, UiTheme.ICON_SIZE, UiTheme.ICON_SIZE, color);
	}

	public static void divider(GuiGraphicsExtractor graphics, int x, int y, int width) {
		graphics.fill(x, y, x + width, y + 1, UiTheme.DIVIDER);
	}
}
