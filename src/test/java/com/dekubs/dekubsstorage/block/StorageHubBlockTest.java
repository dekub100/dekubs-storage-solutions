package com.dekubs.dekubsstorage.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import java.util.Set;
import net.minecraft.core.Direction;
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
}
