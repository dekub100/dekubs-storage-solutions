package com.dekubs.dekubsstorage.client.screen.ui;

import com.dekubs.dekubsstorage.DekubsStorage;
import net.minecraft.resources.Identifier;

public final class UiTheme {
	public static final Identifier PANEL = DekubsStorage.id("panel");
	public static final Identifier WELL = DekubsStorage.id("well");
	public static final Identifier SLOT = DekubsStorage.id("slot");
	public static final Identifier BUTTON = DekubsStorage.id("button");
	public static final Identifier BUTTON_HOVERED = DekubsStorage.id("button_hovered");
	public static final Identifier BUTTON_DISABLED = DekubsStorage.id("button_disabled");
	public static final Identifier CARD = DekubsStorage.id("card");
	public static final Identifier TEXT_FIELD = DekubsStorage.id("text_field");
	public static final Identifier TEXT_FIELD_FOCUSED = DekubsStorage.id("text_field_focused");
	public static final Identifier SCROLLBAR_THUMB = DekubsStorage.id("scrollbar_thumb");
	public static final Identifier ICON_SEARCH = DekubsStorage.id("icon_search");
	public static final Identifier ICON_DISK = DekubsStorage.id("icon_disk");
	public static final Identifier ICON_NETWORK = DekubsStorage.id("icon_network");
	public static final Identifier ICON_DEPOSIT = DekubsStorage.id("icon_deposit");
	public static final Identifier ICON_SHARE = DekubsStorage.id("icon_share");
	public static final Identifier ICON_ARROW_LEFT = DekubsStorage.id("icon_arrow_left");
	public static final Identifier ICON_ARROW_RIGHT = DekubsStorage.id("icon_arrow_right");
	public static final Identifier ICON_CHECK = DekubsStorage.id("icon_check");
	public static final Identifier ICON_CLOSE = DekubsStorage.id("icon_close");
	public static final Identifier ICON_SORT_NAME_ASC = DekubsStorage.id("icon_sort_name_asc");
	public static final Identifier ICON_SORT_NAME_DESC = DekubsStorage.id("icon_sort_name_desc");
	public static final Identifier ICON_SORT_COUNT_ASC = DekubsStorage.id("icon_sort_count_asc");
	public static final Identifier ICON_SORT_COUNT_DESC = DekubsStorage.id("icon_sort_count_desc");

	public static final int PANEL_WIDTH = 232;
	public static final int PANEL_HEIGHT = 384;
	public static final int ICON_SIZE = 16;
	public static final int ICON_BUTTON_SIZE = 22;
	public static final int TEXT_BUTTON_HEIGHT = 20;
	public static final int SLOT_SIZE = 18;
	public static final int SLOT_PITCH = 18;
	public static final int SCROLLBAR_WIDTH = 8;
	public static final int SCROLLBAR_THUMB_HEIGHT = 15;

	public static final int TEXT = 0xFFE8EAF2;
	public static final int TEXT_MUTED = 0xFF9AA1B3;
	public static final int TEXT_DARK = 0xFF1B1D23;
	public static final int TEXT_ERROR = 0xFFFF7B7B;
	public static final int INPUT_TEXT = 0xFFF1F3F8;
	public static final int BUTTON_TEXT = 0xFFFFFFFF;
	public static final int BUTTON_TEXT_DISABLED = 0xFFB2B8C6;
	public static final int ICON = 0xFFFFFFFF;
	public static final int ICON_DISABLED = 0xFF7E8698;
	public static final int ACCENT = 0xFF4C8FE8;
	public static final int ACCENT_SOFT = 0x554C8FE8;
	public static final int CARD_HOVER = 0x1FFFFFFF;
	public static final int OVERLAY = 0x66000000;
	public static final int DIVIDER = 0x55FFFFFF;
	public static final int TRACK = 0xFF0E0F13;
	public static final int PLATE = 0xB0181A1F;

	private UiTheme() {
	}
}
