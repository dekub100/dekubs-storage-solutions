package com.dekubs.dekubsstorage.storage;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import org.jspecify.annotations.Nullable;

public enum NetworkColor {
	WHITE("white", 0xF9FFFE, 0xFFFFFF),
	ORANGE("orange", 0xF9801D, 0xFF681F),
	MAGENTA("magenta", 0xC74EBD, 0xFF00FF),
	LIGHT_BLUE("light_blue", 0x3AB3DA, 0x9AC0CD),
	YELLOW("yellow", 0xFED83D, 0xFFFF00),
	LIME("lime", 0x80C71F, 0xBFFF00),
	PINK("pink", 0xF38BAA, 0xFF69B4),
	GRAY("gray", 0x474F52, 0x808080),
	LIGHT_GRAY("light_gray", 0x9D9D97, 0xD3D3D3),
	CYAN("cyan", 0x169C9C, 0x00FFFF),
	PURPLE("purple", 0x8932B8, 0xA020F0),
	BLUE("blue", 0x3C44AA, 0x0000FF),
	BROWN("brown", 0x835432, 0x8B4513),
	GREEN("green", 0x5E7C16, 0x00FF00),
	RED("red", 0xB02E26, 0xFF0000),
	BLACK("black", 0x1D1D21, 0x000000);

	public static final NetworkColor DEFAULT = WHITE;
	public static final Codec<NetworkColor> CODEC = Codec.STRING.xmap(
		key -> byKey(key, DEFAULT),
		NetworkColor::key
	);
	public static final StreamCodec<ByteBuf, NetworkColor> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(
		NetworkColor::fromId,
		NetworkColor::id
	);

	private final String key;
	private final int rgb;
	private final int textRgb;

	NetworkColor(String key, int rgb, int textRgb) {
		this.key = key;
		this.rgb = rgb;
		this.textRgb = textRgb;
	}

	public String key() {
		return this.key;
	}

	public int rgb() {
		return this.rgb;
	}

	public int textRgb() {
		return this.textRgb;
	}

	public int argb() {
		return 0xFF000000 | this.rgb;
	}

	public String translationKey() {
		return "gui.dekubs_storage.color." + this.key;
	}

	public int id() {
		return this.ordinal();
	}

	public static NetworkColor fromId(int id) {
		NetworkColor[] values = values();
		if (id < 0 || id >= values.length) {
			return DEFAULT;
		}
		return values[id];
	}

	public static NetworkColor byKey(@Nullable String key, NetworkColor fallback) {
		if (key == null) {
			return fallback;
		}
		String normalized = key.toLowerCase(Locale.ROOT).trim();
		for (NetworkColor color : values()) {
			if (color.key.equals(normalized)) {
				return color;
			}
		}
		return fallback;
	}
}
