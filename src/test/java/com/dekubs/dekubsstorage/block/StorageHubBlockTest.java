package com.dekubs.dekubsstorage.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.dekubs.dekubsstorage.TestBuffers;
import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.item.NetworkBinding;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModComponents;
import java.util.Set;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StorageHubBlockTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	@Test
	void defaultsToNorthFacingAndOnlyTracksHorizontalDirections() {
		BlockState state = ModBlocks.STORAGE_HUB.defaultBlockState();
		assertEquals(Direction.NORTH, state.getValue(StorageHubBlock.FACING));
		assertEquals(
			Set.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST),
			Set.copyOf(StorageHubBlock.FACING.getPossibleValues())
		);
		assertEquals(Direction.EAST, state.setValue(StorageHubBlock.FACING, Direction.EAST).getValue(StorageHubBlock.FACING));
	}

	@Test
	void hubBlockItemIsPlainAndUnbound() {
		ItemStack stack = new ItemStack(ModBlocks.STORAGE_HUB_ITEM);
		assertEquals(64, stack.getMaxStackSize());
		assertFalse(stack.has(ModComponents.BOUND_NETWORK));
		assertFalse(stack.has(ModComponents.BOUND_NETWORK_NAME));
		assertNull(NetworkBinding.boundNetwork(stack));
		ItemStack decoded = TestBuffers.roundTrip(ItemStack.STREAM_CODEC, stack);
		assertFalse(decoded.has(ModComponents.BOUND_NETWORK));
	}
}
