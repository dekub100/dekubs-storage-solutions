package com.dekubs.dekubsstorage.client.screen;

import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

public final class GuiText {
	private static final String ELLIPSIS = "...";

	private GuiText() {
	}

	public static Component fit(Component text, Font font, int maxWidth) {
		if (font.width(text) <= maxWidth) {
			return text;
		}
		int available = Math.max(0, maxWidth - font.width(ELLIPSIS));
		MutableComponent fitted = Component.empty();
		int[] used = {0};
		text.visit((style, contents) -> {
			if (contents.isEmpty()) {
				return Optional.empty();
			}
			int remaining = available - used[0];
			if (remaining <= 0) {
				return Optional.of(Boolean.TRUE);
			}
			Component full = Component.literal(contents).withStyle(style);
			if (font.width(full) <= remaining) {
				fitted.append(full);
				used[0] += font.width(full);
				return Optional.empty();
			}
			StringBuilder prefix = new StringBuilder();
			int index = 0;
			while (index < contents.length()) {
				int codePoint = contents.codePointAt(index);
				String candidate = prefix + new String(Character.toChars(codePoint));
				Component candidateText = Component.literal(candidate).withStyle(style);
				if (font.width(candidateText) > remaining) {
					break;
				}
				prefix.appendCodePoint(codePoint);
				index += Character.charCount(codePoint);
			}
			if (!prefix.isEmpty()) {
				Component piece = Component.literal(prefix.toString()).withStyle(style);
				fitted.append(piece);
				used[0] += font.width(piece);
			}
			return Optional.of(Boolean.TRUE);
		}, Style.EMPTY);
		fitted.append(Component.literal(ELLIPSIS));
		return fitted;
	}
}
