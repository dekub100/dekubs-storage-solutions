package com.dekubs.dekubsstorage;

import com.dekubs.dekubsstorage.advancement.ModCriteria;
import com.dekubs.dekubsstorage.block.EndpointBreakGuard;
import com.dekubs.dekubsstorage.command.OrphanCommand;
import com.dekubs.dekubsstorage.network.LiveRefresh;
import com.dekubs.dekubsstorage.network.ModPayloads;
import com.dekubs.dekubsstorage.network.NetworkNameSync;
import com.dekubs.dekubsstorage.network.ServerConfigSync;
import com.dekubs.dekubsstorage.registry.ModBlockEntities;
import com.dekubs.dekubsstorage.registry.ModBlocks;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.registry.ModCreativeTabs;
import com.dekubs.dekubsstorage.registry.ModItems;
import com.dekubs.dekubsstorage.registry.ModMenus;
import com.dekubs.dekubsstorage.registry.ModRecipes;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.item.v1.ItemComponentTooltipProviderRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DekubsStorage implements ModInitializer {
	public static final String MOD_ID = "dekubs_storage";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static boolean contentInitialized;

	@Override
	public void onInitialize() {
		initializeContent();
		EndpointBreakGuard.register();
		OrphanCommand.register();
		ServerTickEvents.END_SERVER_TICK.register(LiveRefresh::onServerTick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			sender.sendPacket(NetworkNameSync.build(server));
			sender.sendPacket(ServerConfigSync.buildPayload(server, handler.player));
		});
		LOGGER.info("dekub's storage solutions loaded");
	}

	public static synchronized void initializeContent() {
		if (contentInitialized) {
			return;
		}
		ModComponents.register();
		ModBlocks.register();
		ModItems.register();
		ModRecipes.register();
		ModBlockEntities.register();
		ModMenus.register();
		ModCreativeTabs.register();
		ItemComponentTooltipProviderRegistry.addAfter(DataComponents.DAMAGE, ModComponents.DISK_SUMMARY);
		ModCriteria.init();
		ModPayloads.register();
		contentInitialized = true;
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
