package com.dekubs.dekubsstorage.recipe;

import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskSummary;
import com.dekubs.dekubsstorage.storage.DiskTier;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

public final class DiskUpgradeRecipe implements CraftingRecipe {
	public static final MapCodec<DiskUpgradeRecipe> MAP_CODEC = ShapedRecipe.MAP_CODEC.xmap(
		DiskUpgradeRecipe::new,
		DiskUpgradeRecipe::getCompose
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, DiskUpgradeRecipe> STREAM_CODEC = ShapedRecipe.STREAM_CODEC.map(
		DiskUpgradeRecipe::new,
		DiskUpgradeRecipe::getCompose
	);
	public static final RecipeSerializer<DiskUpgradeRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

	private final ShapedRecipe compose;

	public DiskUpgradeRecipe(ShapedRecipe compose) {
		this.compose = compose;
	}

	private ShapedRecipe getCompose() {
		return this.compose;
	}

	@Override
	public boolean matches(CraftingInput input, Level level) {
		return this.compose.matches(input, level) && findDisk(input) != null;
	}

	@Override
	public ItemStack assemble(CraftingInput input) {
		ItemStack result = this.compose.assemble(input);
		ItemStack source = findDisk(input);
		if (result.isEmpty() || source == null) {
			return result;
		}
		result.applyComponents(source.getComponentsPatch());
		DiskTier targetTier = DiskTiers.forItem(result);
		if (targetTier != null) {
			DiskSummary sourceSummary = source.get(ModComponents.DISK_SUMMARY);
			int stored = sourceSummary == null ? 0 : sourceSummary.stored();
			result.set(ModComponents.DISK_SUMMARY, new DiskSummary(targetTier.capacity(), Math.min(stored, targetTier.capacity())));
		}
		return result;
	}

	private static @Nullable ItemStack findDisk(CraftingInput input) {
		for (int slot = 0; slot < input.size(); slot++) {
			ItemStack stack = input.getItem(slot);
			if (DiskTiers.isDiskItem(stack)) {
				return stack;
			}
		}
		return null;
	}

	@Override
	public RecipeSerializer<? extends CraftingRecipe> getSerializer() {
		return SERIALIZER;
	}

	@Override
	public boolean showNotification() {
		return this.compose.showNotification();
	}

	@Override
	public String group() {
		return this.compose.group();
	}

	@Override
	public CraftingBookCategory category() {
		return this.compose.category();
	}

	@Override
	public PlacementInfo placementInfo() {
		return this.compose.placementInfo();
	}

	@Override
	public List<RecipeDisplay> display() {
		return this.compose.display();
	}
}
