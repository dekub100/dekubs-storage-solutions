package com.dekubs.dekubsstorage.block;

import com.dekubs.dekubsstorage.item.NetworkBinding;
import com.dekubs.dekubsstorage.network.StorageError;
import com.dekubs.dekubsstorage.storage.DiskStore;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

public class WirelessAccessPointBlock extends BaseEntityBlock {
	public WirelessAccessPointBlock(Properties properties) {
		super(properties);
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos worldPosition, BlockState blockState) {
		return new WirelessAccessPointBlockEntity(worldPosition, blockState);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}
		if (!(level.getBlockEntity(pos) instanceof WirelessAccessPointBlockEntity accessPoint)) {
			return InteractionResult.PASS;
		}
		DiskStore store = DiskStore.get(serverLevel);
		if (accessPoint.ensureValidBinding(store)) {
			StorageError access = NetworkBinding.validateAccess(store, accessPoint.getBoundNetwork(), player.getUUID());
			if (access != StorageError.NONE) {
				return NetworkBinding.deny(player, access);
			}
		}
		player.openMenu(accessPoint);
		return InteractionResult.SUCCESS;
	}
}
