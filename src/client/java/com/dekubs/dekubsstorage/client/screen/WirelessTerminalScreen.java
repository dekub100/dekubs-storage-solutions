package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.menu.WirelessTerminalMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import org.anti_ad.mc.ipn.api.IPNIgnore;

@IPNIgnore
public class WirelessTerminalScreen extends AbstractStorageScreen<WirelessTerminalMenu> {
	private static final Identifier TEXTURE = DekubsStorage.id("textures/gui/wireless_terminal.png");
	private static final int IMAGE_WIDTH = 194;
	private static final int IMAGE_HEIGHT = 348;

	public WirelessTerminalScreen(WirelessTerminalMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT, TEXTURE);
	}

	@Override
	protected int pickerSlot() {
		return this.menu.openTerminalSlot();
	}
}
