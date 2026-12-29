package com.dekubs.dekubsstorage.menu;

import com.dekubs.dekubsstorage.block.WirelessAccessPointBlockEntity;
import com.dekubs.dekubsstorage.network.AccessPointFilterService;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.anti_ad.mc.ipn.api.IPNIgnore;
import org.jspecify.annotations.Nullable;

@IPNIgnore
public class WirelessAccessPointMenu extends AbstractContainerMenu {
	public static final int INSERT_SLOT = 0;
	public static final int PLAYER_SLOT_START = 1;
	public static final int PLAYER_SLOT_COUNT = 36;
	public static final int PLAYER_SLOT_END = PLAYER_SLOT_START + PLAYER_SLOT_COUNT;
	public static final int INSERT_SLOT_X = 80;
	public static final int INSERT_SLOT_Y = 35;
	public static final int INVENTORY_LEFT = 8;
	public static final int INVENTORY_TOP = 84;
	private static final int CONTAINER_SIZE = 1;

	private final Container container;
	private final Inventory inventory;
	private final @Nullable WirelessAccessPointBlockEntity accessPoint;
	private final BlockPos pos;
	private final @Nullable UUID boundNetwork;
	private final @Nullable String cachedNetworkName;
	private final boolean canManageBinding;
	private ItemStack clientFilter = ItemStack.EMPTY;
	private boolean depositing;

	public WirelessAccessPointMenu(int containerId, Inventory inventory) {
		this(
			containerId,
			inventory,
			new SimpleContainer(CONTAINER_SIZE),
			null,
			BlockPos.ZERO,
			null,
			null,
			true,
			ItemStack.EMPTY
		);
	}

	public WirelessAccessPointMenu(int containerId, Inventory inventory, WirelessAccessPointOpenData data) {
		this(
			containerId,
			inventory,
			new SimpleContainer(CONTAINER_SIZE),
			null,
			data.pos(),
			data.boundNetwork(),
			data.cachedNetworkName(),
			data.canManageBinding(),
			WirelessAccessPointBlockEntity.normalizeFilter(data.filter())
		);
	}

	public WirelessAccessPointMenu(int containerId, Inventory inventory, WirelessAccessPointBlockEntity accessPoint) {
		this(containerId, inventory, accessPoint, null);
	}

	public WirelessAccessPointMenu(
		int containerId,
		Inventory inventory,
		WirelessAccessPointBlockEntity accessPoint,
		@Nullable Player player
	) {
		this(
			containerId,
			inventory,
			accessPoint.getInsertContainer(),
			accessPoint,
			accessPoint.getBlockPos(),
			accessPoint.getBoundNetwork(),
			boundNetworkName(accessPoint),
			canManageBinding(accessPoint, player),
			ItemStack.EMPTY
		);
	}

	private static @Nullable String boundNetworkName(WirelessAccessPointBlockEntity accessPoint) {
		if (!(accessPoint.getLevel() instanceof ServerLevel serverLevel) || accessPoint.getBoundNetwork() == null) {
			return null;
		}
		NetworkRecord network = DiskStore.get(serverLevel).getNetwork(accessPoint.getBoundNetwork());
		return network == null ? null : network.name();
	}

	private static boolean canManageBinding(WirelessAccessPointBlockEntity accessPoint, @Nullable Player player) {
		if (accessPoint.getBoundNetwork() == null) {
			return true;
		}
		if (player == null || !(accessPoint.getLevel() instanceof ServerLevel serverLevel)) {
			return false;
		}
		NetworkRecord network = DiskStore.get(serverLevel).getNetwork(accessPoint.getBoundNetwork());
		return network != null && (network.isOwnedBy(player.getUUID()) || player.getUUID().equals(accessPoint.getBinder()));
	}

	private WirelessAccessPointMenu(
		int containerId,
		Inventory inventory,
		Container container,
		@Nullable WirelessAccessPointBlockEntity accessPoint,
		BlockPos pos,
		@Nullable UUID boundNetwork,
		@Nullable String cachedNetworkName,
		boolean canManageBinding,
		ItemStack clientFilter
	) {
		super(ModMenus.WIRELESS_ACCESS_POINT, containerId);
		checkContainerSize(container, CONTAINER_SIZE);
		this.container = container;
		this.inventory = inventory;
		this.accessPoint = accessPoint;
		this.pos = pos;
		this.boundNetwork = boundNetwork;
		this.cachedNetworkName = cachedNetworkName;
		this.canManageBinding = canManageBinding;
		this.clientFilter = WirelessAccessPointBlockEntity.normalizeFilter(clientFilter);
		this.addSlot(new InsertSlot(container, INSERT_SLOT, INSERT_SLOT_X, INSERT_SLOT_Y));
		this.addStandardInventorySlots(inventory, INVENTORY_LEFT, INVENTORY_TOP);
	}

	public @Nullable UUID boundNetwork() {
		return this.boundNetwork;
	}

	public ItemStack filter() {
		return this.accessPoint != null
			? this.accessPoint.getFilter()
			: WirelessAccessPointBlockEntity.normalizeFilter(this.clientFilter);
	}

	public void setClientFilter(ItemStack filter) {
		this.clientFilter = WirelessAccessPointBlockEntity.normalizeFilter(filter);
	}

	private @Nullable UUID activeBoundNetwork() {
		return this.accessPoint != null ? this.accessPoint.getBoundNetwork() : this.boundNetwork;
	}

	public boolean isBound() {
		return this.activeBoundNetwork() != null;
	}

	public boolean canManageBinding() {
		return this.canManageBinding;
	}

	public BlockPos pos() {
		return this.pos;
	}

	public @Nullable String cachedNetworkName() {
		return this.cachedNetworkName;
	}

	@Override
	public boolean stillValid(Player player) {
		if (player.level().isClientSide()) {
			return true;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return false;
		}
		if (this.accessPoint == null) {
			return false;
		}
		WirelessAccessPointBlockEntity accessPoint = this.accessPoint;
		if (level.getBlockEntity(accessPoint.getBlockPos()) != accessPoint) {
			return false;
		}
		if (!Container.stillValidBlockEntity(accessPoint, player)) {
			return false;
		}
		DiskStore store = DiskStore.get(level);
		accessPoint.ensureValidBinding(store);
		UUID current = accessPoint.getBoundNetwork();
		return isValidBinding(store, this.boundNetwork, current, player.getUUID());
	}

	static boolean isValidBinding(
		DiskStore store,
		@Nullable UUID menuBoundNetwork,
		@Nullable UUID currentBoundNetwork,
		UUID playerId
	) {
		if (!Objects.equals(menuBoundNetwork, currentBoundNetwork)) {
			return false;
		}
		if (currentBoundNetwork == null) {
			return true;
		}
		NetworkRecord network = store.getNetwork(currentBoundNetwork);
		return network != null && network.hasFullAccess(playerId);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int slotIndex) {
		if (player.level().isClientSide()) {
			return ItemStack.EMPTY;
		}
		if (!(player.level() instanceof ServerLevel)) {
			return ItemStack.EMPTY;
		}
		if (slotIndex < 0 || slotIndex >= this.slots.size()) {
			return ItemStack.EMPTY;
		}
		Slot slot = this.slots.get(slotIndex);
		if (!slot.hasItem()) {
			return ItemStack.EMPTY;
		}
		if (!this.stillValid(player)) {
			return ItemStack.EMPTY;
		}
		ItemStack stack = slot.getItem();
		if (slotIndex == INSERT_SLOT) {
			if (this.moveItemStackTo(stack, PLAYER_SLOT_START, PLAYER_SLOT_END, true)) {
				if (stack.isEmpty()) {
					slot.setByPlayer(ItemStack.EMPTY);
				} else {
					slot.setChanged();
				}
			}
			return ItemStack.EMPTY;
		}
		if (slotIndex >= PLAYER_SLOT_START && slotIndex < PLAYER_SLOT_END) {
			if (this.accessPoint != null && player.level() instanceof ServerLevel serverLevel) {
				AccessPointFilterService.applyFilter(serverLevel, this.accessPoint, stack);
			}
			return ItemStack.EMPTY;
		}
		return ItemStack.EMPTY;
	}

	private void depositFromInsertSlot() {
		if (this.depositing || this.accessPoint == null) {
			return;
		}
		Level level = this.inventory.player.level();
		if (!(level instanceof ServerLevel serverLevel)) {
			return;
		}
		if (!this.stillValid(this.inventory.player)) {
			return;
		}
		UUID networkId = this.accessPoint.getBoundNetwork();
		if (networkId == null) {
			return;
		}
		this.depositing = true;
		try {
			depositInsertStack(DiskStore.get(serverLevel), networkId, this.container);
		} finally {
			this.depositing = false;
		}
	}

	static int depositInsertStack(@Nullable DiskStore store, @Nullable UUID networkId, @Nullable Container container) {
		if (store == null || networkId == null || container == null) {
			return 0;
		}
		if (store.getNetwork(networkId) == null) {
			return 0;
		}
		ItemStack stack = container.getItem(INSERT_SLOT);
		if (stack.isEmpty()) {
			return 0;
		}
		int accepted = store.deposit(networkId, stack, stack.getCount());
		if (accepted <= 0) {
			return 0;
		}
		int remaining = stack.getCount() - accepted;
		if (remaining <= 0) {
			container.setItem(INSERT_SLOT, ItemStack.EMPTY);
		} else {
			container.setItem(INSERT_SLOT, stack.copyWithCount(remaining));
		}
		return accepted;
	}

	private final class InsertSlot extends Slot {
		private InsertSlot(Container container, int slot, int x, int y) {
			super(container, slot, x, y);
		}

		@Override
		public boolean mayPlace(ItemStack stack) {
			return WirelessAccessPointMenu.this.isBound();
		}

		@Override
		public void setByPlayer(ItemStack stack, ItemStack previous) {
			super.setByPlayer(stack, previous);
			WirelessAccessPointMenu.this.depositFromInsertSlot();
		}
	}
}
