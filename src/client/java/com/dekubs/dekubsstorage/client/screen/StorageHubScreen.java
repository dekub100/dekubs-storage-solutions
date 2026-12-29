package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.network.InstallDiskPayload;
import com.dekubs.dekubsstorage.network.PickerTarget;
import com.dekubs.dekubsstorage.network.RemoveDiskPayload;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.TakeMode;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class StorageHubScreen extends AbstractStorageScreen<StorageHubMenu> {
	private static final Identifier TEXTURE = DekubsStorage.id("textures/gui/storage_hub.png");
	private static final int IMAGE_WIDTH = 248;
	private static final int IMAGE_HEIGHT = 348;

	private static final int DISK_BAY_X = 196;
	private static final int DISK_BAY_Y = 46;
	private static final int DISK_PAGE_Y = 212;
	private static final int DISK_PAGE_LABEL_Y = 232;
	private static final int DISK_PREV_X = 196;
	private static final int DISK_BUTTON_WIDTH = 17;
	private static final int DISK_NEXT_X = 215;

	private Button diskPrevButton;
	private Button diskNextButton;

	public StorageHubScreen(StorageHubMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT, TEXTURE);
	}

	@Override
	protected void applyInitialMenuState() {
		this.unbound = this.menu.initialUnbound();
		this.stateNetworkName = this.menu.initialNetworkName();
		this.diskEntries = this.menu.initialDiskEntries();
		if (this.unbound) {
			this.canManageDiskBay = true;
			this.canChangeNetwork = true;
		}
	}

	@Override
	protected PickerTarget pickerTarget() {
		return PickerTarget.HUB;
	}

	@Override
	protected BlockPos pickerPos() {
		return this.menu.pos();
	}

	@Override
	protected int pickerSlot() {
		return -1;
	}

	@Override
	protected void init() {
		super.init();
		this.diskPrevButton = this.addWidget(Button.builder(
			Component.literal("<"),
			button -> this.onDiskPage(-1)
		).bounds(DISK_PREV_X, DISK_PAGE_Y, DISK_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.diskNextButton = this.addWidget(Button.builder(
			Component.literal(">"),
			button -> this.onDiskPage(1)
		).bounds(DISK_NEXT_X, DISK_PAGE_Y, DISK_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.updateButtons();
	}

	@Override
	protected void updateButtons() {
		super.updateButtons();
		if (this.diskPrevButton != null) {
			this.diskPrevButton.active = this.currentDiskPage > 0;
		}
		if (this.diskNextButton != null) {
			this.diskNextButton.active = this.currentDiskPage + 1 < this.diskPages;
		}
	}

	@Override
	protected void renderExtraReadouts(GuiGraphicsExtractor graphics) {
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.disk_bay"),
			DISK_BAY_X,
			HEADER_LABEL_Y,
			LABEL_COLOR,
			false
		);
		renderPlateText(
			graphics,
			Component.translatable("gui.dekubs_storage.page", this.currentDiskPage + 1, this.diskPages),
			DISK_PREV_X + (DISK_NEXT_X + DISK_BUTTON_WIDTH - DISK_PREV_X) / 2,
			DISK_PAGE_LABEL_Y
		);
	}

	@Override
	protected int hoveredExtraIndexAt(double localX, double localY) {
		return this.diskIndexAt(localX, localY);
	}

	@Override
	protected void renderExtra(GuiGraphicsExtractor graphics, int hoveredExtraIndex) {
		this.renderDiskBay(graphics, hoveredExtraIndex);
	}

	@Override
	protected void scheduleExtraTooltips(GuiGraphicsExtractor graphics, int hoveredExtraIndex) {
		if (hoveredExtraIndex < 0) {
			return;
		}
		StorageHubStatePayload.DiskBayEntry entry = this.diskEntryAtCell(hoveredExtraIndex);
		if (entry != null) {
			List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, entry.stack()));
			if (!entry.stack().has(ModComponents.DISK_SUMMARY)) {
				lines.add(Component.translatable("tooltip.dekubs_storage.disk.capacity", formatLong(entry.capacity())).withStyle(ChatFormatting.GRAY));
				lines.add(Component.translatable("tooltip.dekubs_storage.disk.stored", formatLong(entry.stored())).withStyle(ChatFormatting.GRAY));
			}
			if (this.canManageDiskBay) {
				lines.add(Component.translatable("gui.dekubs_storage.tooltip.remove_disk").withStyle(ChatFormatting.GRAY));
			}
			graphics.setTooltipForNextFrame(
				this.font,
				lines,
				entry.stack().getTooltipImage(),
				(int) this.physicalMouseX,
				(int) this.physicalMouseY,
				entry.stack().get(DataComponents.TOOLTIP_STYLE),
				true
			);
		}
	}

	@Override
	protected boolean handleExtraMouseClicked(MouseButtonEvent logicalEvent, double localX, double localY) {
		if (!this.isInsideDiskBay(localX, localY)) {
			return false;
		}
		this.clearFocus();
		if (!this.canManageDiskBay) {
			return true;
		}
		int cellIndex = this.diskIndexAt(localX, localY);
		if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT && cellIndex >= 0) {
			ItemStack carried = this.menu.getCarried();
			if (!carried.isEmpty()) {
				int slot = this.currentDiskPage * StorageHubLimits.DISK_BAY_PAGE_SIZE + cellIndex;
				this.sendInstall(slot);
			} else {
				StorageHubStatePayload.DiskBayEntry entry = this.diskEntryAtCell(cellIndex);
				if (entry != null) {
					TakeMode mode = logicalEvent.hasShiftDown() ? TakeMode.QUICK_MOVE : TakeMode.CURSOR;
					this.sendRemove(entry.diskId(), mode);
				}
			}
		}
		return true;
	}

	@Override
	protected ItemStack extraHoveredItemAt(double localX, double localY) {
		int diskIndex = this.diskIndexAt(localX, localY);
		if (diskIndex >= 0) {
			StorageHubStatePayload.DiskBayEntry entry = this.diskEntryAtCell(diskIndex);
			if (entry != null) {
				return entry.stack();
			}
		}
		return null;
	}

	private void renderDiskBay(GuiGraphicsExtractor graphics, int hoveredIndex) {
		int cellCount = StorageHubLimits.DISK_BAY_COLUMNS * StorageHubLimits.DISK_BAY_ROWS;
		for (int index = 0; index < cellCount; index++) {
			int column = index % StorageHubLimits.DISK_BAY_COLUMNS;
			int row = index / StorageHubLimits.DISK_BAY_COLUMNS;
			int slotX = DISK_BAY_X + column * CELL_PITCH;
			int slotY = DISK_BAY_Y + row * CELL_PITCH;
			if (index == hoveredIndex) {
				renderSlotHighlightBack(graphics, slotX, slotY);
			}
			StorageHubStatePayload.DiskBayEntry entry = this.diskEntryAtCell(index);
			if (entry != null) {
				graphics.item(entry.stack(), slotX, slotY, slotX + slotY * this.imageWidth);
				graphics.itemDecorations(this.font, entry.stack(), slotX, slotY, null);
			}
			if (index == hoveredIndex) {
				renderSlotHighlightFront(graphics, slotX, slotY);
			}
		}
	}

	private StorageHubStatePayload.@Nullable DiskBayEntry diskEntryAtCell(int cellIndex) {
		if (cellIndex < 0) {
			return null;
		}
		int globalSlot = this.currentDiskPage * StorageHubLimits.DISK_BAY_PAGE_SIZE + cellIndex;
		for (StorageHubStatePayload.DiskBayEntry entry : this.diskEntries) {
			if (entry.slot() == globalSlot) {
				return entry;
			}
		}
		return null;
	}

	private void onDiskPage(int delta) {
		int target = this.currentDiskPage + delta;
		if (target < 0 || target >= this.diskPages) {
			return;
		}
		this.requestDiskPage(target);
		this.updateButtons();
	}

	private void sendInstall(int slot) {
		this.statusError = null;
		ClientPlayNetworking.send(new InstallDiskPayload(this.menu.hubId(), slot));
	}

	private void sendRemove(UUID diskId, TakeMode mode) {
		this.statusError = null;
		ClientPlayNetworking.send(new RemoveDiskPayload(this.menu.hubId(), diskId, mode));
	}

	private boolean isInsideDiskBay(double localX, double localY) {
		return localX >= DISK_BAY_X
			&& localX < DISK_BAY_X + StorageHubLimits.DISK_BAY_COLUMNS * CELL_PITCH
			&& localY >= DISK_BAY_Y
			&& localY < DISK_BAY_Y + StorageHubLimits.DISK_BAY_ROWS * CELL_PITCH;
	}

	private int diskIndexAt(double localX, double localY) {
		if (!this.isInsideDiskBay(localX, localY)) {
			return -1;
		}
		int column = (int) ((localX - DISK_BAY_X) / CELL_PITCH);
		int row = (int) ((localY - DISK_BAY_Y) / CELL_PITCH);
		double withinX = localX - DISK_BAY_X - column * CELL_PITCH;
		double withinY = localY - DISK_BAY_Y - row * CELL_PITCH;
		if (withinX >= CELL_SIZE || withinY >= CELL_SIZE) {
			return -1;
		}
		return row * StorageHubLimits.DISK_BAY_COLUMNS + column;
	}
}
