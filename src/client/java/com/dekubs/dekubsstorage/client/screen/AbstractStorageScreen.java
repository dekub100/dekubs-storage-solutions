package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.client.compat.ipn.IpnLockedSlots;
import com.dekubs.dekubsstorage.config.ClientConfig;
import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.DepositCarriedPayload;
import com.dekubs.dekubsstorage.network.DepositInventoryPayload;
import com.dekubs.dekubsstorage.network.PickerTarget;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageHubLimits;
import com.dekubs.dekubsstorage.network.StorageHubStatePayload;
import com.dekubs.dekubsstorage.network.StorageSort;
import com.dekubs.dekubsstorage.network.StorageStateRequestPayload;
import com.dekubs.dekubsstorage.network.StorageViewerPagePayload;
import com.dekubs.dekubsstorage.network.StorageViewerRequestPayload;
import com.dekubs.dekubsstorage.network.TakeItemPayload;
import com.dekubs.dekubsstorage.network.TakeMode;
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
import net.minecraft.core.BlockPos;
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
public abstract class AbstractStorageScreen<M extends AbstractStorageMenu> extends AbstractContainerScreen<M> implements RecipeUpdateListener {
	protected static final int CONTENT_MARGIN = 16;
	private static final int RECIPE_BOOK_WIDTH = 147;
	private static final int RECIPE_BOOK_HEIGHT = 166;
	private static final int RECIPE_BOOK_TAB_OVERHANG = 30;
	private static final int RECIPE_BOOK_CONTENT_OFFSET = 86;
	private static final int OFFSCREEN_OVERLAY_ORIGIN = -10000;
	protected static final int SEARCH_X = CONTENT_MARGIN;
	protected static final int SEARCH_Y = 6;
	protected static final int SEARCH_HEIGHT = 14;
	protected static final int HEADER_Y = 26;
	protected static final int HEADER_LABEL_Y = 29;
	protected static final int SORT_X = 16;
	protected static final int SORT_Y = HEADER_Y;
	protected static final int SORT_WIDTH = 70;
	protected static final int SORT_HEIGHT = 14;
	protected static final int SHARE_WIDTH = 34;
	protected static final int SHARE_HEIGHT = 14;
	protected static final int SHARE_GAP = 4;
	protected static final int DEPOSIT_ALL_WIDTH = 46;
	protected static final int DEPOSIT_ALL_HEIGHT = 14;
	protected static final int NETWORK_BUTTON_WIDTH = 78;
	protected static final int NETWORK_BUTTON_HEIGHT = 14;

	protected static final int GRID_X = 16;
	protected static final int GRID_Y = 46;
	protected static final int CELL_SIZE = 16;
	protected static final int CELL_PITCH = 18;
	protected static final int CRAFTING_X = AbstractStorageMenu.CRAFT_GRID_LEFT;
	protected static final int CRAFTING_Y = AbstractStorageMenu.CRAFT_GRID_TOP;
	protected static final int CRAFTING_ARROW_X = 75;
	protected static final int CRAFTING_ARROW_Y = 223;
	protected static final int RECIPE_BOOK_BUTTON_X = 136;
	protected static final int RECIPE_BOOK_BUTTON_Y = 219;
	protected static final int RECIPE_BOOK_BUTTON_WIDTH = 20;
	protected static final int RECIPE_BOOK_BUTTON_HEIGHT = 18;

	protected static final int GRID_PREV_X = 88;
	protected static final int GRID_PREV_Y = HEADER_Y;
	protected static final int GRID_PAGE_BUTTON_WIDTH = 14;
	protected static final int PAGE_BUTTON_HEIGHT = 14;
	protected static final int GRID_NEXT_X = 164;
	protected static final int GRID_NEXT_Y = HEADER_Y;
	protected static final int GRID_PAGE_LABEL_Y = HEADER_LABEL_Y;

	protected static final int CAPACITY_RIGHT_X = GRID_X + StorageHubLimits.GRID_COLUMNS * CELL_PITCH;
	protected static final int CAPACITY_Y = 191;

	protected static final float COUNT_SCALE = 0.75F;
	protected static final int SCREEN_MARGIN = 4;
	protected static final int LABEL_COLOR = 0xFF404040;
	protected static final int ARROW_COLOR = 0xFF5E5E5E;
	protected static final int STATUS_COLOR = 0xFFFF5555;
	protected static final int EMPTY_PLATE_COLOR = 0xD0202020;
	protected static final int EMPTY_TEXT_COLOR = 0xFFFFFFFF;
	protected static final Identifier SLOT_HIGHLIGHT_BACK = Identifier.withDefaultNamespace("container/slot_highlight_back");
	protected static final Identifier SLOT_HIGHLIGHT_FRONT = Identifier.withDefaultNamespace("container/slot_highlight_front");
	protected static final long SEARCH_DEBOUNCE_MILLIS = 50L;

	private final Identifier texture;
	private final CraftingRecipeBookComponent recipeBook;
	private EditBox searchField;
	private Button gridPrevButton;
	private Button gridNextButton;
	private Button sortButton;
	private Button shareButton;
	private Button depositAllButton;
	private Button networkButton;
	private boolean canManageShares;
	protected boolean unbound;
	protected boolean canManageDiskBay;
	protected boolean canChangeNetwork;
	protected @Nullable String stateNetworkName;

	private String searchText = "";
	private String pendingQuery = "";
	private String lastRequestedQuery = "";
	private long lastEditAt;
	private boolean initialStateRequested;
	private int nextRequestId = 1;
	private int latestRequestId;
	private int lastAppliedRequestId;
	private StorageSort currentSort = initialSortMode();
	private int currentGridPage = StorageHubLimits.DEFAULT_GRID_PAGE;
	protected int currentDiskPage = StorageHubLimits.DEFAULT_DISK_PAGE;
	protected int diskPages = 1;
	private int totalEntries;
	private long usedCapacity;
	private long totalCapacity;
	protected List<StorageHubStatePayload.GridEntry> entries = List.of();
	protected List<StorageHubStatePayload.DiskBayEntry> diskEntries = List.of();
	private final List<StorageHubStatePayload.GridEntry> viewerEntries = new ArrayList<>();
	private final Set<Integer> viewerPagesReceived = new HashSet<>();
	private int viewerRequestId;
	private int viewerPagesTotal;
	private long lastViewerUsedCapacity = -1L;
	private long lastViewerTotalCapacity = -1L;
	private int lastViewerTotalEntries = -1;
	protected @Nullable StorageError statusError;
	private float renderScale = 1.0F;
	private float renderOffsetX;
	private float renderOffsetY;
	private int recipeBookLeft;
	private int recipeBookTop;
	protected double physicalMouseX;
	protected double physicalMouseY;
	private int lastLogicalMouseX;
	private int lastLogicalMouseY;
	private @Nullable Slot renderHoveredSlot;
	private boolean suppressSlotHover;
	private boolean quickMoveDragging;
	private double lastQuickMoveX;
	private double lastQuickMoveY;
	private final Set<Integer> quickMovedSlots = new HashSet<>();

	protected AbstractStorageScreen(M menu, Inventory inventory, Component title, int imageWidth, int imageHeight, Identifier texture) {
		super(menu, inventory, title, imageWidth, imageHeight);
		this.texture = texture;
		this.recipeBook = new CraftingRecipeBookComponent(menu);
	}

	@Override
	protected void init() {
		super.init();
		this.applyInitialMenuState();
		this.updateRenderTransform();
		this.searchField = new EditBox(
			this.font,
			SEARCH_X + 4,
			SEARCH_Y + 3,
			this.imageWidth - 2 * CONTENT_MARGIN - 8 - SHARE_WIDTH - SHARE_GAP - DEPOSIT_ALL_WIDTH - SHARE_GAP,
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
			Component.literal("<"),
			button -> this.onGridPage(-1)
		).bounds(GRID_PREV_X, GRID_PREV_Y, GRID_PAGE_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.gridNextButton = this.addWidget(Button.builder(
			Component.literal(">"),
			button -> this.onGridPage(1)
		).bounds(GRID_NEXT_X, GRID_NEXT_Y, GRID_PAGE_BUTTON_WIDTH, PAGE_BUTTON_HEIGHT).build());
		this.sortButton = this.addWidget(Button.builder(
			this.sortLabel(),
			button -> this.onSortToggle()
		).bounds(SORT_X, SORT_Y, SORT_WIDTH, SORT_HEIGHT).build());
		this.shareButton = this.addWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.share.button"),
			button -> this.openShareScreen()
		).bounds(
			this.imageWidth - CONTENT_MARGIN - SHARE_WIDTH,
			SEARCH_Y,
			SHARE_WIDTH,
			SHARE_HEIGHT
		).build());
		this.depositAllButton = this.addWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.deposit_all"),
			button -> this.sendDepositInventory()
		).bounds(
			this.imageWidth - CONTENT_MARGIN - SHARE_WIDTH - SHARE_GAP - DEPOSIT_ALL_WIDTH,
			SEARCH_Y,
			DEPOSIT_ALL_WIDTH,
			DEPOSIT_ALL_HEIGHT
		).build());
		this.networkButton = this.addWidget(Button.builder(
			Component.translatable("gui.dekubs_storage.change_network"),
			button -> this.openNetworkPicker()
		).bounds(
			this.imageWidth - CONTENT_MARGIN - NETWORK_BUTTON_WIDTH,
			this.imageHeight - NETWORK_BUTTON_HEIGHT - 2,
			NETWORK_BUTTON_WIDTH,
			NETWORK_BUTTON_HEIGHT
		).build());
		this.addWidget(new ImageButton(
			RECIPE_BOOK_BUTTON_X,
			RECIPE_BOOK_BUTTON_Y,
			RECIPE_BOOK_BUTTON_WIDTH,
			RECIPE_BOOK_BUTTON_HEIGHT,
			RecipeBookComponent.RECIPE_BUTTON_SPRITES,
			button -> this.recipeBook.toggleVisibility()
		));
		this.updateRecipeBookOrigin();
		this.initRecipeBook();
		this.refreshLayout();

		this.updateSortButton();
		this.updateButtons();
	}

	protected void applyInitialMenuState() {
	}

	protected PickerTarget pickerTarget() {
		return PickerTarget.TERMINAL;
	}

	protected BlockPos pickerPos() {
		return BlockPos.ZERO;
	}

	protected int pickerSlot() {
		return 0;
	}

	protected @Nullable UUID currentPickerBoundNetwork() {
		return this.menu.networkId();
	}

	protected boolean shouldShowNetworkButton() {
		return this.unbound || this.canChangeNetwork || this.menu.hubId() == null;
	}

	private void openNetworkPicker() {
		if (this.minecraft == null) {
			return;
		}
		this.clearFocus();
		this.minecraft.gui.setScreen(new NetworkPickerScreen(
			this.pickerTarget(),
			this.pickerPos(),
			this.pickerSlot(),
			this.currentPickerBoundNetwork(),
			this.stateNetworkName,
			this
		));
	}

	private void initRecipeBook() {
		this.recipeBook.init(
			2 * (this.recipeBookLeft + RECIPE_BOOK_CONTENT_OFFSET) + RECIPE_BOOK_WIDTH,
			2 * this.recipeBookTop + RECIPE_BOOK_HEIGHT,
			this.minecraft,
			false
		);
	}

	private void refreshLayout() {
		int previousLeft = this.recipeBookLeft;
		int previousTop = this.recipeBookTop;
		this.updateRenderTransform();
		boolean unitScale = this.renderScale >= 0.999F;
		this.leftPos = unitScale ? this.renderedX() : OFFSCREEN_OVERLAY_ORIGIN;
		this.topPos = unitScale ? this.renderedY() : OFFSCREEN_OVERLAY_ORIGIN;
		this.updateRecipeBookOrigin();
		if (this.recipeBook.isVisible() && (this.recipeBookLeft != previousLeft || this.recipeBookTop != previousTop)) {
			this.initRecipeBook();
		}
	}

	private void updateRecipeBookOrigin() {
		int centeredLeft = Math.max(0, (this.width - RECIPE_BOOK_WIDTH) / 2);
		int centeredTop = Math.max(0, (this.height - RECIPE_BOOK_HEIGHT) / 2);
		int hubLeft = (int) Math.floor(this.renderOffsetX);
		if (hubLeft >= RECIPE_BOOK_WIDTH + RECIPE_BOOK_TAB_OVERHANG) {
			this.recipeBookLeft = hubLeft - RECIPE_BOOK_WIDTH;
			this.recipeBookTop = centeredTop;
		} else {
			this.recipeBookLeft = centeredLeft;
			this.recipeBookTop = centeredTop;
		}
	}

	private void updateRenderTransform() {
		float availableWidth = Math.max(1.0F, this.width - 2.0F * SCREEN_MARGIN);
		float availableHeight = Math.max(1.0F, this.height - 2.0F * SCREEN_MARGIN);
		this.renderScale = Math.min(1.0F, Math.min(availableWidth / this.imageWidth, availableHeight / this.imageHeight));
		if (this.renderScale <= 0.0F) {
			this.renderScale = 0.1F;
		}
		float renderedWidth = this.imageWidth * this.renderScale;
		float offsetX = (this.width - renderedWidth) / 2.0F;
		float offsetY = (this.height - this.imageHeight * this.renderScale) / 2.0F;
		int minimumHubLeft = RECIPE_BOOK_WIDTH + RECIPE_BOOK_TAB_OVERHANG + SCREEN_MARGIN;
		if (this.recipeBook != null
			&& this.recipeBook.isVisible()
			&& offsetX < minimumHubLeft
			&& this.width - renderedWidth - SCREEN_MARGIN >= minimumHubLeft) {
			offsetX = minimumHubLeft;
		}
		this.renderOffsetX = offsetX;
		this.renderOffsetY = offsetY;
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
		this.refreshLayout();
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
		double localX = logicalEvent.x();
		double localY = logicalEvent.y();
		if (isInsideGrid(localX, localY)) {
			this.clearFocus();
			if (this.unbound) {
				return true;
			}
			int index = this.gridIndexAt(localX, localY);
			ItemStack carried = this.menu.getCarried();
			if (!carried.isEmpty()) {
				if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_RIGHT && index >= 0 && index < this.entries.size()) {
					ItemStack entryKey = this.entries.get(index).key();
					if (AbstractStorageMenu.isSameCursorKey(carried, entryKey)) {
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
		if (this.handleExtraMouseClicked(logicalEvent, localX, localY)) {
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
			&& this.hoveredSlot.index >= AbstractStorageMenu.PLAYER_SLOT_START
			&& this.hoveredSlot.index < AbstractStorageMenu.PLAYER_SLOT_END) {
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

	protected boolean handleExtraMouseClicked(MouseButtonEvent logicalEvent, double localX, double localY) {
		return false;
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
		return super.hasClickedOutside(this.toLogicalX(mouseX), this.toLogicalY(mouseY), 0, 0);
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
		for (int index = AbstractStorageMenu.PLAYER_SLOT_START;
			index < this.menu.slots.size() && index < AbstractStorageMenu.PLAYER_SLOT_END;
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
		this.refreshLayout();
		super.extractBackground(graphics, mouseX, mouseY, a);
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		graphics.blit(
			RenderPipelines.GUI_TEXTURED,
			this.texture,
			0,
			0,
			0.0F,
			0.0F,
			this.imageWidth,
			this.imageHeight,
			this.imageWidth,
			this.imageHeight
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
		// The compact layout draws its own labels and omits the vanilla title and inventory label.
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX - this.leftPos, this.renderOffsetY - this.topPos);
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

	protected static void renderSlotHighlightBack(GuiGraphicsExtractor graphics, int slotX, int slotY) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_BACK, slotX - 4, slotY - 4, 24, 24);
	}

	protected static void renderSlotHighlightFront(GuiGraphicsExtractor graphics, int slotX, int slotY) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_FRONT, slotX - 4, slotY - 4, 24, 24);
	}

	@Override
	protected boolean isHovering(int left, int top, int w, int h, double mouseX, double mouseY) {
		if (this.suppressSlotHover) {
			return false;
		}
		// Do not call super here: it subtracts leftPos/topPos again, which breaks slots once we report a rendered origin.
		double logicalX = this.toLogicalX(mouseX);
		double logicalY = this.toLogicalY(mouseY);
		return logicalX >= left - 1 && logicalX < left + w + 1
			&& logicalY >= top - 1 && logicalY < top + h + 1;
	}

	protected @Nullable Slot findHoveredSlot(int mouseX, int mouseY) {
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
		double localX = logicalMouseX;
		double localY = logicalMouseY;
		int hoveredGrid = this.unbound ? -1 : this.gridIndexAt(localX, localY);
		int hoveredExtra = this.hoveredExtraIndexAt(localX, localY);
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		this.renderReadouts(graphics);
		this.renderGrid(graphics, hoveredGrid);
		this.renderExtra(graphics, hoveredExtra);
		this.renderScaledIpnLockOverlay(graphics);
		this.renderWidgets(graphics, logicalMouseX, logicalMouseY, a);
		graphics.pose().popMatrix();
		if (this.recipeBook.isVisible()) {
			this.recipeBook.extractRenderState(graphics, mouseX, mouseY, a);
		}
		this.scheduleTooltips(graphics, logicalMouseX, logicalMouseY, hoveredGrid, hoveredExtra);
	}

	protected int hoveredExtraIndexAt(double localX, double localY) {
		return -1;
	}

	protected void renderExtra(GuiGraphicsExtractor graphics, int hoveredExtraIndex) {
	}

	protected void renderExtraReadouts(GuiGraphicsExtractor graphics) {
	}

	protected void scheduleExtraTooltips(GuiGraphicsExtractor graphics, int hoveredExtraIndex) {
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
			CAPACITY_RIGHT_X - this.font.width(capacityText),
			CAPACITY_Y,
			LABEL_COLOR,
			false
		);
		this.renderExtraReadouts(graphics);
		renderCraftingArrow(graphics);
		renderPlateText(
			graphics,
			Component.translatable("gui.dekubs_storage.page", this.currentGridPage + 1, totalPages(this.totalEntries, StorageHubLimits.GRID_PAGE_SIZE)),
			GRID_PREV_X + (GRID_NEXT_X + GRID_PAGE_BUTTON_WIDTH - GRID_PREV_X) / 2,
			GRID_PAGE_LABEL_Y
		);
		boolean showNetworkButton = this.networkButton != null && this.networkButton.visible;
		int rightReserve = showNetworkButton ? NETWORK_BUTTON_WIDTH + CONTENT_MARGIN + 4 : CONTENT_MARGIN;
		int labelLeft = CONTENT_MARGIN;
		int labelRight = this.imageWidth - rightReserve;
		int labelCenter = (labelLeft + labelRight) / 2;
		if (this.statusError != null && this.statusError != StorageError.NONE) {
			graphics.centeredText(
				this.font,
				Component.translatable(this.statusError.translationKey()),
				labelCenter,
				this.imageHeight - 10,
				STATUS_COLOR
			);
		} else {
			Component networkText = this.unbound
				? Component.translatable("gui.dekubs_storage.not_connected")
				: Component.empty()
					.append(NetworkNameCache.swatch(NetworkNameCache.color(this.menu.networkId(), null)))
					.append(" ")
					.append(Component.translatable(
						"gui.dekubs_storage.network_name",
						NetworkNameCache.displayName(this.menu.networkId(), this.stateNetworkName)
					));
			Component networkLabel = GuiText.fit(
				networkText,
				this.font,
				Math.max(20, labelRight - labelLeft - 6)
			);
			renderPlateText(graphics, networkLabel, labelCenter, this.imageHeight - 11);
		}
	}

	private void renderCraftingArrow(GuiGraphicsExtractor graphics) {
		int x = CRAFTING_ARROW_X;
		int y = CRAFTING_ARROW_Y;
		graphics.fill(x, y + 4, x + 11, y + 6, ARROW_COLOR);
		int[] heights = {10, 8, 6, 4, 2};
		for (int index = 0; index < heights.length; index++) {
			int top = y + (10 - heights[index]) / 2;
			graphics.fill(x + 11 + index, top, x + 12 + index, top + heights[index], ARROW_COLOR);
		}
	}

	private void renderScaledIpnLockOverlay(GuiGraphicsExtractor graphics) {
		if (this.renderScale >= 0.999F
			|| !IpnLockedSlots.isLoaded()
			|| !IpnLockedSlots.isConfigModifierDown()) {
			return;
		}
		Set<Integer> lockedSlots = IpnLockedSlots.lockedInventorySlots();
		int end = Math.min(AbstractStorageMenu.PLAYER_SLOT_END, this.menu.slots.size());
		for (int index = AbstractStorageMenu.PLAYER_SLOT_START; index < end; index++) {
			Slot slot = this.menu.slots.get(index);
			if (!slot.isActive()) {
				continue;
			}
			int x = slot.x;
			int y = slot.y;
			if (lockedSlots.contains(slot.getContainerSlot())) {
				graphics.fill(x, y, x + 16, y + 16, 0xC0FF5555);
			} else {
				graphics.fill(x, y, x + 16, y + 1, 0xFFFFAA00);
				graphics.fill(x, y + 15, x + 16, y + 16, 0xFFFFAA00);
				graphics.fill(x, y, x + 1, y + 16, 0xFFFFAA00);
				graphics.fill(x + 15, y, x + 16, y + 16, 0xFFFFAA00);
			}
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
				int seed = slotX + slotY * this.imageWidth;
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
		if (this.unbound) {
			renderEmptyMessage(
				graphics,
				Component.translatable("gui.dekubs_storage.unbound_grid"),
				GRID_X + (StorageHubLimits.GRID_COLUMNS * CELL_PITCH) / 2,
				GRID_Y + (StorageHubLimits.GRID_ROWS * CELL_PITCH) / 2
			);
		} else if (this.entries.isEmpty()) {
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

	protected void renderPlateText(GuiGraphicsExtractor graphics, Component message, int centerX, int textY) {
		int textWidth = this.font.width(message);
		int textX = centerX - textWidth / 2;
		graphics.fill(textX - 3, textY - 2, textX + textWidth + 3, textY + 10, EMPTY_PLATE_COLOR);
		graphics.text(this.font, message, textX, textY, EMPTY_TEXT_COLOR, false);
	}

	private void scheduleTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int hoveredGrid, int hoveredExtra) {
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
		} else {
			this.scheduleExtraTooltips(graphics, hoveredExtra);
		}
	}

	public void acceptState(StorageHubStatePayload payload) {
		if (payload == null) {
			return;
		}
		if (payload.hubId() != null && this.menu.hubId() != null) {
			if (!payload.hubId().equals(this.menu.hubId())) {
				return;
			}
		} else if (payload.networkId() != null) {
			if (this.menu.networkId() == null || !payload.networkId().equals(this.menu.networkId())) {
				return;
			}
		} else if (this.menu.networkId() != null || this.menu.hubId() != null) {
			return;
		}
		if (payload.requestId() != this.latestRequestId || payload.requestId() < this.lastAppliedRequestId) {
			return;
		}
		this.lastAppliedRequestId = payload.requestId();
		this.canManageShares = payload.canManageShares();
		this.canManageDiskBay = payload.canManageDiskBay();
		this.canChangeNetwork = payload.canChangeNetwork();
		this.unbound = payload.unbound() || payload.networkId() == null;
		this.stateNetworkName = payload.networkName();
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
		if (this.menu.networkId() == null) {
			return;
		}
		ClientPlayNetworking.send(new StorageViewerRequestPayload(this.menu.networkId(), this.viewerRequestId, 0));
	}

	public void acceptViewerPage(StorageViewerPagePayload payload) {
		if (payload == null || payload.networkId() == null || this.menu.networkId() == null
			|| !payload.networkId().equals(this.menu.networkId())) {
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

	protected boolean isMouseOverRecipeBook(double mouseX, double mouseY) {
		return mouseX >= this.recipeBookLeft - RECIPE_BOOK_TAB_OVERHANG
			&& mouseX < this.recipeBookLeft + RECIPE_BOOK_WIDTH
			&& mouseY >= this.recipeBookTop
			&& mouseY < this.recipeBookTop + RECIPE_BOOK_HEIGHT;
	}

	public int renderedX() {
		return (int) Math.floor(this.renderOffsetX);
	}

	public int renderedY() {
		return (int) Math.floor(this.renderOffsetY);
	}

	public int renderedWidth() {
		return Math.max(1, (int) Math.ceil(this.imageWidth * this.renderScale));
	}

	public int renderedHeight() {
		return Math.max(1, (int) Math.ceil(this.imageHeight * this.renderScale));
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
		double localX = logicalX;
		double localY = logicalY;
		int gridIndex = this.gridIndexAt(localX, localY);
		if (gridIndex >= 0 && gridIndex < this.entries.size()) {
			return this.entries.get(gridIndex).key();
		}
		return this.extraHoveredItemAt(localX, localY);
	}

	protected @Nullable ItemStack extraHoveredItemAt(double localX, double localY) {
		return null;
	}

	public void acceptActionResult(ActionResultPayload payload) {
		if (payload == null) {
			return;
		}
		boolean hubTarget = payload.hubId() != null && this.menu.hubId() != null;
		if (hubTarget) {
			if (!payload.hubId().equals(this.menu.hubId())) {
				return;
			}
		} else if (payload.networkId() != null) {
			if (this.menu.networkId() == null || !payload.networkId().equals(this.menu.networkId())) {
				return;
			}
		} else {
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

	private static StorageSort initialSortMode() {
		ClientConfig config = ClientConfig.get();
		return config.rememberSortMode() ? config.lastSortMode() : StorageHubLimits.DEFAULT_SORT;
	}

	private void onSortToggle() {
		this.currentSort = this.currentSort.next();
		ClientConfig config = ClientConfig.get();
		if (config.rememberSortMode()) {
			config.setLastSortMode(this.currentSort);
			config.save();
		}
		this.updateSortButton();
		this.sendStateRequest(this.pendingQuery, 0, this.currentDiskPage);
		this.updateButtons();
	}

	protected void sendTake(ItemStack key, int amount, TakeMode mode) {
		this.statusError = null;
		ClientPlayNetworking.send(new TakeItemPayload(
			this.menu.networkId(),
			key,
			Math.max(StorageHubLimits.MIN_TAKE_AMOUNT, amount),
			mode
		));
	}

	protected void sendDepositCarried(int amount) {
		this.statusError = null;
		int clampedAmount = Math.max(StorageHubLimits.MIN_TAKE_AMOUNT, Math.min(amount, StorageHubLimits.MAX_TAKE_AMOUNT));
		ClientPlayNetworking.send(new DepositCarriedPayload(this.menu.networkId(), clampedAmount));
	}

	private void sendDepositInventory() {
		this.statusError = null;
		ClientPlayNetworking.send(new DepositInventoryPayload(
			this.menu.networkId(),
			IpnLockedSlots.skippedMainInventoryMask()
		));
	}

	protected void requestDiskPage(int diskPage) {
		this.sendStateRequest(this.pendingQuery, this.currentGridPage, diskPage);
	}

	protected void sendStateRequest(String query, int gridPage, int diskPage) {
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
			this.menu.hubId(),
			this.latestRequestId,
			safeQuery,
			this.currentGridPage,
			this.currentDiskPage,
			this.currentSort
		));
	}

	protected void updateButtons() {
		int gridPages = totalPages(this.totalEntries, StorageHubLimits.GRID_PAGE_SIZE);
		if (this.gridPrevButton != null) {
			this.gridPrevButton.active = !this.unbound && this.currentGridPage > 0;
		}
		if (this.gridNextButton != null) {
			this.gridNextButton.active = !this.unbound && this.currentGridPage + 1 < gridPages;
		}
		if (this.shareButton != null) {
			this.shareButton.visible = this.canManageShares && !this.unbound;
			this.shareButton.active = this.canManageShares && !this.unbound;
		}
		if (this.sortButton != null) {
			this.sortButton.active = !this.unbound;
		}
		if (this.depositAllButton != null) {
			this.depositAllButton.active = !this.unbound;
		}
		if (this.networkButton != null) {
			boolean visible = this.shouldShowNetworkButton();
			this.networkButton.visible = visible;
			this.networkButton.active = visible;
			this.networkButton.setMessage(Component.translatable(
				this.unbound ? "gui.dekubs_storage.connect" : "gui.dekubs_storage.change_network"
			));
		}
	}

	private void openShareScreen() {
		if (this.minecraft == null) {
			return;
		}
		this.clearFocus();
		this.minecraft.gui.setScreen(new ShareManagementScreen(this, this.menu.networkId()));
	}

	private void updateSortButton() {
		if (this.sortButton != null) {
			this.sortButton.setMessage(this.sortLabel());
		}
	}

	private Component sortLabel() {
		return Component.translatable(this.currentSort.translationKey());
	}

	private boolean isInsideGrid(double localX, double localY) {
		return localX >= GRID_X
			&& localX < GRID_X + StorageHubLimits.GRID_COLUMNS * CELL_PITCH
			&& localY >= GRID_Y
			&& localY < GRID_Y + StorageHubLimits.GRID_ROWS * CELL_PITCH;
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

	private static int totalPages(int totalItems, int pageSize) {
		int total = Math.max(0, totalItems);
		return (int) Math.max(1L, ((long) total + pageSize - 1L) / pageSize);
	}

	protected static String formatLong(long value) {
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
