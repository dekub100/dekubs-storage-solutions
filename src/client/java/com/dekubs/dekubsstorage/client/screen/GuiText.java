package com.dekubs.dekubsstorage.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

final class GuiText {
	private static final String ELLIPSIS = "...";

	private GuiText() {
	}

	static Component fit(Component text, Font font, int maxWidth) {
		String raw = text.getString();
		if (font.width(raw) <= maxWidth) {
			return text;
		}
		int available = Math.max(0, maxWidth - font.width(ELLIPSIS));
		return Component.literal(font.plainSubstrByWidth(raw, available) + ELLIPSIS);
	}
}
