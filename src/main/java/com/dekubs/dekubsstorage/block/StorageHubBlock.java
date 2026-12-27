package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

public class StorageHubBlock extends BaseEntityBlock {
	public StorageHubBlock(Properties properties) {
		super(properties);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos worldPosition, BlockState blockState) {
		return new StorageHubBlockEntity(worldPosition, blockState);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack itemStack) {
		if (level.getBlockEntity(pos) instanceof StorageHubBlockEntity hub) {
			hub.initializeForPlacement(by instanceof Player player ? player.getUUID() : null);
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
			if (itemStack.getItem() instanceof BlockItem) {
				return openHub(level, pos, player);
			}
			return InteractionResult.TRY_WITH_EMPTY_HAND;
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
		if (!hub.isOwnedBy(player.getUUID())) {
			return InteractionResult.CONSUME;
		}
		UUID networkId = hub.ensureNetworkId();
		DiskStore store = DiskStore.get(serverLevel);
		ItemStack disk = itemStack.copyWithCount(1);
		DiskStore.InstallResult result = store.installDisk(networkId, disk);
		if (result != DiskStore.InstallResult.SUCCESS) {
			return InteractionResult.CONSUME;
		}
		int targetSlot = hub.firstFreeSlot();
		if (!hub.installDiskAt(targetSlot, disk)) {
			UUID diskId = disk.get(ModComponents.DISK_ID);
			if (diskId != null) {
				store.removeDisk(networkId, diskId);
			}
			return InteractionResult.CONSUME;
		}
		itemStack.shrink(1);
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
			if (!hub.isOwnedBy(player.getUUID())) {
				return InteractionResult.CONSUME;
			}
			if (player.getInventory().getFreeSlot() == -1) {
				player.sendOverlayMessage(Component.translatable("gui.dekubs_storage.error.inventory_full"));
				return InteractionResult.CONSUME;
			}
			UUID networkId = hub.ensureNetworkId();
			ItemStack removed = hub.removeHighestInstalledDisk();
			if (removed == null) {
				return InteractionResult.CONSUME;
			}
			DiskStore store = DiskStore.get(serverLevel);
			UUID diskId = removed.get(ModComponents.DISK_ID);
			if (diskId != null) {
				store.removeDisk(networkId, diskId);
			}
			store.refreshSummary(removed);
			player.getInventory().placeItemBackInInventory(removed, true, Prediction.SERVER_ONLY);
			return InteractionResult.SUCCESS;
		}
		return openHub(level, pos, player);
	}

	private static InteractionResult openHub(Level level, BlockPos pos, Player player) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(level instanceof ServerLevel)) {
			return InteractionResult.PASS;
		}
		if (!(level.getBlockEntity(pos) instanceof StorageHubBlockEntity hub)) {
			return InteractionResult.PASS;
		}
		if (!hub.isOwnedBy(player.getUUID())) {
			player.sendOverlayMessage(Component.translatable("gui.dekubs_storage.error.not_owner"));
			return InteractionResult.CONSUME;
		}
		hub.ensureNetworkId();
		player.openMenu(hub);
		return InteractionResult.SUCCESS;
	}
}
