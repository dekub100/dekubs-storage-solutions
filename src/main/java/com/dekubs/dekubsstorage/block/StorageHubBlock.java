package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.item.NetworkBinding;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.advancement.ModCriteria;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.sound.SoundCue;
import com.dekubs.dekubsstorage.sound.SoundFeedback;
import com.dekubs.dekubsstorage.storage.EndpointLocation;
import com.dekubs.dekubsstorage.storage.HubRecord;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import com.dekubs.dekubsstorage.network.NetworkManagerService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

public class StorageHubBlock extends BaseEntityBlock {
	public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;

	public StorageHubBlock(Properties properties) {
		super(properties);
		registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos worldPosition, BlockState blockState) {
		return new StorageHubBlockEntity(worldPosition, blockState);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
		if (level.getBlockEntity(pos) instanceof StorageHubBlockEntity hub) {
			UUID hubId = hub.ensureHubId();
			if (level instanceof ServerLevel serverLevel) {
				DiskStore store = DiskStore.get(serverLevel);
				store.ensureHub(hubId);
				EndpointLocation location = new EndpointLocation(serverLevel.dimension().identifier(), pos);
				if (store.updateHubLocation(hubId, location)) {
					NetworkManagerService.broadcastRows(serverLevel.getServer());
				}
			}
		}
	}

	@Override
	protected InteractionResult useItemOn(
		ItemStack itemStack,
		BlockState state,
		Level level,
		BlockPos pos,
		Player player,
		InteractionHand hand,
		BlockHitResult hitResult
	) {
		if (!DiskTiers.isDiskItem(itemStack)) {
			if (DiskTiers.forItem(itemStack) != null) {
				if (level.isClientSide()) {
					return InteractionResult.SUCCESS;
				}
				return deny(player, StorageError.INVALID_DISK);
			}
			return openHub(level, pos, player);
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}
		if (!(level.getBlockEntity(pos) instanceof StorageHubBlockEntity hub)) {
			return InteractionResult.PASS;
		}
		DiskStore store = DiskStore.get(serverLevel);
		UUID hubId = hub.ensureHubRecord(store);
		HubRecord hubRecord = store.ensureHub(hubId);
		if (!canManageDiskBay(store, hubRecord, player)) {
			return deny(player, StorageError.NOT_OWNER);
		}
		ItemStack disk = itemStack.copyWithCount(1);
		int targetSlot = store.firstFreeSlot(hubId);
		DiskStore.InstallResult result = store.installDisk(hubId, targetSlot, disk);
		if (result != DiskStore.InstallResult.SUCCESS) {
			return deny(player, mapInstallError(result));
		}
		itemStack.shrink(1);
		if (player instanceof ServerPlayer serverPlayer) {
			ModCriteria.DISK_INSTALL.trigger(serverPlayer);
			SoundFeedback.play(serverPlayer, SoundCue.DISK_INSTALL);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (!player.getMainHandItem().isEmpty()) {
			return InteractionResult.PASS;
		}
		if (player.isSecondaryUseActive()) {
			if (level.isClientSide()) {
				return InteractionResult.SUCCESS;
			}
			if (!(level instanceof ServerLevel serverLevel)) {
				return InteractionResult.PASS;
			}
			if (!(level.getBlockEntity(pos) instanceof StorageHubBlockEntity hub)) {
				return InteractionResult.PASS;
			}
			DiskStore store = DiskStore.get(serverLevel);
			UUID hubId = hub.ensureHubRecord(store);
			HubRecord hubRecord = store.ensureHub(hubId);
			if (!canManageDiskBay(store, hubRecord, player)) {
				return deny(player, StorageError.NOT_OWNER);
			}
			if (player.getInventory().getFreeSlot() == -1) {
				return deny(player, StorageError.INVENTORY_FULL);
			}
			ItemStack removed = store.removeHighestDisk(hubId);
			if (removed == null) {
				return deny(player, StorageError.NO_DISKS);
			}
			player.getInventory().placeItemBackInInventory(removed, true, Prediction.SERVER_ONLY);
			if (player instanceof ServerPlayer serverPlayer) {
				SoundFeedback.play(serverPlayer, SoundCue.DISK_REMOVE);
			}
			return InteractionResult.SUCCESS;
		}
		return openHub(level, pos, player);
	}

	private static boolean canManageDiskBay(DiskStore store, HubRecord hubRecord, Player player) {
		UUID boundNetwork = hubRecord.boundNetwork();
		if (boundNetwork == null) {
			return true;
		}
		NetworkRecord network = store.getNetwork(boundNetwork);
		return network != null && network.isOwnedBy(player.getUUID());
	}

	private static InteractionResult openHub(Level level, BlockPos pos, Player player) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}
		if (!(level.getBlockEntity(pos) instanceof StorageHubBlockEntity hub)) {
			return InteractionResult.PASS;
		}
		DiskStore store = DiskStore.get(serverLevel);
		UUID hubId = hub.ensureHubRecord(store);
		HubRecord hubRecord = store.ensureHub(hubId);
		UUID networkId = hubRecord.boundNetwork();
		if (networkId != null) {
			StorageError access = NetworkBinding.validateAccess(store, networkId, player.getUUID());
			if (access != StorageError.NONE) {
				return deny(player, access);
			}
		}
		player.openMenu(hub);
		return InteractionResult.SUCCESS;
	}

	private static InteractionResult deny(Player player, StorageError error) {
		player.sendOverlayMessage(Component.translatable(error.translationKey()));
		return InteractionResult.CONSUME;
	}

	private static StorageError mapInstallError(DiskStore.InstallResult result) {
		return switch (result) {
			case SUCCESS -> StorageError.NONE;
			case INVALID_DISK -> StorageError.INVALID_DISK;
			case ALREADY_INSTALLED -> StorageError.ALREADY_INSTALLED;
			case SLOT_OCCUPIED, SLOT_EMPTY, INVALID_SLOT, HUB_MISSING, NETWORK_MISSING -> StorageError.INVALID_REQUEST;
		};
	}
}
