package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.screen.ui.UiDraw;
import com.dekubs.dekubsstorage.client.screen.ui.UiIconButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiTheme;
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
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class StorageHubScreen extends AbstractStorageScreen<StorageHubMenu> {
	private static final int SIDEBAR_X = 232;
	private static final int SIDEBAR_WIDTH = 80;
	private static final int SIDEBAR_HEIGHT = 238;
	private static final int DISK_WELL_X = 250;
	private static final int DISK_WELL_Y = 22;
	private static final int DISK_WELL_WIDTH = 44;
	private static final int DISK_WELL_HEIGHT = 170;
	private static final int DISK_SLOTS_X = 254;
	private static final int DISK_SLOTS_Y = 26;
	private static final int DISK_PAGE_BUTTON_SIZE = 22;
	private static final int DISK_PAGE_PREV_X = 248;
	private static final int DISK_PAGE_NEXT_X = 274;
	private static final int DISK_PAGE_BUTTON_Y = 197;
	private static final int DISK_PAGE_LABEL_X = 272;
	private static final int DISK_PAGE_LABEL_Y = 224;

	private UiIconButton diskToggleButton;
	private UiIconButton diskPrevButton;
	private UiIconButton diskNextButton;
	private boolean diskBayOpen = true;

	public StorageHubScreen(StorageHubMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
	}

	@Override
	protected boolean supportsDiskBayToggle() {
		return true;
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
		this.diskToggleButton = this.addWidget(new UiIconButton(
			DISK_TOGGLE_X,
			DISK_TOGGLE_Y,
			ACTION_SIZE,
			UiTheme.ICON_DISK,
			Component.translatable("gui.dekubs_storage.disk_bay"),
			button -> {
				this.diskBayOpen = !this.diskBayOpen;
				this.updateButtons();
			}
		));
		this.diskPrevButton = this.addWidget(new UiIconButton(
			DISK_PAGE_PREV_X,
			DISK_PAGE_BUTTON_Y,
			DISK_PAGE_BUTTON_SIZE,
			UiTheme.ICON_ARROW_LEFT,
			Component.translatable("gui.dekubs_storage.picker.prev"),
			button -> this.onDiskPage(-1)
		));
		this.diskNextButton = this.addWidget(new UiIconButton(
			DISK_PAGE_NEXT_X,
			DISK_PAGE_BUTTON_Y,
			DISK_PAGE_BUTTON_SIZE,
			UiTheme.ICON_ARROW_RIGHT,
			Component.translatable("gui.dekubs_storage.picker.next"),
			button -> this.onDiskPage(1)
		));
		this.diskToggleButton.setManualTooltip(true);
		this.diskPrevButton.setManualTooltip(true);
		this.diskNextButton.setManualTooltip(true);
		this.updateButtons();
	}

	@Override
	protected void updateExtraButtons() {
		if (this.diskToggleButton != null) {
			this.diskToggleButton.visible = true;
			this.diskToggleButton.active = true;
			this.diskToggleButton.setSelected(this.diskBayOpen);
			Component tooltip = Component.translatable("gui.dekubs_storage.disk_bay.tooltip");
			this.diskToggleButton.setNarration(tooltip);
		}
		if (this.diskPrevButton != null) {
			this.diskPrevButton.visible = this.diskBayOpen;
			this.diskPrevButton.active = this.diskBayOpen && this.currentDiskPage > 0;
		}
		if (this.diskNextButton != null) {
			this.diskNextButton.visible = this.diskBayOpen;
			this.diskNextButton.active = this.diskBayOpen && this.currentDiskPage + 1 < this.diskPages;
		}
	}

	@Override
	public int renderedWidth() {
		return this.diskBayOpen ? this.renderedLogicalSize(SIDEBAR_X + SIDEBAR_WIDTH) : super.renderedWidth();
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
		double localX = this.toLogicalXForHook(mouseX);
		double localY = this.toLogicalYForHook(mouseY);
		boolean insidePanel = localX >= 0 && localY >= 0 && localX < PANEL_WIDTH && localY < PANEL_HEIGHT;
		if (insidePanel) {
			return false;
		}
		if (!this.diskBayOpen) {
			return true;
		}
		return localX < SIDEBAR_X
			|| localX >= SIDEBAR_X + SIDEBAR_WIDTH
			|| localY < 0
			|| localY >= SIDEBAR_HEIGHT;
	}

	@Override
	protected void renderExtraBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (!this.diskBayOpen) {
			return;
		}
		UiDraw.panel(graphics, SIDEBAR_X, 0, SIDEBAR_WIDTH, SIDEBAR_HEIGHT);
		UiDraw.well(graphics, DISK_WELL_X, DISK_WELL_Y, DISK_WELL_WIDTH, DISK_WELL_HEIGHT);
		int hovered = this.diskIndexAt(mouseX, mouseY);
		for (int index = 0; index < StorageHubLimits.DISK_BAY_COLUMNS * StorageHubLimits.DISK_BAY_ROWS; index++) {
			int column = index % StorageHubLimits.DISK_BAY_COLUMNS;
			int row = index / StorageHubLimits.DISK_BAY_COLUMNS;
			int frameX = DISK_SLOTS_X + column * CELL_PITCH;
			int frameY = DISK_SLOTS_Y + row * CELL_PITCH;
			if (index == hovered) {
				renderSlotHighlightBack(graphics, frameX + 1, frameY + 1);
			}
			UiDraw.slot(graphics, frameX, frameY);
			StorageHubStatePayload.DiskBayEntry entry = this.diskEntryAtCell(index);
			if (entry != null) {
				int itemX = frameX + 1;
				int itemY = frameY + 1;
				graphics.item(entry.stack(), itemX, itemY, itemX + itemY * this.imageWidth);
				graphics.itemDecorations(this.font, entry.stack(), itemX, itemY, null);
			}
			if (index == hovered) {
				renderSlotHighlightFront(graphics, frameX + 1, frameY + 1);
			}
		}
		Component page = Component.translatable("gui.dekubs_storage.page", this.currentDiskPage + 1, this.diskPages);
		graphics.text(
			this.font,
			page,
			DISK_PAGE_LABEL_X - this.font.width(page) / 2,
			DISK_PAGE_LABEL_Y,
			UiTheme.TEXT,
			false
		);
	}

	@Override
	protected int hoveredExtraIndexAt(double localX, double localY) {
		if (!this.diskBayOpen) {
			return -1;
		}
		return this.diskIndexAt(localX, localY);
	}

	@Override
	protected void scheduleExtraTooltips(GuiGraphicsExtractor graphics, int hoveredExtraIndex, int mouseX, int mouseY) {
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
				mouseX,
				mouseY,
				entry.stack().get(DataComponents.TOOLTIP_STYLE),
				true
			);
		}
	}

	@Override
	protected boolean handleExtraMouseClicked(MouseButtonEvent event, double localX, double localY) {
		if (!this.diskBayOpen || !this.isInsideDiskBay(localX, localY)) {
			return false;
		}
		this.unfocusSearch();
		if (!this.canManageDiskBay) {
			return true;
		}
		int cellIndex = this.diskIndexAt(localX, localY);
		if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && cellIndex >= 0) {
			ItemStack carried = this.menu.getCarried();
			if (!carried.isEmpty()) {
				int slot = this.currentDiskPage * StorageHubLimits.DISK_BAY_PAGE_SIZE + cellIndex;
				this.sendInstall(slot);
			} else {
				StorageHubStatePayload.DiskBayEntry entry = this.diskEntryAtCell(cellIndex);
				if (entry != null) {
					TakeMode mode = event.hasShiftDown() ? TakeMode.QUICK_MOVE : TakeMode.CURSOR;
					this.sendRemove(entry.diskId(), mode);
				}
			}
		}
		return true;
	}

	@Override
	protected ItemStack extraHoveredItemAt(double localX, double localY) {
		if (!this.diskBayOpen) {
			return null;
		}
		int diskIndex = this.diskIndexAt(localX, localY);
		if (diskIndex >= 0) {
			StorageHubStatePayload.DiskBayEntry entry = this.diskEntryAtCell(diskIndex);
			if (entry != null) {
				return entry.stack();
			}
		}
		return null;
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
		return localX >= DISK_SLOTS_X
			&& localX < DISK_SLOTS_X + StorageHubLimits.DISK_BAY_COLUMNS * CELL_PITCH
			&& localY >= DISK_SLOTS_Y
			&& localY < DISK_SLOTS_Y + StorageHubLimits.DISK_BAY_ROWS * CELL_PITCH;
	}

	private int diskIndexAt(double localX, double localY) {
		if (!this.isInsideDiskBay(localX, localY)) {
			return -1;
		}
		int column = (int) ((localX - DISK_SLOTS_X) / CELL_PITCH);
		int row = (int) ((localY - DISK_SLOTS_Y) / CELL_PITCH);
		if (column < 0 || column >= StorageHubLimits.DISK_BAY_COLUMNS
			|| row < 0 || row >= StorageHubLimits.DISK_BAY_ROWS) {
			return -1;
		}
		return row * StorageHubLimits.DISK_BAY_COLUMNS + column;
	}
}
