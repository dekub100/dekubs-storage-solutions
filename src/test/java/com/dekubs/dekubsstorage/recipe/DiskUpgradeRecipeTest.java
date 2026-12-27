package com.dekubs.dekubsstorage.recipe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dekubs.dekubsstorage.TestBuffers;
import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DiskUpgradeRecipeTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static DiskUpgradeRecipe recipe(String sourceTierId, String targetTierId, Item material) {
		DiskTier source = DiskTiers.byId(sourceTierId);
		DiskTier target = DiskTiers.byId(targetTierId);
		ShapedRecipePattern pattern = ShapedRecipePattern.of(
			Map.of('M', Ingredient.of(material), 'D', Ingredient.of(source.item())),
			"MMM",
			"MDM",
			"MMM"
		);
		ShapedRecipe shaped = new ShapedRecipe(
			new Recipe.CommonInfo(true),
			new CraftingRecipe.CraftingBookInfo(CraftingBookCategory.MISC, ""),
			pattern,
			new ItemStackTemplate(target.item())
		);
		return new DiskUpgradeRecipe(shaped);
	}

	private static CraftingInput input(ItemStack center, Item material) {
		List<ItemStack> items = new ArrayList<>();
		for (int index = 0; index < 9; index++) {
			items.add(index == 4 ? center : new ItemStack(material));
		}
		return CraftingInput.of(3, 3, items);
	}

	@Test
	void blankDiskUpgradesToTargetTierWithoutDiskId() {
		DiskUpgradeRecipe recipe = recipe("disk_tier_1", "disk_tier_2", Items.IRON_INGOT);
		CraftingInput input = input(new ItemStack(DiskTiers.byId("disk_tier_1").item()), Items.IRON_INGOT);
		assertTrue(recipe.matches(input, null));
		ItemStack result = recipe.assemble(input);
		assertTrue(result.is(DiskTiers.byId("disk_tier_2").item()));
		assertEquals(1, result.getCount());
		assertNull(result.get(ModComponents.DISK_ID));
		assertEquals(new DiskSummary(5_000, 0), result.get(ModComponents.DISK_SUMMARY));
	}

	@Test
	void filledDiskUpgradePreservesIdItemsAndCustomName() {
		DiskUpgradeRecipe recipe = recipe("disk_tier_2", "disk_tier_3", Items.GOLD_INGOT);
		DiskTier sourceTier = DiskTiers.byId("disk_tier_2");
		UUID diskId = UUID.randomUUID();
		ItemStack source = new ItemStack(sourceTier.item());
		source.set(ModComponents.DISK_ID, diskId);
		source.set(ModComponents.DISK_SUMMARY, new DiskSummary(5_000, 1_234));
		source.set(DataComponents.CUSTOM_NAME, Component.literal("Precious"));
		CraftingInput input = input(source, Items.GOLD_INGOT);

		assertTrue(recipe.matches(input, null));
		ItemStack result = recipe.assemble(input);
		assertTrue(result.is(DiskTiers.byId("disk_tier_3").item()));
		assertEquals(diskId, result.get(ModComponents.DISK_ID));
		assertEquals(new DiskSummary(25_000, 1_234), result.get(ModComponents.DISK_SUMMARY));
		assertEquals("Precious", result.getHoverName().getString());
		assertEquals(new DiskSummary(5_000, 1_234), source.get(ModComponents.DISK_SUMMARY));
	}

	@Test
	void rejectsWrongDiskAndWrongMaterialAndRoundTripsCodec() {
		DiskUpgradeRecipe recipe = recipe("disk_tier_3", "disk_tier_4", Items.EMERALD_BLOCK);
		assertFalse(recipe.matches(input(new ItemStack(DiskTiers.byId("disk_tier_3").item()), Items.DIAMOND_BLOCK), null));
		assertFalse(recipe.matches(input(new ItemStack(DiskTiers.byId("disk_tier_2").item()), Items.EMERALD_BLOCK), null));
		assertTrue(recipe.matches(input(new ItemStack(DiskTiers.byId("disk_tier_3").item()), Items.EMERALD_BLOCK), null));
		assertSame(DiskUpgradeRecipe.SERIALIZER, recipe.getSerializer());

		DiskUpgradeRecipe decoded = TestBuffers.roundTrip(DiskUpgradeRecipe.STREAM_CODEC, recipe);
		assertTrue(decoded.matches(input(new ItemStack(DiskTiers.byId("disk_tier_3").item()), Items.EMERALD_BLOCK), null));
		assertTrue(decoded.assemble(input(new ItemStack(DiskTiers.byId("disk_tier_3").item()), Items.EMERALD_BLOCK))
			.is(DiskTiers.byId("disk_tier_4").item()));
	}
}
