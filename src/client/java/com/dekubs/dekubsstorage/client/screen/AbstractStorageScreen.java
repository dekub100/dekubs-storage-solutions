package com.dekubs.dekubsstorage.client.screen;

import com.dekubs.dekubsstorage.client.NetworkNameCache;
import com.dekubs.dekubsstorage.client.compat.ipn.IpnLockedSlots;
import com.dekubs.dekubsstorage.client.screen.ui.GridChunkCache;
import com.dekubs.dekubsstorage.client.screen.ui.GridScrollModel;
import com.dekubs.dekubsstorage.client.screen.ui.UiButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiDraw;
import com.dekubs.dekubsstorage.client.screen.ui.UiIconButton;
import com.dekubs.dekubsstorage.client.screen.ui.UiScrollbar;
import com.dekubs.dekubsstorage.client.screen.ui.UiTextField;
import com.dekubs.dekubsstorage.client.screen.ui.UiTheme;
import com.dekubs.dekubsstorage.config.ClientConfig;
import com.dekubs.dekubsstorage.menu.AbstractStorageMenu;
import com.dekubs.dekubsstorage.network.ActionResultPayload;
import com.dekubs.dekubsstorage.network.DepositCarriedPayload;
import com.dekubs.dekubsstorage.network.DepositInventoryPayload;
import com.dekubs.dekubsstorage.network.PickerTarget;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.network.StorageGridChunkPayload;
import com.dekubs.dekubsstorage.network.StorageGridChunkRequestPayload;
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
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.Tooltip;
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
	public static final int PANEL_WIDTH = UiTheme.PANEL_WIDTH;
	public static final int PANEL_HEIGHT = UiTheme.PANEL_HEIGHT;

	protected static final int SEARCH_X = 12;
	protected static final int SEARCH_Y = 8;
	protected static final int SEARCH_HEIGHT = 22;
	protected static final int SEARCH_WIDTH_HUB = 180;
	protected static final int SEARCH_WIDTH_TERMINAL = 208;
	protected static final int DISK_TOGGLE_X = 198;
	protected static final int DISK_TOGGLE_Y = 8;

	protected static final int ACTION_Y = 34;
	protected static final int ACTION_SIZE = 22;
	protected static final int SORT_X = 12;
	protected static final int DEPOSIT_X = 38;
	protected static final int CAPACITY_X = 64;
	protected static final int NETWORK_ICON_X = 198;
	protected static final int CONNECT_X = 156;
	protected static final int CONNECT_Y = 35;
	protected static final int CONNECT_WIDTH = 64;
	protected static final int CONNECT_HEIGHT = 20;

	protected static final int GRID_WELL_X = 12;
	protected static final int GRID_WELL_Y = 60;
	protected static final int GRID_WELL_WIDTH = 182;
	protected static final int GRID_WELL_HEIGHT = 152;
	protected static final int GRID_X = 16;
	protected static final int GRID_Y = 64;
	protected static final int CELL_SIZE = 18;
	protected static final int CELL_PITCH = 18;
	protected static final int SCROLLBAR_X = 182;
	protected static final int SCROLLBAR_Y = 64;
	protected static final int SCROLLBAR_HEIGHT = 144;

	protected static final int CRAFT_WELL_X = 12;
	protected static final int CRAFT_WELL_Y = 216;
	protected static final int CRAFT_WELL_SIZE = 62;
	protected static final int CRAFT_ARROW_X = 78;
	protected static final int CRAFT_ARROW_Y = 239;
	protected static final int RESULT_WELL_X = 98;
	protected static final int RESULT_WELL_Y = 234;
	protected static final int RESULT_WELL_SIZE = 26;
	protected static final int INVENTORY_WELL_X = 12;
	protected static final int INVENTORY_WELL_Y = 282;
	protected static final int INVENTORY_WELL_WIDTH = 170;
	protected static final int INVENTORY_WELL_HEIGHT = 62;
	protected static final int HOTBAR_WELL_Y = 348;
	protected static final int HOTBAR_WELL_HEIGHT = 26;

	protected static final int RECIPE_BOOK_BUTTON_X = 132;
	protected static final int RECIPE_BOOK_BUTTON_Y = 238;
	protected static final int RECIPE_BOOK_BUTTON_WIDTH = 20;
	protected static final int RECIPE_BOOK_BUTTON_HEIGHT = 18;

	protected static final int RECIPE_BOOK_WIDTH = 147;
	protected static final int RECIPE_BOOK_HEIGHT = 166;
	protected static final int RECIPE_BOOK_TAB_OVERHANG = 30;
	protected static final int RECIPE_BOOK_CONTENT_OFFSET = 86;
	protected static final int SCREEN_MARGIN = 4;
	private static final int OFFSCREEN_OVERLAY_ORIGIN = -10000;
	private static final int BOTTOM_VIEWER_RESERVE = 21;

	protected static final float COUNT_SCALE = 0.75F;
	protected static final Identifier SLOT_HIGHLIGHT_BACK = Identifier.withDefaultNamespace("container/slot_highlight_back");
	protected static final Identifier SLOT_HIGHLIGHT_FRONT = Identifier.withDefaultNamespace("container/slot_highlight_front");
	protected static final long SEARCH_DEBOUNCE_MILLIS = 50L;

	private final CraftingRecipeBookComponent recipeBook;
	private UiTextField searchField;
	private UiIconButton sortButton;
	private UiIconButton depositAllButton;
	private UiIconButton networkIconButton;
	private UiButton connectButton;
	private UiScrollbar scrollbar;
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
	private String stateQuery = "";
	private StorageSort stateSort = initialSortMode();
	protected int currentDiskPage = StorageHubLimits.DEFAULT_DISK_PAGE;
	protected int diskPages = 1;
	private int totalEntries;
	private long usedCapacity;
	private long totalCapacity;
	protected List<StorageHubStatePayload.DiskBayEntry> diskEntries = List.of();
	private final GridScrollModel gridScroll = new GridScrollModel();
	private final GridChunkCache gridCache = new GridChunkCache();
	private int nextGridRequestId = 1;
	private boolean gridRequestPending;
	private int pendingGridRequestId;
	private int pendingGridStart = -1;
	private final List<StorageHubStatePayload.GridEntry> viewerEntries = new ArrayList<>();
	private final Set<Integer> viewerPagesReceived = new HashSet<>();
	private int viewerRequestId;
	private int viewerPagesTotal;
	private long lastViewerUsedCapacity = -1L;
	private long lastViewerTotalCapacity = -1L;
	private int lastViewerTotalEntries = -1;
	protected @Nullable StorageError statusError;
	private int recipeBookLeft;
	private int recipeBookTop;
	private int initializedRecipeLeft = Integer.MIN_VALUE;
	private int initializedRecipeTop = Integer.MIN_VALUE;
	private float renderScale = 1.0F;
	private float renderOffsetX;
	private float renderOffsetY;
	private @Nullable Slot renderHoveredSlot;
	private boolean suppressSlotHover;
	protected double physicalMouseX;
	protected double physicalMouseY;
	private int lastMouseX;
	private int lastMouseY;
	private boolean quickMoveDragging;
	private double lastQuickMoveX;
	private double lastQuickMoveY;
	private final Set<Integer> quickMovedSlots = new HashSet<>();

	protected AbstractStorageScreen(M menu, Inventory inventory, Component title) {
		super(menu, inventory, title, PANEL_WIDTH, PANEL_HEIGHT);
		this.recipeBook = new CraftingRecipeBookComponent(menu);
	}

	protected boolean supportsDiskBayToggle() {
		return false;
	}

	@Override
	protected void init() {
		super.init();
		this.applyInitialMenuState();
		this.refreshLayout();
		int searchWidth = this.supportsDiskBayToggle() ? SEARCH_WIDTH_HUB : SEARCH_WIDTH_TERMINAL;
		this.searchField = new UiTextField(
			this.font,
			SEARCH_X,
			SEARCH_Y,
			searchWidth,
			SEARCH_HEIGHT,
			UiTheme.ICON_SEARCH,
			Component.translatable("gui.dekubs_storage.search")
		);
		this.searchField.setMaxLength(StorageHubLimits.MAX_QUERY_LENGTH);
		this.searchField.setHint(Component.translatable("gui.dekubs_storage.search_hint").withStyle(EditBox.SEARCH_HINT_STYLE));
		this.searchField.setValue(this.searchText);
		this.searchField.setResponder(value -> {
			this.searchText = value;
			this.pendingQuery = value;
			this.lastEditAt = Util.getMillis();
		});
		this.addWidget(this.searchField);

		this.sortButton = this.addWidget(new UiIconButton(
			SORT_X,
			ACTION_Y,
			ACTION_SIZE,
			sortIcon(this.currentSort),
			Component.translatable("gui.dekubs_storage.sort.name_asc"),
			button -> this.onSortToggle()
		));
		this.sortButton.setManualTooltip(true);
		this.depositAllButton = this.addWidget(new UiIconButton(
			DEPOSIT_X,
			ACTION_Y,
			ACTION_SIZE,
			UiTheme.ICON_DEPOSIT,
			Component.translatable("gui.dekubs_storage.deposit_all.tooltip"),
			button -> this.sendDepositInventory()
		));
		this.depositAllButton.setManualTooltip(true);
		this.connectButton = this.addWidget(new UiButton(
			CONNECT_X,
			CONNECT_Y,
			CONNECT_WIDTH,
			CONNECT_HEIGHT,
			Component.translatable("gui.dekubs_storage.connect"),
			button -> this.openNetworkPicker()
		));
		this.networkIconButton = this.addWidget(new UiIconButton(
			NETWORK_ICON_X,
			ACTION_Y,
			ACTION_SIZE,
			UiTheme.ICON_NETWORK,
			Component.translatable("gui.dekubs_storage.change_network"),
			button -> this.openNetworkPicker()
		));
		this.networkIconButton.setManualTooltip(true);
		this.scrollbar = this.addWidget(new UiScrollbar(
			SCROLLBAR_X,
			SCROLLBAR_Y,
			UiTheme.SCROLLBAR_WIDTH,
			SCROLLBAR_HEIGHT,
			this.gridScroll,
			this::requestVisibleChunks
		));
		this.addWidget(new ImageButton(
			RECIPE_BOOK_BUTTON_X,
			RECIPE_BOOK_BUTTON_Y,
			RECIPE_BOOK_BUTTON_WIDTH,
			RECIPE_BOOK_BUTTON_HEIGHT,
			RecipeBookComponent.RECIPE_BUTTON_SPRITES,
			button -> this.toggleRecipeBook()
		));
		this.initRecipeBook();
		this.updateSortButton();
		this.updateButtons();
	}

	private void toggleRecipeBook() {
		this.recipeBook.toggleVisibility();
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
		this.unfocusSearch();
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
		this.initializedRecipeLeft = this.recipeBookLeft;
		this.initializedRecipeTop = this.recipeBookTop;
		this.recipeBook.init(
			2 * (this.recipeBookLeft + RECIPE_BOOK_CONTENT_OFFSET) + RECIPE_BOOK_WIDTH,
			2 * this.recipeBookTop + RECIPE_BOOK_HEIGHT,
			this.minecraft,
			false
		);
	}


	private void refreshLayout() {
		boolean reserveBottom = this.height < PANEL_HEIGHT + 2 * BOTTOM_VIEWER_RESERVE;
		float availableWidth = Math.max(1.0F, this.width - 2.0F * SCREEN_MARGIN);
		float availableHeight = Math.max(
			1.0F,
			this.height - 2.0F * SCREEN_MARGIN - (reserveBottom ? BOTTOM_VIEWER_RESERVE : 0)
		);
		this.renderScale = Math.min(1.0F, Math.min(availableWidth / PANEL_WIDTH, availableHeight / PANEL_HEIGHT));
		if (this.renderScale <= 0.0F) {
			this.renderScale = 0.1F;
		}
		float renderedWidth = PANEL_WIDTH * this.renderScale;
		float renderedHeight = PANEL_HEIGHT * this.renderScale;
		float offsetX = (this.width - renderedWidth) / 2.0F;
		float offsetY = reserveBottom
			? SCREEN_MARGIN + ((this.height - BOTTOM_VIEWER_RESERVE - 2.0F * SCREEN_MARGIN) - renderedHeight) / 2.0F
			: (this.height - renderedHeight) / 2.0F;
		int minimumHubLeft = RECIPE_BOOK_WIDTH + RECIPE_BOOK_TAB_OVERHANG + SCREEN_MARGIN;
		if (this.recipeBook != null
			&& this.recipeBook.isVisible()
			&& offsetX < minimumHubLeft
			&& this.width - renderedWidth - SCREEN_MARGIN >= minimumHubLeft) {
			offsetX = minimumHubLeft;
		}
		boolean unitScale = this.renderScale >= 0.999F;
		if (unitScale) {
			offsetX = (float) Math.floor(offsetX);
			offsetY = (float) Math.floor(offsetY);
		}
		this.renderOffsetX = offsetX;
		this.renderOffsetY = offsetY;
		this.leftPos = unitScale ? (int) offsetX : OFFSCREEN_OVERLAY_ORIGIN;
		this.topPos = unitScale ? (int) offsetY : OFFSCREEN_OVERLAY_ORIGIN;
		int centeredLeft = Math.max(0, (this.width - RECIPE_BOOK_WIDTH) / 2);
		int centeredTop = Math.max(0, (this.height - RECIPE_BOOK_HEIGHT) / 2);
		int hubLeft = (int) Math.floor(this.renderOffsetX);
		int recipeLeft = centeredLeft;
		int recipeTop = centeredTop;
		if (hubLeft >= RECIPE_BOOK_WIDTH + RECIPE_BOOK_TAB_OVERHANG) {
			recipeLeft = hubLeft - RECIPE_BOOK_WIDTH;
		}
		this.recipeBookLeft = recipeLeft;
		this.recipeBookTop = recipeTop;
		if (this.recipeBook != null
			&& this.recipeBook.isVisible()
			&& (this.initializedRecipeLeft != recipeLeft || this.initializedRecipeTop != recipeTop)) {
			this.initRecipeBook();
		}
	}

	private double toLogicalX(double screenX) {
		return (screenX - this.renderOffsetX) / this.renderScale;
	}

	private double toLogicalY(double screenY) {
		return (screenY - this.renderOffsetY) / this.renderScale;
	}

	protected double toLogicalXForHook(double screenX) {
		return this.toLogicalX(screenX);
	}

	protected double toLogicalYForHook(double screenY) {
		return this.toLogicalY(screenY);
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
			this.sendStateRequest("", this.currentDiskPage, this.currentSort);
		} else if (!this.pendingQuery.equals(this.lastRequestedQuery)
			&& Util.getMillis() - this.lastEditAt >= SEARCH_DEBOUNCE_MILLIS) {
			this.sendStateRequest(this.pendingQuery, this.currentDiskPage, this.currentSort);
		}
		this.requestVisibleChunks();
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
		this.hoveredSlot = this.findSlotAtLocal(this.toLogicalX(this.lastMouseX), this.toLogicalY(this.lastMouseY));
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

	protected void unfocusSearch() {
		this.clearFocus();
		if (this.searchField != null) {
			this.searchField.setFocused(false);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.recipeBook.isVisible() && this.isMouseOverRecipeBook(event.x(), event.y())) {
			this.unfocusSearch();
			this.recipeBook.mouseClicked(event, doubleClick);
			return true;
		}
		MouseButtonEvent logicalEvent = this.toLogicalEvent(event);
		this.quickMoveDragging = false;
		this.quickMovedSlots.clear();
		double localX = logicalEvent.x();
		double localY = logicalEvent.y();
		if (this.isInsideGrid(localX, localY)) {
			this.unfocusSearch();
			if (this.unbound) {
				return true;
			}
			int cell = this.gridCellAt(localX, localY);
			int absoluteIndex = cell < 0 ? -1 : this.gridScroll.topRow() * StorageHubLimits.GRID_COLUMNS + cell;
			StorageHubStatePayload.GridEntry entry = this.entryAtAbsolute(absoluteIndex);
			ItemStack carried = this.menu.getCarried();
			if (!carried.isEmpty()) {
				if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_RIGHT
					&& entry != null
					&& AbstractStorageMenu.isSameCursorKey(carried, entry.key())) {
					if (carried.getCount() < entry.key().getMaxStackSize()) {
						this.sendTake(entry.key().copyWithCount(1), 1, TakeMode.CURSOR);
					}
					return true;
				}
				if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT) {
					this.sendDepositCarried(Math.min(carried.getCount(), StorageHubLimits.MAX_TAKE_AMOUNT));
				} else if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
					this.sendDepositCarried(1);
				}
				return true;
			}
			if (entry != null) {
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
			this.unfocusSearch();
		}
		if (this.handleWidgetClick(logicalEvent, doubleClick)) {
			return true;
		}
		this.hoveredSlot = this.findSlotAtLocal(localX, localY);
		if (logicalEvent.button() == InputConstants.MOUSE_BUTTON_LEFT
			&& logicalEvent.hasShiftDown()
			&& this.menu.getCarried().isEmpty()
			&& this.hoveredSlot != null
			&& this.hoveredSlot.index >= AbstractStorageMenu.PLAYER_SLOT_START
			&& this.hoveredSlot.index < AbstractStorageMenu.PLAYER_SLOT_END) {
			this.quickMoveDragging = true;
			this.lastQuickMoveX = localX;
			this.lastQuickMoveY = localY;
			this.quickMovedSlots.add(this.hoveredSlot.index);
		}
		try {
			return super.mouseClicked(event, doubleClick);
		} finally {
			this.hoveredSlot = null;
		}
	}

	protected boolean handleExtraMouseClicked(MouseButtonEvent event, double localX, double localY) {
		return false;
	}

	private boolean handleWidgetClick(MouseButtonEvent event, boolean doubleClick) {
		for (GuiEventListener child : this.children()) {
			if (child.isMouseOver(event.x(), event.y()) && child.mouseClicked(event, doubleClick)) {
				if (child.shouldTakeFocusAfterInteraction()) {
					this.setFocused(child);
					if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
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
	public boolean mouseReleased(MouseButtonEvent event) {
		if (this.recipeBook.isVisible() && this.isMouseOverRecipeBook(event.x(), event.y())) {
			return true;
		}
		this.quickMoveDragging = false;
		this.quickMovedSlots.clear();
		GuiEventListener focused = this.getFocused();
		boolean wasDragging = this.isDragging();
		this.setDragging(false);
		MouseButtonEvent logicalEvent = this.toLogicalEvent(event);
		this.hoveredSlot = this.findSlotAtLocal(logicalEvent.x(), logicalEvent.y());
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
		MouseButtonEvent logicalEvent = this.toLogicalEvent(event);
		if (this.isDragging() && this.getFocused() != null) {
			return this.getFocused().mouseDragged(logicalEvent, dx / this.renderScale, dy / this.renderScale);
		}
		if (this.quickMoveDragging) {
			if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
				&& event.hasShiftDown()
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
		double localX = this.toLogicalX(x);
		double localY = this.toLogicalY(y);
		if (!this.unbound && this.isInsideStorageWell(localX, localY)) {
			int delta = scrollY > 0.0 ? -StorageHubLimits.GRID_SCROLL_ROWS : (scrollY < 0.0 ? StorageHubLimits.GRID_SCROLL_ROWS : 0);
			if (delta != 0 && this.gridScroll.scrollByRows(delta)) {
				this.requestVisibleChunks();
			}
			return true;
		}
		this.hoveredSlot = this.findSlotAtLocal(localX, localY);
		try {
			return super.mouseScrolled(localX, localY, scrollX, scrollY);
		} finally {
			this.hoveredSlot = null;
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.refreshLayout();
		super.extractBackground(graphics, mouseX, mouseY, a);
		int logicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		UiDraw.panel(graphics, 0, 0, PANEL_WIDTH, PANEL_HEIGHT);
		this.renderStaticChrome(graphics);
		this.renderGridAndInventoryFrames(graphics, logicalMouseX, logicalMouseY);
		this.renderVirtualGrid(graphics);
		this.renderReadouts(graphics);
		this.renderExtraBackground(graphics, logicalMouseX, logicalMouseY);
		graphics.pose().popMatrix();
	}

	private void renderStaticChrome(GuiGraphicsExtractor graphics) {
		UiDraw.well(graphics, GRID_WELL_X, GRID_WELL_Y, GRID_WELL_WIDTH, GRID_WELL_HEIGHT);
		UiDraw.well(graphics, CRAFT_WELL_X, CRAFT_WELL_Y, CRAFT_WELL_SIZE, CRAFT_WELL_SIZE);
		UiDraw.well(graphics, RESULT_WELL_X, RESULT_WELL_Y, RESULT_WELL_SIZE, RESULT_WELL_SIZE);
		UiDraw.well(graphics, INVENTORY_WELL_X, INVENTORY_WELL_Y, INVENTORY_WELL_WIDTH, INVENTORY_WELL_HEIGHT);
		UiDraw.well(graphics, INVENTORY_WELL_X, HOTBAR_WELL_Y, INVENTORY_WELL_WIDTH, HOTBAR_WELL_HEIGHT);
		UiDraw.icon(graphics, UiTheme.ICON_ARROW_RIGHT, CRAFT_ARROW_X, CRAFT_ARROW_Y, UiTheme.TEXT_MUTED);
	}

	private void renderGridAndInventoryFrames(GuiGraphicsExtractor graphics, int localMouseX, int localMouseY) {
		int hoveredCell = this.gridCellAt(localMouseX, localMouseY);
		int hoveredRow = hoveredCell < 0 ? -1 : hoveredCell / StorageHubLimits.GRID_COLUMNS;
		int hoveredColumn = hoveredCell < 0 ? -1 : hoveredCell % StorageHubLimits.GRID_COLUMNS;
		for (int row = 0; row < StorageHubLimits.GRID_ROWS; row++) {
			for (int column = 0; column < StorageHubLimits.GRID_COLUMNS; column++) {
				int frameX = GRID_X + column * CELL_PITCH;
				int frameY = GRID_Y + row * CELL_PITCH;
				boolean hovered = row == hoveredRow && column == hoveredColumn;
				if (hovered) {
					renderSlotHighlightBack(graphics, frameX + 1, frameY + 1);
				}
				UiDraw.slot(graphics, frameX, frameY);
				int absoluteIndex = this.gridScroll.topRow() * StorageHubLimits.GRID_COLUMNS + row * StorageHubLimits.GRID_COLUMNS + column;
				StorageHubStatePayload.GridEntry entry = this.entryAtAbsolute(absoluteIndex);
				if (entry != null) {
					int itemX = frameX + 1;
					int itemY = frameY + 1;
					int seed = itemX + itemY * this.imageWidth;
					ItemStack key = entry.key();
					graphics.item(key, itemX, itemY, seed);
					graphics.itemDecorations(this.font, key, itemX, itemY, null);
					if (entry.count() > 1L) {
						renderGridCount(graphics, formatCount(entry.count()), itemX, itemY);
					}
				}
				if (hovered) {
					renderSlotHighlightFront(graphics, frameX + 1, frameY + 1);
				}
			}
		}
		for (Slot slot : this.menu.slots) {
			if (slot.isActive()) {
				UiDraw.slot(graphics, slot.x - 1, slot.y - 1);
			}
		}
	}

	private void renderVirtualGrid(GuiGraphicsExtractor graphics) {
		if (this.unbound) {
			this.renderGridMessage(graphics, Component.translatable("gui.dekubs_storage.unbound_grid"));
		} else if (this.totalEntries <= 0) {
			this.renderGridMessage(graphics, Component.translatable("gui.dekubs_storage.empty_grid"));
		}
		if (this.statusError != null && this.statusError != StorageError.NONE) {
			this.renderGridMessage(graphics, Component.translatable(this.statusError.translationKey()), UiTheme.TEXT_ERROR);
		}
	}

	private void renderGridMessage(GuiGraphicsExtractor graphics, Component message) {
		this.renderGridMessage(graphics, message, UiTheme.TEXT);
	}

	private void renderGridMessage(GuiGraphicsExtractor graphics, Component message, int color) {
		int centerX = GRID_X + StorageHubLimits.GRID_COLUMNS * CELL_PITCH / 2;
		int centerY = GRID_Y + StorageHubLimits.GRID_ROWS * CELL_PITCH / 2;
		int width = this.font.width(message);
		int textX = centerX - width / 2;
		int textY = centerY - 4;
		graphics.fill(textX - 4, textY - 3, textX + width + 4, textY + 11, UiTheme.PLATE);
		graphics.text(this.font, message, textX, textY, color, false);
	}

	private void renderReadouts(GuiGraphicsExtractor graphics) {
		Component capacityText = Component.translatable(
			"gui.dekubs_storage.capacity",
			formatLong(this.usedCapacity),
			formatLong(this.totalCapacity)
		);
		int right = this.unbound ? CONNECT_X : NETWORK_ICON_X;
		int available = Math.max(20, right - CAPACITY_X - 4);
		Component fitted = GuiText.fit(capacityText, this.font, available);
		graphics.text(this.font, fitted, CAPACITY_X, ACTION_Y + 7, UiTheme.TEXT, false);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
		this.physicalMouseX = mouseX;
		this.physicalMouseY = mouseY;
		this.lastMouseX = mouseX;
		this.lastMouseY = mouseY;
		super.extractRenderState(graphics, mouseX, mouseY, a);
	}

	@Override
	protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int logicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX - this.leftPos, this.renderOffsetY - this.topPos);
		graphics.pose().scale(this.renderScale, this.renderScale);
		if (this.renderHoveredSlot != null && this.renderHoveredSlot.isHighlightable()) {
			renderSlotHighlightBack(graphics, this.renderHoveredSlot.x, this.renderHoveredSlot.y);
		}
		super.extractSlots(graphics, logicalMouseX, logicalMouseY);
		if (this.recipeBook.isVisible()) {
			this.recipeBook.extractGhostRecipe(graphics, true);
		}
		if (this.renderHoveredSlot != null && this.renderHoveredSlot.isHighlightable()) {
			renderSlotHighlightFront(graphics, this.renderHoveredSlot.x, this.renderHoveredSlot.y);
		}
		graphics.pose().popMatrix();
	}

	@Override
	protected boolean isHovering(int left, int top, int w, int h, double mouseX, double mouseY) {
		if (this.suppressSlotHover) {
			return false;
		}
		double logicalX = this.toLogicalX(mouseX);
		double logicalY = this.toLogicalY(mouseY);
		return logicalX >= left - 1 && logicalX < left + w + 1
			&& logicalY >= top - 1 && logicalY < top + h + 1;
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
		double logicalX = this.toLogicalX(mouseX);
		double logicalY = this.toLogicalY(mouseY);
		return logicalX < 0 || logicalY < 0 || logicalX >= PANEL_WIDTH || logicalY >= PANEL_HEIGHT;
	}

	protected static void renderSlotHighlightBack(GuiGraphicsExtractor graphics, int slotX, int slotY) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_BACK, slotX - 4, slotY - 4, 24, 24);
	}

	protected static void renderSlotHighlightFront(GuiGraphicsExtractor graphics, int slotX, int slotY) {
		graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_FRONT, slotX - 4, slotY - 4, 24, 24);
	}

	protected @Nullable Slot findSlotAtLocal(double localX, double localY) {
		for (Slot slot : this.menu.slots) {
			if (slot.isActive()
				&& localX >= slot.x - 1 && localX < slot.x + 17
				&& localY >= slot.y - 1 && localY < slot.y + 17) {
				return slot;
			}
		}
		return null;
	}

	@Override
	protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		boolean overRecipeBook = this.recipeBook.isVisible() && this.isMouseOverRecipeBook(mouseX, mouseY);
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
		this.physicalMouseX = mouseX;
		this.physicalMouseY = mouseY;
		int logicalMouseX = (int) Math.round(this.toLogicalX(mouseX));
		int logicalMouseY = (int) Math.round(this.toLogicalY(mouseY));
		this.renderHoveredSlot = this.findSlotAtLocal(logicalMouseX, logicalMouseY);
		this.suppressSlotHover = true;
		try {
			super.extractContents(graphics, mouseX, mouseY, a);
		} finally {
			this.suppressSlotHover = false;
		}
		int hoveredExtra = this.hoveredExtraIndexAt(logicalMouseX, logicalMouseY);
		graphics.pose().pushMatrix();
		graphics.pose().translate(this.renderOffsetX, this.renderOffsetY);
		graphics.pose().scale(this.renderScale, this.renderScale);
		this.renderIpnLockOverlay(graphics);
		this.renderWidgets(graphics, logicalMouseX, logicalMouseY, a);
		graphics.pose().popMatrix();
		if (this.recipeBook.isVisible()) {
			this.recipeBook.extractRenderState(graphics, mouseX, mouseY, a);
		}
		this.scheduleTooltips(graphics, (int) this.physicalMouseX, (int) this.physicalMouseY, logicalMouseX, logicalMouseY, hoveredExtra);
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

	private void renderWidgets(GuiGraphicsExtractor graphics, int logicalMouseX, int logicalMouseY, float a) {
		for (GuiEventListener child : this.children()) {
			if (child instanceof Renderable renderable) {
				renderable.extractRenderState(graphics, logicalMouseX, logicalMouseY, a);
			}
			if (child instanceof UiIconButton iconButton && iconButton.isHovered() && iconButton.tooltipText() != null) {
				graphics.setTooltipForNextFrame(
					this.font,
					iconButton.tooltipText(),
					(int) this.physicalMouseX,
					(int) this.physicalMouseY
				);
			}
		}
	}

	protected int hoveredExtraIndexAt(double localX, double localY) {
		return -1;
	}

	protected void renderExtraBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
	}

	protected void scheduleExtraTooltips(GuiGraphicsExtractor graphics, int hoveredExtraIndex, int mouseX, int mouseY) {
	}

	protected void updateExtraButtons() {
	}

	private void renderIpnLockOverlay(GuiGraphicsExtractor graphics) {
		if (!IpnLockedSlots.isLoaded() || !IpnLockedSlots.isConfigModifierDown()) {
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

	private void renderGridCount(GuiGraphicsExtractor graphics, String countText, int slotX, int slotY) {
		float scaledWidth = this.font.width(countText) * COUNT_SCALE;
		float x = slotX + 16 - 1 - scaledWidth;
		float y = slotY + 16 - 1 - this.font.lineHeight * COUNT_SCALE;
		graphics.pose().pushMatrix();
		graphics.pose().translate(x, y);
		graphics.pose().scale(COUNT_SCALE, COUNT_SCALE);
		graphics.text(this.font, countText, 0, 0, 0xFFFFFFFF, true);
		graphics.pose().popMatrix();
	}

	private void scheduleTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, double localX, double localY, int hoveredExtra) {
		if (!this.menu.getCarried().isEmpty()
			|| (this.recipeBook.isVisible() && this.isMouseOverRecipeBook(mouseX, mouseY))) {
			return;
		}
		int cell = this.gridCellAt(localX, localY);
		int absoluteIndex = cell < 0 ? -1 : this.gridScroll.topRow() * StorageHubLimits.GRID_COLUMNS + cell;
		StorageHubStatePayload.GridEntry entry = this.entryAtAbsolute(absoluteIndex);
		if (entry != null) {
			List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(this.minecraft, entry.key()));
			lines.add(Component.translatable("gui.dekubs_storage.tooltip.count", formatLong(entry.count())).withStyle(ChatFormatting.GRAY));
			graphics.setTooltipForNextFrame(
				this.font,
				lines,
				entry.key().getTooltipImage(),
				mouseX,
				mouseY,
				entry.key().get(DataComponents.TOOLTIP_STYLE),
				true
			);
		} else {
			this.scheduleExtraTooltips(graphics, hoveredExtra, mouseX, mouseY);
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
		StorageSort newSort = payload.sort() == null ? StorageHubLimits.DEFAULT_SORT : payload.sort();
		String newQuery = payload.query() == null ? "" : payload.query();
		boolean datasetChanged = !newQuery.equals(this.stateQuery) || newSort != this.stateSort;
		this.currentSort = newSort;
		this.stateQuery = newQuery;
		this.stateSort = newSort;
		this.currentDiskPage = Math.max(0, payload.diskPage());
		this.diskPages = Math.max(1, payload.diskPages());
		this.totalEntries = Math.max(0, payload.totalEntries());
		this.usedCapacity = Math.max(0L, payload.usedCapacity());
		this.totalCapacity = Math.max(0L, payload.totalCapacity());
		this.diskEntries = payload.diskEntries() == null ? List.of() : List.copyOf(payload.diskEntries());
		if (datasetChanged) {
			this.gridScroll.setTopRow(0);
		}
		this.gridScroll.setTotalEntries(this.totalEntries, true);
		if (this.unbound || this.menu.networkId() == null) {
			this.gridCache.reset();
			this.gridRequestPending = false;
			this.pendingGridRequestId = 0;
			this.pendingGridStart = -1;
		} else {
			this.gridCache.markAllStale();
			if (datasetChanged) {
				this.gridRequestPending = false;
				this.pendingGridRequestId = 0;
				this.pendingGridStart = -1;
			}
		}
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

	public void acceptGridChunk(StorageGridChunkPayload payload) {
		if (payload == null || payload.networkId() == null || this.menu.networkId() == null
			|| !payload.networkId().equals(this.menu.networkId())) {
			return;
		}
		if (!this.gridRequestPending
			|| payload.requestId() != this.pendingGridRequestId
			|| payload.startIndex() != this.pendingGridStart) {
			return;
		}
		this.gridRequestPending = false;
		this.pendingGridRequestId = 0;
		this.pendingGridStart = -1;
		String query = payload.query() == null ? "" : payload.query();
		StorageSort sort = payload.sort() == null ? StorageHubLimits.DEFAULT_SORT : payload.sort();
		if (!query.equals(this.stateQuery) || sort != this.stateSort || payload.totalEntries() != this.totalEntries) {
			return;
		}
		this.gridCache.put(payload.startIndex(), payload.entries());
		int center = this.gridScroll.topRow() * StorageHubLimits.GRID_COLUMNS;
		this.gridCache.prune(center);
		this.requestVisibleChunks();
	}

	private void requestVisibleChunks() {
		if (this.unbound || this.menu.networkId() == null) {
			return;
		}
		if (this.gridRequestPending || this.stateQuery == null) {
			return;
		}
		if (this.lastAppliedRequestId != this.latestRequestId || this.totalEntries <= 0) {
			return;
		}
		int firstEntry = this.gridScroll.topRow() * StorageHubLimits.GRID_COLUMNS;
		if (firstEntry >= this.totalEntries) {
			return;
		}
		int lastEntry = Math.min(
			this.totalEntries - 1,
			firstEntry + StorageHubLimits.GRID_COLUMNS * StorageHubLimits.GRID_ROWS - 1
		);
		int firstChunk = GridChunkCache.chunkStart(firstEntry);
		int lastChunk = GridChunkCache.chunkStart(lastEntry);
		int missingStart = -1;
		for (int start = firstChunk; start <= lastChunk; start += StorageHubLimits.GRID_CHUNK_SIZE) {
			if (!this.gridCache.hasChunk(start) || this.gridCache.isStale(start)) {
				missingStart = start;
				break;
			}
		}
		if (missingStart < 0) {
			return;
		}
		this.gridRequestPending = true;
		this.pendingGridRequestId = this.nextGridRequestId++;
		this.pendingGridStart = missingStart;
		ClientPlayNetworking.send(new StorageGridChunkRequestPayload(
			this.menu.networkId(),
			this.pendingGridRequestId,
			this.stateQuery,
			this.stateSort,
			missingStart
		));
	}

	private StorageHubStatePayload.@Nullable GridEntry entryAtAbsolute(int absoluteIndex) {
		if (absoluteIndex < 0 || absoluteIndex >= this.totalEntries) {
			return null;
		}
		return this.gridCache.entryAt(absoluteIndex);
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
		double localX = this.toLogicalX(mouseX);
		double localY = this.toLogicalY(mouseY);
		Slot slot = this.findSlotAtLocal(localX, localY);
		if (slot != null && slot.hasItem()) {
			return slot.getItem();
		}
		int cell = this.gridCellAt(localX, localY);
		int absoluteIndex = cell < 0 ? -1 : this.gridScroll.topRow() * StorageHubLimits.GRID_COLUMNS + cell;
		StorageHubStatePayload.GridEntry entry = this.entryAtAbsolute(absoluteIndex);
		if (entry != null) {
			return entry.key();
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

	private static StorageSort initialSortMode() {
		ClientConfig config = ClientConfig.get();
		return config.rememberSortMode() ? config.lastSortMode() : StorageHubLimits.DEFAULT_SORT;
	}

	private void onSortToggle() {
		StorageSort next = this.currentSort.next();
		ClientConfig config = ClientConfig.get();
		if (config.rememberSortMode()) {
			config.setLastSortMode(next);
			config.save();
		}
		this.sendStateRequest(this.pendingQuery, this.currentDiskPage, next);
		this.updateSortButton();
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
		this.sendStateRequest(this.pendingQuery, diskPage, this.currentSort);
	}

	protected void sendStateRequest(String query, int diskPage, StorageSort sort) {
		String safeQuery = query == null ? "" : query;
		if (safeQuery.length() > StorageHubLimits.MAX_QUERY_LENGTH) {
			safeQuery = safeQuery.substring(0, StorageHubLimits.MAX_QUERY_LENGTH);
		}
		StorageSort safeSort = sort == null ? StorageHubLimits.DEFAULT_SORT : sort;
		boolean datasetChanged = !safeQuery.equals(this.lastRequestedQuery) || safeSort != this.currentSort;
		this.pendingQuery = safeQuery;
		this.lastRequestedQuery = safeQuery;
		this.currentDiskPage = Math.max(0, diskPage);
		this.currentSort = safeSort;
		if (datasetChanged) {
			this.gridScroll.setTopRow(0);
		}
		this.gridRequestPending = false;
		this.pendingGridRequestId = 0;
		this.pendingGridStart = -1;
		this.latestRequestId = this.nextRequestId++;
		this.statusError = null;
		ClientPlayNetworking.send(new StorageStateRequestPayload(
			this.menu.networkId(),
			this.menu.hubId(),
			this.latestRequestId,
			safeQuery,
			this.currentDiskPage,
			this.currentSort
		));
	}

	protected void updateButtons() {
		if (this.sortButton != null) {
			this.sortButton.active = !this.unbound;
		}
		if (this.depositAllButton != null) {
			this.depositAllButton.active = !this.unbound;
		}
		boolean showNetwork = this.shouldShowNetworkButton();
		boolean showConnect = showNetwork && this.unbound;
		boolean showNetworkIcon = showNetwork && !this.unbound;
		if (this.connectButton != null) {
			this.connectButton.visible = showConnect;
			this.connectButton.active = showConnect;
		}
		if (this.networkIconButton != null) {
			this.networkIconButton.visible = showNetworkIcon;
			this.networkIconButton.active = showNetworkIcon;
			if (showNetworkIcon) {
				Component name = Component.empty()
					.append(NetworkNameCache.swatch(NetworkNameCache.color(this.menu.networkId(), null)))
					.append(" ")
					.append(Component.translatable(
						"gui.dekubs_storage.network_name",
						NetworkNameCache.displayName(this.menu.networkId(), this.stateNetworkName)
					));
				Component tooltip = Component.empty()
					.append(name)
					.append(" | ")
					.append(Component.translatable("gui.dekubs_storage.change_network").withStyle(ChatFormatting.GRAY));
				this.networkIconButton.setTooltipText(tooltip, Component.translatable("gui.dekubs_storage.change_network"));
			}
		}
		this.updateExtraButtons();
	}

	private void updateSortButton() {
		if (this.sortButton == null) {
			return;
		}
		this.sortButton.setIcon(sortIcon(this.currentSort));
		this.sortButton.setNarration(Component.translatable(
			"gui.dekubs_storage.sort.tooltip",
			Component.translatable(this.currentSort.translationKey())
		));
	}

	private static Identifier sortIcon(StorageSort sort) {
		return switch (sort) {
			case NAME_ASC -> UiTheme.ICON_SORT_NAME_ASC;
			case NAME_DESC -> UiTheme.ICON_SORT_NAME_DESC;
			case COUNT_DESC -> UiTheme.ICON_SORT_COUNT_DESC;
			case COUNT_ASC -> UiTheme.ICON_SORT_COUNT_ASC;
		};
	}

	private boolean isInsideStorageWell(double localX, double localY) {
		return localX >= GRID_WELL_X
			&& localX < GRID_WELL_X + GRID_WELL_WIDTH
			&& localY >= GRID_WELL_Y
			&& localY < GRID_WELL_Y + GRID_WELL_HEIGHT;
	}

	private boolean isInsideGrid(double localX, double localY) {
		return localX >= GRID_X
			&& localX < GRID_X + StorageHubLimits.GRID_COLUMNS * CELL_PITCH
			&& localY >= GRID_Y
			&& localY < GRID_Y + StorageHubLimits.GRID_ROWS * CELL_PITCH;
	}

	private int gridCellAt(double localX, double localY) {
		if (!this.isInsideGrid(localX, localY)) {
			return -1;
		}
		int column = (int) ((localX - GRID_X) / CELL_PITCH);
		int row = (int) ((localY - GRID_Y) / CELL_PITCH);
		if (column < 0 || column >= StorageHubLimits.GRID_COLUMNS || row < 0 || row >= StorageHubLimits.GRID_ROWS) {
			return -1;
		}
		return row * StorageHubLimits.GRID_COLUMNS + column;
	}

	protected void renderPlateText(GuiGraphicsExtractor graphics, Component message, int centerX, int textY) {
		int textWidth = this.font.width(message);
		int textX = centerX - textWidth / 2;
		graphics.fill(textX - 4, textY - 3, textX + textWidth + 4, textY + 11, UiTheme.PLATE);
		graphics.text(this.font, message, textX, textY, UiTheme.TEXT, false);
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
