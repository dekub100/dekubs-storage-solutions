package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.DepositCarriedPayload;
import com.dekubs.dekubsstorage.network.InstallHeldDiskPayload;
import com.dekubs.dekubsstorage.network.RemoveDiskPayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageSort;
import com.dekubs.dekubsstorage.network.StorageStateRequestPayload;
import com.dekubs.dekubsstorage.network.TakeItemPayload;
import com.dekubs.dekubsstorage.network.TakeMode;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public class StorageHubScreen extends AbstractContainerScreen<StorageHubMenu> {
	private static final Identifier TEXTURE = DekubsStorage.id("textures/gui/storage_hub.png");

	private static final int IMAGE_WIDTH = 256;
	private static final int IMAGE_HEIGHT = 360;

	private static final int TITLE_X = 16;
	private static final int TITLE_Y = 6;
	private static final int STATS_Y = 17;
	private static final int SEARCH_X = 16;
	private static final int SEARCH_Y = 28;
	private static final int SEARCH_WIDTH = 224;
	private static final int SEARCH_HEIGHT = 14;
	private static final int SORT_X = 16;
	private static final int SORT_Y = 44;
	private static final int SORT_WIDTH = 108;
	private static final int SORT_HEIGHT = 14;
	private static final int INSTALL_X = 132;
	private static final int INSTALL_Y = 44;
	private static final int INSTALL_WIDTH = 108;
	private static final int INSTALL_HEIGHT = 14;

	private static final int SECTION_LABEL_Y = 62;
	private static final int GRID_X = 16;
	private static final int GRID_Y = 72;
	private static final int CELL_SIZE = 16;
	private static final int CELL_PITCH = 18;
	private static final int DISK_BAY_X = 204;
	private static final int DISK_BAY_Y = 72;

	private static final int GRID_PREV_X = 16;
	private static final int GRID_PAGE_Y = 218;
	private static final int GRID_PAGE_LABEL_Y = 234;
	private static final int PAGE_BUTTON_WIDTH = 56;
	private static final int PAGE_BUTTON_HEIGHT = 14;
	private static final int GRID_NEXT_X = 122;

	private static final int DISK_PAGE_Y = 236;
	private static final int DISK_PAGE_LABEL_Y = 252;
	private static final int DISK_PREV_X = 204;
	private static final int DISK_BUTTON_WIDTH = 17;
	private static final int DISK_NEXT_X = 223;

	private static final int INVENTORY_LABEL_Y = 264;
	private static final float COUNT_SCALE = 0.75F;
	private static final int SCREEN_MARGIN = 4;
	private static final int LABEL_COLOR = 0xFF404040;
	private static final int STATUS_COLOR = 0xFFFF5555;
	private static final int HOVER_COLOR = 0x80FFFFFF;
	private static final int EMPTY_PLATE_COLOR = 0xD0202020;
	private static final int EMPTY_TEXT_COLOR = 0xFFFFFFFF;
	private static final long SEARCH_DEBOUNCE_MILLIS = 50L;

	private EditBox searchField;
	private Button gridPrevButton;
	private Button gridNextButton;
	private Button diskPrevButton;
	private Button diskNextButton;
	private Button sortButton;
	private Button installHeldButton;

	private String searchText = "";
	private String pendingQuery = "";
	private String lastRequestedQuery = "";
	private long lastEditAt;
	private boolean initialStateRequested;
	private int nextRequestId = 1;
	private int latestRequestId;
	private int lastAppliedRequestId;
	private StorageSort currentSort = StorageHubLimits.DEFAULT_SORT;
	private int currentGridPage = StorageHubLimits.DEFAULT_GRID_PAGE;
	private int currentDiskPage = StorageHubLimits.DEFAULT_DISK_PAGE;
	private int totalDisks;
	private int totalEntries;
	private int totalTypes;
	private long usedCapacity;
	private long totalCapacity;
	private List<StorageHubStatePayload.GridEntry> entries = List.of();
	private List<StorageHubStatePayload.DiskBayEntry> diskEntries = List.of();
	private @Nullable StorageError statusError;
	private float renderScale = 1.0F;
	private float renderOffsetX;
	private float renderOffsetY;
	private double physicalMouseX;
	private double physicalMouseY;

	public StorageHubScreen(StorageHubMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
		this.titleLabelX = TITLE_X;
		this.titleLabelY = TITLE_Y;
		this.inventoryLabelX = StorageHubMenu.INVENTORY_LEFT;
		this.inventoryLabelY = INVENTORY_LABEL_Y;
	}

	@Override
	protected void init() {
		super.init();
		this.updateRenderTransform();
		this.leftPos = 0;
		this.topPos = 0;
		this.searchField = new EditBox(
			this.font,
			this.leftPos + SEARCH_X + 4,
			this.topPos + SEARCH_Y + 3,
			SEARCH_WIDTH - 8,
			9,
			Component.translatable("gui.dekubs_storage.search")
		);
		this.searchField.setBordered(false);
		this.searchField.setMaxLength(StorageHubLimits.MAX_QUERY_LENGTH);
		this.searchField.setHint(Component.translatable("gui.dekubs_storage.search_hint").withStyle(EditBox.SEARCH_HINT_STYLE));
		this.searchField.setValue(this.searchText);
		this.searchField.setResponder(value -> {
			this.searchText = value;
			this.pendingQuery = value;
			this.lastEditAt = Util.getMillis();
		});
		this.addRenderableWidget(this.searchField);

		this.gridPrevButton = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.prev_page"),
			button -> this.onGridPage(-1)
		).bounds(this.leftPos + GRID_PREV_X, this.topPos + GRID_PAGE_Y, PAGE_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.gridNextButton = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.next_page"),
			button -> this.onGridPage(1)
		).bounds(this.leftPos + GRID_NEXT_X, this.topPos + GRID_PAGE_Y, PAGE_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.sortButton = this.addRenderableWidget(Button.builder(
			this.sortLabel(),
			button -> this.onSortToggle()
		).bounds(this.leftPos + SORT_X, this.topPos + SORT_Y, SORT_WIDTH, SORT_HEIGHT).build());
		this.installHeldButton = this.addRenderableWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.install_held"),
			button -> this.onInstallHeld()
		).bounds(this.leftPos + INSTALL_X, this.topPos + INSTALL_Y, INSTALL_WIDTH, INSTALL_HEIGHT).build());
		this.diskPrevButton = this.addRenderableWidget(Button.builder(
			Component.literal("<"),
			button -> this.onDiskPage(-1)
		).bounds(this.leftPos + DISK_PREV_X, this.topPos + DISK_PAGE_Y, DISK_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.diskNextButton = this.addRenderableWidget(Button.builder(
			Component.literal(">"),
			button -> this.onDiskPage(1)
		).bounds(this.leftPos + DISK_NEXT_X, this.topPos + DISK_PAGE_Y, DISK_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());

		this.updateSortButton();
		this.updateButtons();
	}

	private void updateRenderTransform() {
		float availableWidth = Math.max(1.0F, this.width - 2.0F * SCREEN_MARGIN);
		float availableHeight = Math.max(1.0F, this.height - 2.0F * SCREEN_MARGIN);
		this.renderScale = Math.min(1.0F, Math.min(availableWidth / IMAGE_WIDTH, availableHeight / IMAGE_HEIGHT));
		if (this.renderScale <= 0.0F) {
			this.renderScale = 0.1F;
		}
		this.renderOffsetX = (this.width - IMAGE_WIDTH * this.renderScale) / 2.0F;
		this.renderOffsetY = (this.height - IMAGE_HEIGHT * this.renderScale) / 2.0F;
	}

	private double toLogicalX(double screenX) {
		return (screenX - this.renderOffsetX) / this.renderScale;
	}

	private double toLogicalY(double screenY) {
		return (screenY - this.renderOffsetY) / this.renderScale;
	}

	private MouseButtonEvent toLogicalEvent(MouseButtonEvent event) {
		return new MouseButtonEvent(this.toLogicalX(event.x()), this.toLogicalY(event.y()), event.buttonInfo());
	}

	@Override
	protected void containerTick() {
		super.containerTick();
		if (!this.initialStateRequested) {
			this.initialStateRequested = true;
			this.sendStateRequest("", 0, 0);
		} else if (!this.pendingQuery.equals(this.lastRequestedQuery)
			&& Util.getMillis() - this.lastEditAt >= SEARCH_DEBOUNCE_MILLIS) {
			this.sendStateRequest(this.pendingQuery, 0, this.currentDiskPage);
		}
		this.updateButtons();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (event.isEscape()) {
			return super.keyPressed(event);
		}
		if (this.searchField != null && this.searchField.isFocused()) {
			this.searchField.keyPressed(event);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (this.searchField != null && this.searchField.isFocused() && this.searchField.charTyped(event)) {
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		event = this.toLogicalEvent(event);
		double localX = event.x() - this.leftPos;
		double localY = event.y() - this.topPos;
		if (isInsideGrid(localX, localY)) {
			this.clearFocus();
			int index = this.gridIndexAt(localX, localY);
			ItemStack carried = this.menu.getCarried();
			if (!carried.isEmpty()) {
				if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && index >= 0 && index < this.entries.size()) {
					ItemStack entryKey = this.entries.get(index).key();
					if (StorageHubMenu.isSameCursorKey(carried, entryKey)) {
						if (carried.getCount() < entryKey.getMaxStackSize()) {
							this.sendTake(entryKey.copyWithCount(1), 1, TakeMode.CURSOR);
						}
						return true;
					}
				}
				if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
					this.sendDepositCarried(Math.min(carried.getCount(), StorageHubLimits.MAX_TAKE_AMOUNT));
				} else if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
					this.sendDepositCarried(1);
				}
				return true;
			}
			if (index >= 0 && index < this.entries.size()) {
				StorageHubStatePayload.GridEntry entry = this.entries.get(index);
				if (event.button() == InputConstants.MOUSE_BUTTON_LEFT || event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
					int amount = event.button() == InputConstants.MOUSE_BUTTON_LEFT
						? (int) Math.min(entry.count(), (long) entry.key().getMaxStackSize())
						: 1;
					TakeMode mode = event.hasShiftDown() ? TakeMode.QUICK_MOVE : TakeMode.CURSOR;
					this.sendTake(entry.key().copyWithCount(1), amount, mode);
				}
			}
			return true;
		}
		if (isInsideDiskBay(localX, localY)) {
			this.clearFocus();
			int index = this.diskIndexAt(localX, localY);
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
				&& this.menu.getCarried().isEmpty()
				&& index >= 0
				&& index < this.diskEntries.size()) {
				this.sendRemove(this.diskEntries.get(index).diskId());
			}
			return true;
		}
		if (this.searchField != null && !this.searchField.isMouseOver(event.x(), event.y())) {
			this.clearFocus();
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		return super.mouseReleased(this.toLogicalEvent(event));
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		return super.mouseDragged(this.toLogicalEvent(event), dx / this.renderScale, dy / this.renderScale);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		return super.mouseScrolled(this.toLogicalX(x), this.toLogicalY(y), scrollX, scrollY);
	}

	@Override
	public void mouseMoved(double x, double y) {
		super.mouseMoved(this.toLogicalX(x), this.toLogicalY(y));
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractBackground(graphics, mouseX, mouseY, a);
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		graphics.blit(
			RenderPipelines.GUI_TEXTURED,
			TEXTURE,
			this.leftPos,
			this.topPos,
			0.0F,
			0.0F,
			this.imageWidth,
			this.imageHeight,
			IMAGE_WIDTH,
			IMAGE_HEIGHT
		);
		graphics.pose().popMatrix();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.physicalMouseX = mouseX;
		this.physicalMouseY = mouseY;
		int logicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		super.extractRenderState(graphics, logicalMouseX, logicalMouseY, a);
		graphics.pose().popMatrix();
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (this.hoveredSlot != null && this.hoveredSlot.hasItem()) {
			ItemStack item = this.hoveredSlot.getItem();
			if (this.menu.getCarried().isEmpty()
				|| item.getTooltipImage().map(ClientTooltipComponent::create).map(ClientTooltipComponent::showTooltipWithItemInHand).orElse(false)) {
				graphics.setTooltipForNextFrame(
					this.font,
					this.getTooltipFromContainerItem(item),
					item.getTooltipImage(),
					(int) this.physicalMouseX,
					(int) this.physicalMouseY,
					item.get(DataComponents.TOOLTIP_STYLE),
					true
				);
			}
		}
	}

	@Override
	public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		super.extractContents(graphics, mouseX, mouseY, a);
		double localX = mouseX - this.leftPos;
		double localY = mouseY - this.topPos;
		int hoveredGrid = this.gridIndexAt(localX, localY);
		if (hoveredGrid < 0 || hoveredGrid >= this.entries.size()) {
			hoveredGrid = -1;
		}
		int hoveredDisk = this.diskIndexAt(localX, localY);
		if (hoveredDisk < 0 || hoveredDisk >= this.diskEntries.size()) {
			hoveredDisk = -1;
		}
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) this.leftPos, (float) this.topPos);
		this.renderReadouts(graphics);
		this.renderGrid(graphics, hoveredGrid);
		this.renderDiskBay(graphics, hoveredDisk);
		graphics.pose().popMatrix();
		this.scheduleTooltips(graphics, mouseX, mouseY, hoveredGrid, hoveredDisk);
	}

	private void renderReadouts(GuiGraphicsExtractor graphics) {
		Component capacityText = Component.translatable(
			"gui.dekubs_storage.capacity",
			formatLong(this.usedCapacity),
			formatLong(this.totalCapacity)
		);
		graphics.text(
			this.font,
			capacityText,
			IMAGE_WIDTH - TITLE_X - this.font.width(capacityText),
			STATS_Y,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.types", this.totalTypes),
			TITLE_X,
			STATS_Y,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.items"),
			TITLE_X,
			SECTION_LABEL_Y,
			LABEL_COLOR,
			false
		);
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.disk_bay"),
			DISK_BAY_X,
			SECTION_LABEL_Y,
			LABEL_COLOR,
			false
		);
		renderPlateText(
			graphics,
			Component.translatable("gui.dekubs_storage.page", this.currentGridPage + 1, totalPages(this.totalEntries, StorageHubLimits.GRID_PAGE_SIZE)),
			GRID_X + (StorageHubLimits.GRID_COLUMNS * CELL_PITCH) / 2,
			GRID_PAGE_LABEL_Y
		);
		renderPlateText(
			graphics,
			Component.translatable("gui.dekubs_storage.page", this.currentDiskPage + 1, totalPages(this.totalDisks, StorageHubLimits.DISK_BAY_PAGE_SIZE)),
			DISK_PREV_X + (DISK_NEXT_X + DISK_BUTTON_WIDTH - DISK_PREV_X) / 2,
			DISK_PAGE_LABEL_Y
		);
		if (this.statusError != null && this.statusError != StorageError.NONE) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.statusError.translationKey()),
				IMAGE_WIDTH / 2,
				IMAGE_HEIGHT - 10,
				STATUS_COLOR
			);
		}
	}

	private void renderGrid(GuiGraphicsExtractor graphics, int hoveredIndex) {
		for (int index = 0; index < this.entries.size(); index++) {
			StorageHubStatePayload.GridEntry entry = this.entries.get(index);
			int column = index % StorageHubLimits.GRID_COLUMNS;
			int row = index / StorageHubLimits.GRID_COLUMNS;
			int slotX = GRID_X + column * CELL_PITCH;
			int slotY = GRID_Y + row * CELL_PITCH;
			if (index == hoveredIndex) {
				graphics.fill(slotX, slotY, slotX + CELL_SIZE, slotY + CELL_SIZE, HOVER_COLOR);
			}
			int itemX = slotX;
			int itemY = slotY;
			int seed = slotX + slotY * IMAGE_WIDTH;
			ItemStack key = entry.key();
			graphics.item(key, itemX, itemY, seed);
			graphics.itemDecorations(this.font, key, itemX, itemY, null);
			if (entry.count() > 1L) {
				renderGridCount(graphics, formatCount(entry.count()), slotX, slotY);
			}
		}
		if (this.entries.isEmpty()) {
			renderEmptyMessage(
				graphics,
				Component.translatable("gui.dekubs_storage.empty_grid"),
				GRID_X + (StorageHubLimits.GRID_COLUMNS * CELL_PITCH) / 2,
				GRID_Y + (StorageHubLimits.GRID_ROWS * CELL_PITCH) / 2
			);
		}
	}

	private void renderGridCount(GuiGraphicsExtractor graphics, String countText, int slotX, int slotY) {
		float scaledWidth = this.font.width(countText) * COUNT_SCALE;
		float x = slotX + CELL_SIZE - 1 - scaledWidth;
		float y = slotY + CELL_SIZE - 1 - this.font.lineHeight * COUNT_SCALE;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(COUNT_SCALE, COUNT_SCALE);
		graphics.text(this.font, countText, 0, 0, EMPTY_TEXT_COLOR, true);
		graphics.pose().popMatrix();
	}

	private void renderEmptyMessage(GuiGraphicsExtractor graphics, Component message, int centerX, int centerY) {
		renderPlateText(graphics, message, centerX, centerY - 4);
	}

	private void renderPlateText(GuiGraphicsExtractor graphics, Component message, int centerX, int textY) {
		int textWidth = this.font.width(message);
		int textX = centerX - textWidth / 2;
		graphics.fill(textX - 3, textY - 2, textX + textWidth + 3, textY + 10, EMPTY_PLATE_COLOR);
		graphics.text(this.font, message, textX, textY, EMPTY_TEXT_COLOR, false);
	}

	private void renderDiskBay(GuiGraphicsExtractor graphics, int hoveredIndex) {
		for (int index = 0; index < this.diskEntries.size(); index++) {
			StorageHubStatePayload.DiskBayEntry entry = this.diskEntries.get(index);
			int column = index % StorageHubLimits.DISK_BAY_COLUMNS;
			int row = index / StorageHubLimits.DISK_BAY_COLUMNS;
			int slotX = DISK_BAY_X + column * CELL_PITCH;
			int slotY = DISK_BAY_Y + row * CELL_PITCH;
			if (index == hoveredIndex) {
				graphics.fill(slotX, slotY, slotX + CELL_SIZE, slotY + CELL_SIZE, HOVER_COLOR);
			}
			int itemX = slotX;
			int itemY = slotY;
			graphics.item(entry.stack(), itemX, itemY, slotX + slotY * IMAGE_WIDTH);
			graphics.itemDecorations(this.font, entry.stack(), itemX, itemY, null);
		}
		if (this.diskEntries.isEmpty()) {
			renderEmptyMessage(
				graphics,
				Component.translatable("gui.dekubs_storage.empty_disks"),
				DISK_BAY_X + (StorageHubLimits.DISK_BAY_COLUMNS * CELL_PITCH) / 2,
				DISK_BAY_Y + (StorageHubLimits.DISK_BAY_ROWS * CELL_PITCH) / 2
			);
		}
	}

	private void scheduleTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int hoveredGrid, int hoveredDisk) {
		if (!this.menu.getCarried().isEmpty()) {
			return;
		}
		if (hoveredGrid >= 0 && hoveredGrid < this.entries.size()) {
			StorageHubStatePayload.GridEntry entry = this.entries.get(hoveredGrid);
			List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, entry.key()));
			lines.add(Component.translatable("gui.dekubs_storage.tooltip.count", formatLong(entry.count())).withStyle(ChatFormatting.GRAY));
			graphics.setTooltipForNextFrame(
				this.font,
				lines,
				entry.key().getTooltipImage(),
				(int) this.physicalMouseX,
				(int) this.physicalMouseY,
				entry.key().get(DataComponents.TOOLTIP_STYLE),
				true
			);
		} else if (hoveredDisk >= 0 && hoveredDisk < this.diskEntries.size()) {
			StorageHubStatePayload.DiskBayEntry entry = this.diskEntries.get(hoveredDisk);
			List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, entry.stack()));
			if (!entry.stack().has(ModComponents.DISK_SUMMARY)) {
				lines.add(Component.translatable("tooltip.dekubs_storage.disk.capacity", formatLong(entry.capacity())).withStyle(ChatFormatting.GRAY));
				lines.add(Component.translatable("tooltip.dekubs_storage.disk.stored", formatLong(entry.stored())).withStyle(ChatFormatting.GRAY));
			}
			lines.add(Component.translatable("gui.dekubs_storage.tooltip.remove_disk").withStyle(ChatFormatting.GRAY));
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

	public void acceptState(StorageHubStatePayload payload) {
		if (payload == null || payload.networkId() == null || !payload.networkId().equals(this.menu.networkId())) {
			return;
		}
		if (payload.requestId() != this.latestRequestId || payload.requestId() < this.lastAppliedRequestId) {
			return;
		}
		this.lastAppliedRequestId = payload.requestId();
		this.currentSort = payload.sort() == null ? StorageHubLimits.DEFAULT_SORT : payload.sort();
		this.currentGridPage = Math.max(0, payload.gridPage());
		this.currentDiskPage = Math.max(0, payload.diskPage());
		this.totalDisks = Math.max(0, payload.totalDisks());
		this.totalEntries = Math.max(0, payload.totalEntries());
		this.totalTypes = Math.max(0, payload.totalTypes());
		this.usedCapacity = Math.max(0L, payload.usedCapacity());
		this.totalCapacity = Math.max(0L, payload.totalCapacity());
		this.entries = payload.entries() == null ? List.of() : List.copyOf(payload.entries());
		this.diskEntries = payload.diskEntries() == null ? List.of() : List.copyOf(payload.diskEntries());
		this.updateSortButton();
		this.updateButtons();
	}

	public void acceptActionResult(ActionResultPayload payload) {
		if (payload == null || payload.networkId() == null || !payload.networkId().equals(this.menu.networkId())) {
			return;
		}
		if (payload.success() || payload.error() == null || payload.error() == StorageError.NONE) {
			this.statusError = null;
		} else {
			this.statusError = payload.error();
		}
	}

	private void onGridPage(int delta) {
		int target = this.currentGridPage + delta;
		if (target < 0 || target >= totalPages(this.totalEntries, StorageHubLimits.GRID_PAGE_SIZE)) {
			return;
		}
		this.sendStateRequest(this.pendingQuery, target, this.currentDiskPage);
		this.updateButtons();
	}

	private void onDiskPage(int delta) {
		int target = this.currentDiskPage + delta;
		if (target < 0 || target >= totalPages(this.totalDisks, StorageHubLimits.DISK_BAY_PAGE_SIZE)) {
			return;
		}
		this.sendStateRequest(this.pendingQuery, this.currentGridPage, target);
		this.updateButtons();
	}

	private void onSortToggle() {
		this.currentSort = this.currentSort == StorageSort.NAME_ASC ? StorageSort.COUNT_DESC : StorageSort.NAME_ASC;
		this.updateSortButton();
		this.sendStateRequest(this.pendingQuery, 0, this.currentDiskPage);
		this.updateButtons();
	}

	private void onInstallHeld() {
		this.statusError = null;
		ClientPlayNetworking.send(new InstallHeldDiskPayload(this.menu.networkId()));
	}

	private void sendTake(ItemStack key, int amount, TakeMode mode) {
		this.statusError = null;
		ClientPlayNetworking.send(new TakeItemPayload(
			this.menu.networkId(),
			key,
			Math.max(StorageHubLimits.MIN_TAKE_AMOUNT, amount),
			mode
		));
	}

	private void sendDepositCarried(int amount) {
		this.statusError = null;
		int clampedAmount = Math.max(StorageHubLimits.MIN_TAKE_AMOUNT, Math.min(amount, StorageHubLimits.MAX_TAKE_AMOUNT));
		ClientPlayNetworking.send(new DepositCarriedPayload(this.menu.networkId(), clampedAmount));
	}

	private void sendRemove(UUID diskId) {
		this.statusError = null;
		ClientPlayNetworking.send(new RemoveDiskPayload(this.menu.networkId(), diskId));
	}

	private void sendStateRequest(String query, int gridPage, int diskPage) {
		String safeQuery = query == null ? "" : query;
		if (safeQuery.length() > StorageHubLimits.MAX_QUERY_LENGTH) {
			safeQuery = safeQuery.substring(0, StorageHubLimits.MAX_QUERY_LENGTH);
		}
		this.pendingQuery = safeQuery;
		this.lastRequestedQuery = safeQuery;
		this.currentGridPage = Math.max(0, gridPage);
		this.currentDiskPage = Math.max(0, diskPage);
		this.latestRequestId = this.nextRequestId++;
		this.statusError = null;
		ClientPlayNetworking.send(new StorageStateRequestPayload(
			this.menu.networkId(),
			this.latestRequestId,
			safeQuery,
			this.currentGridPage,
			this.currentDiskPage,
			this.currentSort
		));
	}

	private void updateButtons() {
		int gridPages = totalPages(this.totalEntries, StorageHubLimits.GRID_PAGE_SIZE);
		if (this.gridPrevButton != null) {
			this.gridPrevButton.active = this.currentGridPage > 0;
		}
		if (this.gridNextButton != null) {
			this.gridNextButton.active = this.currentGridPage + 1 < gridPages;
		}
		int diskPages = totalPages(this.totalDisks, StorageHubLimits.DISK_BAY_PAGE_SIZE);
		if (this.diskPrevButton != null) {
			this.diskPrevButton.active = this.currentDiskPage > 0;
		}
		if (this.diskNextButton != null) {
			this.diskNextButton.active = this.currentDiskPage + 1 < diskPages;
		}
		if (this.installHeldButton != null) {
			this.installHeldButton.active = DiskTiers.isDiskItem(this.menu.getCarried());
		}
	}

	private void updateSortButton() {
		if (this.sortButton != null) {
			this.sortButton.setMessage(this.sortLabel());
		}
	}

	private Component sortLabel() {
		return Component.translatable(
			this.currentSort == StorageSort.COUNT_DESC
				? "gui.dekubs_storage.sort.count"
				: "gui.dekubs_storage.sort.name"
		);
	}

	private boolean isInsideGrid(double localX, double localY) {
		return localX >= GRID_X
			&& localX < GRID_X + StorageHubLimits.GRID_COLUMNS * CELL_PITCH
			&& localY >= GRID_Y
			&& localY < GRID_Y + StorageHubLimits.GRID_ROWS * CELL_PITCH;
	}

	private boolean isInsideDiskBay(double localX, double localY) {
		return localX >= DISK_BAY_X
			&& localX < DISK_BAY_X + StorageHubLimits.DISK_BAY_COLUMNS * CELL_PITCH
			&& localY >= DISK_BAY_Y
			&& localY < DISK_BAY_Y + StorageHubLimits.DISK_BAY_ROWS * CELL_PITCH;
	}

	private int gridIndexAt(double localX, double localY) {
		if (!isInsideGrid(localX, localY)) {
			return -1;
		}
		int column = (int) ((localX - GRID_X) / CELL_PITCH);
		int row = (int) ((localY - GRID_Y) / CELL_PITCH);
		double withinX = localX - GRID_X - column * CELL_PITCH;
		double withinY = localY - GRID_Y - row * CELL_PITCH;
		if (withinX >= CELL_SIZE || withinY >= CELL_SIZE) {
			return -1;
		}
		return row * StorageHubLimits.GRID_COLUMNS + column;
	}

	private int diskIndexAt(double localX, double localY) {
		if (!isInsideDiskBay(localX, localY)) {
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

	private static int totalPages(int totalItems, int pageSize) {
		int total = Math.max(0, totalItems);
		return (int) Math.max(1L, ((long) total + pageSize - 1L) / pageSize);
	}

	private static String formatLong(long value) {
		return String.format(Locale.ROOT, "%,d", value);
	}

	private static String formatCount(long count) {
		if (count < 1_000L) {
			return Long.toString(count);
		}
		if (count < 1_000_000L) {
			return compactCount(count, 1_000L, "K");
		}
		if (count < 1_000_000_000L) {
			return compactCount(count, 1_000_000L, "M");
		}
		if (count < 1_000_000_000_000L) {
			return compactCount(count, 1_000_000_000L, "B");
		}
		return compactCount(count, 1_000_000_000_000L, "T");
	}

	private static String compactCount(long count, long unit, String suffix) {
		double value = (double) count / unit;
		if (value >= 100.0 || count % unit == 0L) {
			return String.format(Locale.ROOT, "%.0f%s", value, suffix);
		}
		return String.format(Locale.ROOT, "%.1f%s", value, suffix);
	}
}
