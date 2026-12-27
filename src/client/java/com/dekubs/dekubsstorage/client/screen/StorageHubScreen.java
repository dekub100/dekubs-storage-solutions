package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.DekubsStorage;
import com.dekubs.dekubsstorage.menu.StorageHubMenu;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.DepositCarriedPayload;
import com.dekubs.dekubsstorage.network.InstallDiskPayload;
import com.dekubs.dekubsstorage.network.RemoveDiskPayload;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageSort;
import com.dekubs.dekubsstorage.network.StorageStateRequestPayload;
import com.dekubs.dekubsstorage.network.StorageViewerPagePayload;
import com.dekubs.dekubsstorage.network.StorageViewerRequestPayload;
import com.dekubs.dekubsstorage.network.TakeItemPayload;
import com.dekubs.dekubsstorage.network.TakeMode;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.recipebook.CraftingRecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class StorageHubScreen extends AbstractContainerScreen<StorageHubMenu> implements RecipeUpdateListener {
	private static final Identifier TEXTURE = DekubsStorage.id("textures/gui/storage_hub.png");

	private static final int IMAGE_WIDTH = 376;
	private static final int IMAGE_HEIGHT = 360;

	private static final int TITLE_X = 16;
	private static final int TITLE_Y = 6;
	private static final int STATS_Y = 17;
	private static final int SEARCH_X = 16;
	private static final int SEARCH_Y = 28;
	private static final int SEARCH_WIDTH = 344;
	private static final int SEARCH_HEIGHT = 14;
	private static final int SORT_X = 16;
	private static final int SORT_Y = 44;
	private static final int SORT_WIDTH = 108;
	private static final int SORT_HEIGHT = 14;

	private static final int SECTION_LABEL_Y = 62;
	private static final int GRID_X = 16;
	private static final int GRID_Y = 72;
	private static final int CELL_SIZE = 16;
	private static final int CELL_PITCH = 18;
	private static final int DISK_BAY_X = StorageHubMenu.INVENTORY_LEFT;
	private static final int DISK_BAY_Y = 72;
	private static final int CRAFTING_X = StorageHubMenu.CRAFT_GRID_LEFT;
	private static final int CRAFTING_Y = StorageHubMenu.CRAFT_GRID_TOP;
	private static final int CRAFTING_LABEL_Y = 222;
	private static final int CRAFTING_ARROW_X = 80;
	private static final int CRAFTING_ARROW_Y = 256;
	private static final int RECIPE_BOOK_BUTTON_X = 132;
	private static final int RECIPE_BOOK_BUTTON_Y = 40;
	private static final int RECIPE_BOOK_BUTTON_WIDTH = 20;
	private static final int RECIPE_BOOK_BUTTON_HEIGHT = 18;

	private static final int GRID_PREV_X = 120;
	private static final int GRID_PREV_Y = 234;
	private static final int GRID_PAGE_LABEL_Y = 252;
	private static final int PAGE_BUTTON_WIDTH = 56;
	private static final int PAGE_BUTTON_HEIGHT = 14;
	private static final int GRID_NEXT_X = 120;
	private static final int GRID_NEXT_Y = 266;

	private static final int DISK_PAGE_Y = 236;
	private static final int DISK_PAGE_LABEL_Y = 252;
	private static final int DISK_PREV_X = 196;
	private static final int DISK_BUTTON_WIDTH = 17;
	private static final int DISK_NEXT_X = 215;

	private static final int INVENTORY_LABEL_Y = 264;
	private static final float COUNT_SCALE = 0.75F;
	private static final int SCREEN_MARGIN = 4;
	private static final int LABEL_COLOR = 0xFF404040;
	private static final int STATUS_COLOR = 0xFFFF5555;
	private static final int EMPTY_PLATE_COLOR = 0xD0202020;
	private static final int EMPTY_TEXT_COLOR = 0xFFFFFFFF;
	private static final Identifier SLOT_HIGHLIGHT_BACK = Identifier.withDefaultNamespace("container/slot_highlight_back");
	private static final Identifier SLOT_HIGHLIGHT_FRONT = Identifier.withDefaultNamespace("container/slot_highlight_front");
	private static final long SEARCH_DEBOUNCE_MILLIS = 50L;

	private final CraftingRecipeBookComponent recipeBook;
	private EditBox searchField;
	private Button gridPrevButton;
	private Button gridNextButton;
	private Button diskPrevButton;
	private Button diskNextButton;
	private Button sortButton;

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
	private int diskPages = 1;
	private int totalEntries;
	private long usedCapacity;
	private long totalCapacity;
	private List<StorageHubStatePayload.GridEntry> entries = List.of();
	private List<StorageHubStatePayload.DiskBayEntry> diskEntries = List.of();
	private final List<StorageHubStatePayload.GridEntry> viewerEntries = new ArrayList<>();
	private final Set<Integer> viewerPagesReceived = new HashSet<>();
	private int viewerRequestId;
	private int viewerPagesTotal;
	private long lastViewerUsedCapacity = -1L;
	private long lastViewerTotalCapacity = -1L;
	private int lastViewerTotalEntries = -1;
	private @Nullable StorageError statusError;
	private float renderScale = 1.0F;
	private float renderOffsetX;
	private float renderOffsetY;
	private double physicalMouseX;
	private double physicalMouseY;
	private int lastLogicalMouseX;
	private int lastLogicalMouseY;
	private @Nullable Slot renderHoveredSlot;
	private boolean suppressSlotHover;
	private boolean quickMoveDragging;
	private double lastQuickMoveX;
	private double lastQuickMoveY;
	private final Set<Integer> quickMovedSlots = new HashSet<>();

	public StorageHubScreen(StorageHubMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title, IMAGE_WIDTH, IMAGE_HEIGHT);
		this.titleLabelX = TITLE_X;
		this.titleLabelY = TITLE_Y;
		this.inventoryLabelX = StorageHubMenu.INVENTORY_LEFT;
		this.inventoryLabelY = INVENTORY_LABEL_Y;
		this.recipeBook = new CraftingRecipeBookComponent(menu);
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
		this.addWidget(this.searchField);

		this.gridPrevButton = this.addWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.prev_page"),
			button -> this.onGridPage(-1)
		).bounds(this.leftPos + GRID_PREV_X, this.topPos + GRID_PREV_Y, PAGE_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.gridNextButton = this.addWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.next_page"),
			button -> this.onGridPage(1)
		).bounds(this.leftPos + GRID_NEXT_X, this.topPos + GRID_NEXT_Y, PAGE_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.sortButton = this.addWidget(Button.builder(
			this.sortLabel(),
			button -> this.onSortToggle()
		).bounds(this.leftPos + SORT_X, this.topPos + SORT_Y, SORT_WIDTH, SORT_HEIGHT).build());
		this.diskPrevButton = this.addWidget(Button.builder(
			Component.literal("<"),
			button -> this.onDiskPage(-1)
		).bounds(this.leftPos + DISK_PREV_X, this.topPos + DISK_PAGE_Y, DISK_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.diskNextButton = this.addWidget(Button.builder(
			Component.literal(">"),
			button -> this.onDiskPage(1)
		).bounds(this.leftPos + DISK_NEXT_X, this.topPos + DISK_PAGE_Y, DISK_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.addWidget(new ImageButton(
			this.leftPos + RECIPE_BOOK_BUTTON_X,
			this.topPos + RECIPE_BOOK_BUTTON_Y,
			RECIPE_BOOK_BUTTON_WIDTH,
			RECIPE_BOOK_BUTTON_HEIGHT,
			RecipeBookComponent.RECIPE_BUTTON_SPRITES,
			button -> this.recipeBook.toggleVisibility()
		));
		int bookLeft = (this.width - 147) / 2;
		int bookTop = (this.height - 166) / 2;
		this.recipeBook.init(2 * (bookLeft + 86) + 147, 2 * bookTop + 166, this.minecraft, false);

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
		this.recipeBook.tick();
		this.updateButtons();
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!event.isEscape() && this.searchField != null && this.searchField.isFocused()) {
			this.searchField.keyPressed(event);
			return true;
		}
		if (event.isEscape() && this.recipeBook.isVisible()) {
			this.recipeBook.toggleVisibility();
			return true;
		}
		if (this.recipeBook.keyPressed(event)) {
			return true;
		}
		this.hoveredSlot = this.findHoveredSlot(this.lastLogicalMouseX, this.lastLogicalMouseY);
		try {
			return super.keyPressed(event);
		} finally {
			this.hoveredSlot = null;
		}
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (this.searchField != null && this.searchField.isFocused() && this.searchField.charTyped(event)) {
			return true;
		}
		if (this.recipeBook.charTyped(event)) {
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.recipeBook.isVisible() && this.isMouseOverRecipeBook(event.x(), event.y())) {
			this.clearFocus();
			if (this.searchField != null) {
				this.searchField.setFocused(false);
			}
			this.recipeBook.mouseClicked(event, doubleClick);
			return true;
		}
		MouseButtonEvent physicalEvent = event;
		MouseButtonEvent logicalEvent = this.toLogicalEvent(event);
		this.quickMoveDragging = false;
		this.quickMovedSlots.clear();
		double localX = logicalEvent.x() - this.leftPos;
		double localY = logicalEvent.y() - this.topPos;
		if (isInsideGrid(localX, localY)) {
			this.clearFocus();
			int index = this.gridIndexAt(localX, localY);
			ItemStack carried = this.menu.getCarried();
			if (!carried.isEmpty()) {
				if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_RIGHT && index >= 0 && index < this.entries.size()) {
					ItemStack entryKey = this.entries.get(index).key();
					if (StorageHubMenu.isSameCursorKey(carried, entryKey)) {
						if (carried.getCount() < entryKey.getMaxStackSize()) {
							this.sendTake(entryKey.copyWithCount(1), 1, TakeMode.CURSOR);
						}
						return true;
					}
				}
				if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT) {
					this.sendDepositCarried(Math.min(carried.getCount(), StorageHubLimits.MAX_TAKE_AMOUNT));
				} else if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
					this.sendDepositCarried(1);
				}
				return true;
			}
			if (index >= 0 && index < this.entries.size()) {
				StorageHubStatePayload.GridEntry entry = this.entries.get(index);
				if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT || logicalEvent.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
					int amount = logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT
						? (int) Math.min(entry.count(), (long) entry.key().getMaxStackSize())
						: 1;
					TakeMode mode = logicalEvent.hasShiftDown() ? TakeMode.QUICK_MOVE : TakeMode.CURSOR;
					this.sendTake(entry.key().copyWithCount(1), amount, mode);
				}
			}
			return true;
		}
		if (isInsideDiskBay(localX, localY)) {
			this.clearFocus();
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
		if (this.searchField != null && !this.searchField.isMouseOver(logicalEvent.x(), logicalEvent.y())) {
			this.clearFocus();
		}
		if (this.handleWidgetClick(logicalEvent, doubleClick)) {
			return true;
		}
		this.hoveredSlot = this.findHoveredSlot((int) Math.round(logicalEvent.x()), (int) Math.round(logicalEvent.y()));
		if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT
			&& logicalEvent.hasShiftDown()
			&& this.menu.getCarried().isEmpty()
			&& this.hoveredSlot != null
			&& this.hoveredSlot.index >= StorageHubMenu.PLAYER_SLOT_START
			&& this.hoveredSlot.index < StorageHubMenu.PLAYER_SLOT_END) {
			this.quickMoveDragging = true;
			this.lastQuickMoveX = logicalEvent.x();
			this.lastQuickMoveY = logicalEvent.y();
			this.quickMovedSlots.add(this.hoveredSlot.index);
		}
		try {
			return super.mouseClicked(physicalEvent, doubleClick);
		} finally {
			this.hoveredSlot = null;
		}
	}

	private boolean handleWidgetClick(MouseButtonEvent logicalEvent, boolean doubleClick) {
		for (GuiEventListener child : this.children()) {
			if (child.isMouseOver(logicalEvent.x(), logicalEvent.y()) && child.mouseClicked(logicalEvent, doubleClick)) {
				if (child.shouldTakeFocusAfterInteraction()) {
					this.setFocused(child);
					if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT) {
						this.setDragging(true);
					}
				}
				return true;
			}
		}
		return false;
	}

	@Override
	public Optional<GuiEventListener> getChildAt(double x, double y) {
		return Optional.empty();
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
		return super.hasClickedOutside(this.toLogicalX(mouseX), this.toLogicalY(mouseY), guiLeft, guiTop);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (this.recipeBook.isVisible() && this.isMouseOverRecipeBook(event.x(), event.y())) {
			return true;
		}
		MouseButtonEvent logicalEvent = this.toLogicalEvent(event);
		this.quickMoveDragging = false;
		this.quickMovedSlots.clear();
		GuiEventListener focused = this.getFocused();
		boolean wasDragging = this.isDragging();
		this.setDragging(false);
		this.hoveredSlot = this.findHoveredSlot((int) Math.round(logicalEvent.x()), (int) Math.round(logicalEvent.y()));
		boolean handled;
		try {
			handled = super.mouseReleased(event);
		} finally {
			this.hoveredSlot = null;
		}
		if (wasDragging && focused != null) {
			focused.mouseReleased(logicalEvent);
			return true;
		}
		return handled;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (this.recipeBook.isVisible() && this.recipeBook.mouseDragged(event, dx, dy)) {
			return true;
		}
		if (this.isDragging() && this.getFocused() != null) {
			return this.getFocused().mouseDragged(this.toLogicalEvent(event), dx / this.renderScale, dy / this.renderScale);
		}
		if (this.quickMoveDragging) {
			MouseButtonEvent logicalEvent = this.toLogicalEvent(event);
			if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT
				&& logicalEvent.hasShiftDown()
				&& this.menu.getCarried().isEmpty()) {
				this.handleQuickMoveDrag(logicalEvent.x(), logicalEvent.y());
				return true;
			}
			this.quickMoveDragging = false;
			this.quickMovedSlots.clear();
		}
		return super.mouseDragged(event, dx, dy);
	}

	private void handleQuickMoveDrag(double x, double y) {
		double startX = this.lastQuickMoveX;
		double startY = this.lastQuickMoveY;
		double deltaX = x - startX;
		double deltaY = y - startY;
		if (deltaX == 0.0 && deltaY == 0.0) {
			return;
		}
		List<Slot> candidates = new ArrayList<>();
		for (int index = StorageHubMenu.PLAYER_SLOT_START;
			index < this.menu.slots.size() && index < StorageHubMenu.PLAYER_SLOT_END;
			index++) {
			Slot slot = this.menu.slots.get(index);
			if (!slot.isActive()
				|| !slot.hasItem()
				|| this.quickMovedSlots.contains(slot.index)) {
				continue;
			}
			if (segmentIntersectsRect(startX, startY, x, y, slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17)) {
				candidates.add(slot);
			}
		}
		this.lastQuickMoveX = x;
		this.lastQuickMoveY = y;
		if (candidates.isEmpty()) {
			return;
		}
		candidates.sort(Comparator.comparingDouble(slot -> segmentProgress(startX, startY, deltaX, deltaY, slot.x + 8, slot.y + 8)));
		for (Slot slot : candidates) {
			if (!slot.hasItem() || !this.quickMovedSlots.add(slot.index)) {
				continue;
			}
			this.slotClicked(slot, slot.index, 0, ContainerInput.QUICK_MOVE);
		}
	}

	private static double segmentProgress(double startX, double startY, double deltaX, double deltaY, double targetX, double targetY) {
		double lengthSquared = deltaX * deltaX + deltaY * deltaY;
		if (lengthSquared == 0.0) {
			return 0.0;
		}
		return ((targetX - startX) * deltaX + (targetY - startY) * deltaY) / lengthSquared;
	}

	private static boolean segmentIntersectsRect(
		double startX,
		double startY,
		double endX,
		double endY,
		double minX,
		double minY,
		double maxX,
		double maxY
	) {
		double deltaX = endX - startX;
		double deltaY = endY - startY;
		double tMin = 0.0;
		double tMax = 1.0;
		if (Math.abs(deltaX) < 1.0E-9) {
			if (startX < minX || startX > maxX) {
				return false;
			}
		} else {
			double t1 = (minX - startX) / deltaX;
			double t2 = (maxX - startX) / deltaX;
			if (t1 > t2) {
				double swap = t1;
				t1 = t2;
				t2 = swap;
			}
			tMin = Math.max(tMin, t1);
			tMax = Math.min(tMax, t2);
			if (tMin > tMax) {
				return false;
			}
		}
		if (Math.abs(deltaY) < 1.0E-9) {
			if (startY < minY || startY > maxY) {
				return false;
			}
		} else {
			double t1 = (minY - startY) / deltaY;
			double t2 = (maxY - startY) / deltaY;
			if (t1 > t2) {
				double swap = t1;
				t1 = t2;
				t2 = swap;
			}
			tMin = Math.max(tMin, t1);
			tMax = Math.min(tMax, t2);
			if (tMin > tMax) {
				return false;
			}
		}
		return tMin <= tMax;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		double logicalX = this.toLogicalX(x);
		double logicalY = this.toLogicalY(y);
		this.hoveredSlot = this.findHoveredSlot((int) logicalX, (int) logicalY);
		try {
			return super.mouseScrolled(logicalX, logicalY, scrollX, scrollY);
		} finally {
			this.hoveredSlot = null;
		}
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
		this.lastLogicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		this.lastLogicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		super.extractLabels(graphics, mouseX, mouseY);
		graphics.pose().popMatrix();
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		if (this.renderHoveredSlot != null && this.renderHoveredSlot.isHighlightable()) {
			renderSlotHighlightBack(graphics, this.renderHoveredSlot.x, this.renderHoveredSlot.y);
		}
		super.extractSlots(graphics, (int) Math.round(this.toLogicalX(mouseX)), (int) Math.round(this.toLogicalY(mouseY)));
		if (this.recipeBook.isVisible()) {
			this.recipeBook.extractGhostRecipe(graphics, true);
		}
		if (this.renderHoveredSlot != null && this.renderHoveredSlot.isHighlightable()) {
			renderSlotHighlightFront(graphics, this.renderHoveredSlot.x, this.renderHoveredSlot.y);
		}
		graphics.pose().popMatrix();
	}

	private static void renderSlotHighlightBack(GuiGraphicsExtractor graphics, int slotX, int slotY) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_BACK, slotX - 4, slotY - 4, 24, 24);
	}

	private static void renderSlotHighlightFront(GuiGraphicsExtractor graphics, int slotX, int slotY) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_FRONT, slotX - 4, slotY - 4, 24, 24);
	}

	@Override
	protected boolean isHovering(int left, int top, int w, int h, double mouseX, double mouseY) {
		if (this.suppressSlotHover) {
			return false;
		}
		return super.isHovering(left, top, w, h, this.toLogicalX(mouseX), this.toLogicalY(mouseY));
	}

	private @Nullable Slot findHoveredSlot(int mouseX, int mouseY) {
		for (Slot slot : this.menu.slots) {
			if (slot.isActive()
				&& mouseX >= slot.x - 1 && mouseX < slot.x + 17
				&& mouseY >= slot.y - 1 && mouseY < slot.y + 17) {
				return slot;
			}
		}
		return null;
	}

	@Override
	public void extractCarriedItem(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int logicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		super.extractCarriedItem(graphics, logicalMouseX, logicalMouseY);
		graphics.pose().popMatrix();
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		boolean overRecipeBook = this.recipeBook.isVisible() && this.isMouseOverRecipeBook(this.physicalMouseX, this.physicalMouseY);
		if (!overRecipeBook && this.renderHoveredSlot != null && this.renderHoveredSlot.hasItem()) {
			ItemStack item = this.renderHoveredSlot.getItem();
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
		if (this.recipeBook.isVisible()) {
			this.recipeBook.extractTooltip(graphics, mouseX, mouseY, this.renderHoveredSlot);
		}
	}

	@Override
	public void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		int logicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		this.renderHoveredSlot = this.findHoveredSlot(logicalMouseX, logicalMouseY);
		this.suppressSlotHover = true;
		try {
			super.extractContents(graphics, mouseX, mouseY, a);
		} finally {
			this.suppressSlotHover = false;
		}
		double localX = logicalMouseX - this.leftPos;
		double localY = logicalMouseY - this.topPos;
		int hoveredGrid = this.gridIndexAt(localX, localY);
		int hoveredDisk = this.diskIndexAt(localX, localY);
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		this.renderReadouts(graphics);
		this.renderGrid(graphics, hoveredGrid);
		this.renderDiskBay(graphics, hoveredDisk);
		this.renderWidgets(graphics, logicalMouseX, logicalMouseY, a);
		graphics.pose().popMatrix();
		if (this.recipeBook.isVisible()) {
			this.recipeBook.extractRenderState(graphics, mouseX, mouseY, a);
		}
		this.scheduleTooltips(graphics, logicalMouseX, logicalMouseY, hoveredGrid, hoveredDisk);
	}

	private void renderWidgets(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		for (GuiEventListener child : this.children()) {
			if (child instanceof Renderable renderable) {
				renderable.extractRenderState(graphics, mouseX, mouseY, a);
			}
		}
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
		graphics.text(
			this.font,
			Component.translatable("gui.dekubs_storage.crafting"),
			CRAFTING_X,
			CRAFTING_LABEL_Y,
			LABEL_COLOR,
			false
		);
		graphics.text(this.font, ">", CRAFTING_ARROW_X, CRAFTING_ARROW_Y, LABEL_COLOR, false);
		renderPlateText(
			graphics,
			Component.translatable("gui.dekubs_storage.page", this.currentGridPage + 1, totalPages(this.totalEntries, StorageHubLimits.GRID_PAGE_SIZE)),
			GRID_PREV_X + PAGE_BUTTON_WIDTH / 2,
			GRID_PAGE_LABEL_Y
		);
		renderPlateText(
			graphics,
			Component.translatable("gui.dekubs_storage.page", this.currentDiskPage + 1, this.diskPages),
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
		int cellCount = StorageHubLimits.GRID_COLUMNS * StorageHubLimits.GRID_ROWS;
		for (int index = 0; index < cellCount; index++) {
			int column = index % StorageHubLimits.GRID_COLUMNS;
			int row = index / StorageHubLimits.GRID_COLUMNS;
			int slotX = GRID_X + column * CELL_PITCH;
			int slotY = GRID_Y + row * CELL_PITCH;
			if (index == hoveredIndex) {
				renderSlotHighlightBack(graphics, slotX, slotY);
			}
			if (index < this.entries.size()) {
				StorageHubStatePayload.GridEntry entry = this.entries.get(index);
				int seed = slotX + slotY * IMAGE_WIDTH;
				ItemStack key = entry.key();
				graphics.item(key, slotX, slotY, seed);
				graphics.itemDecorations(this.font, key, slotX, slotY, null);
				if (entry.count() > 1L) {
					renderGridCount(graphics, formatCount(entry.count()), slotX, slotY);
				}
			}
			if (index == hoveredIndex) {
				renderSlotHighlightFront(graphics, slotX, slotY);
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
				graphics.item(entry.stack(), slotX, slotY, slotX + slotY * IMAGE_WIDTH);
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

	private void scheduleTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int hoveredGrid, int hoveredDisk) {
		if (!this.menu.getCarried().isEmpty()
			|| (this.recipeBook.isVisible() && this.isMouseOverRecipeBook(this.physicalMouseX, this.physicalMouseY))) {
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
		} else if (hoveredDisk >= 0) {
			StorageHubStatePayload.DiskBayEntry entry = this.diskEntryAtCell(hoveredDisk);
			if (entry != null) {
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
		this.diskPages = Math.max(1, payload.diskPages());
		this.totalEntries = Math.max(0, payload.totalEntries());
		this.usedCapacity = Math.max(0L, payload.usedCapacity());
		this.totalCapacity = Math.max(0L, payload.totalCapacity());
		this.entries = payload.entries() == null ? List.of() : List.copyOf(payload.entries());
		this.diskEntries = payload.diskEntries() == null ? List.of() : List.copyOf(payload.diskEntries());
		boolean storageChanged = this.lastViewerUsedCapacity != this.usedCapacity
			|| this.lastViewerTotalCapacity != this.totalCapacity
			|| this.lastViewerTotalEntries != this.totalEntries;
		this.lastViewerUsedCapacity = this.usedCapacity;
		this.lastViewerTotalCapacity = this.totalCapacity;
		this.lastViewerTotalEntries = this.totalEntries;
		if (storageChanged) {
			this.requestViewerSync();
		}
		this.updateSortButton();
		this.updateButtons();
	}

	private void requestViewerSync() {
		this.viewerRequestId++;
		this.viewerPagesTotal = 0;
		this.viewerPagesReceived.clear();
		this.viewerEntries.clear();
		this.menu.setClientViewerEntries(List.of());
		ClientPlayNetworking.send(new StorageViewerRequestPayload(this.menu.networkId(), this.viewerRequestId, 0));
	}

	public void acceptViewerPage(StorageViewerPagePayload payload) {
		if (payload == null || payload.networkId() == null || !payload.networkId().equals(this.menu.networkId())) {
			return;
		}
		if (payload.requestId() != this.viewerRequestId) {
			return;
		}
		int totalPages = Math.max(1, payload.totalPages());
		if (this.viewerPagesTotal == 0) {
			this.viewerPagesTotal = totalPages;
			for (int page = 1; page < totalPages; page++) {
				ClientPlayNetworking.send(new StorageViewerRequestPayload(this.menu.networkId(), this.viewerRequestId, page));
			}
		}
		int page = payload.page();
		if (page < 0 || page >= totalPages || !this.viewerPagesReceived.add(page)) {
			return;
		}
		if (payload.entries() != null) {
			this.viewerEntries.addAll(payload.entries());
		}
		this.menu.setClientViewerEntries(new ArrayList<>(this.viewerEntries));
	}

	@Override
	public void recipesUpdated() {
		this.recipeBook.recipesUpdated();
	}

	@Override
	public void fillGhostRecipe(RecipeDisplay display) {
		this.recipeBook.fillGhostRecipe(display);
	}

	@Override
	protected void slotClicked(Slot slot, int slotId, int buttonNum, ContainerInput containerInput) {
		super.slotClicked(slot, slotId, buttonNum, containerInput);
		this.recipeBook.slotClicked(slot);
	}

	private boolean isMouseOverRecipeBook(double mouseX, double mouseY) {
		int bookLeft = (this.width - 147) / 2;
		int bookTop = (this.height - 166) / 2;
		return mouseX >= bookLeft - 30 && mouseX < bookLeft + 147
			&& mouseY >= bookTop && mouseY < bookTop + 166;
	}

	public int renderedX() {
		return (int) Math.floor(this.renderOffsetX);
	}

	public int renderedY() {
		return (int) Math.floor(this.renderOffsetY);
	}

	public int renderedWidth() {
		return Math.max(1, (int) Math.ceil(IMAGE_WIDTH * this.renderScale));
	}

	public int renderedHeight() {
		return Math.max(1, (int) Math.ceil(IMAGE_HEIGHT * this.renderScale));
	}

	public int renderedLogicalX(int logicalX) {
		return (int) Math.round(this.renderOffsetX + logicalX * this.renderScale);
	}

	public int renderedLogicalY(int logicalY) {
		return (int) Math.round(this.renderOffsetY + logicalY * this.renderScale);
	}

	public int renderedLogicalSize(int logicalSize) {
		return Math.max(1, (int) Math.round(logicalSize * this.renderScale));
	}

	public @Nullable ItemStack hoveredItemAt(double mouseX, double mouseY) {
		if (this.recipeBook.isVisible() && this.isMouseOverRecipeBook(mouseX, mouseY)) {
			return null;
		}
		int logicalX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalY = (int) Math.round(this.toLogicalY(mouseY));
		Slot slot = this.findHoveredSlot(logicalX, logicalY);
		if (slot != null && slot.hasItem()) {
			return slot.getItem();
		}
		double localX = logicalX - this.leftPos;
		double localY = logicalY - this.topPos;
		int gridIndex = this.gridIndexAt(localX, localY);
		if (gridIndex >= 0 && gridIndex < this.entries.size()) {
			return this.entries.get(gridIndex).key();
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
		if (target < 0 || target >= this.diskPages) {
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

	private void sendInstall(int slot) {
		this.statusError = null;
		ClientPlayNetworking.send(new InstallDiskPayload(this.menu.networkId(), slot));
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

	private void sendRemove(UUID diskId, TakeMode mode) {
		this.statusError = null;
		ClientPlayNetworking.send(new RemoveDiskPayload(this.menu.networkId(), diskId, mode));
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
		if (this.diskPrevButton != null) {
			this.diskPrevButton.active = this.currentDiskPage > 0;
		}
		if (this.diskNextButton != null) {
			this.diskNextButton.active = this.currentDiskPage + 1 < this.diskPages;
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
