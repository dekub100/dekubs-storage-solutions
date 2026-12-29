package com.dekubs.dekubsstorage.command;

import com.dekubs.dekubsstorage.network.NetworkManagerService;
import com.dekubs.dekubsstorage.network.NetworkNameSync;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskRecord;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.HubRecord;
import com.dekubs.dekubsstorage.storage.InstalledDisk;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import com.mojang.brigadier.Command;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;

public final class OrphanCommand {
	private static boolean registered;

	private OrphanCommand() {
	}

	public static void register() {
		if (registered) {
			return;
		}
		registered = true;
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> dispatcher.register(
			Commands.literal("dekubs_storage")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("orphans")
					.then(Commands.literal("list").executes(context -> listOrphans(context.getSource())))
					.then(Commands.literal("delete")
						.then(Commands.argument("uuid", UuidArgument.uuid())
							.executes(context -> deleteOrphan(context.getSource(), UuidArgument.getUuid(context, "uuid"))))))
				.then(Commands.literal("networks")
					.then(Commands.literal("list").executes(context -> listNetworks(context.getSource())))
					.then(Commands.literal("delete")
						.then(Commands.argument("uuid", UuidArgument.uuid())
							.executes(context -> deleteNetwork(context.getSource(), UuidArgument.getUuid(context, "uuid"))))))
		));
	}

	private static int listOrphans(CommandSourceStack source) {
		DiskStore store = DiskStore.get(source.getServer());
		SortedMap<UUID, DiskRecord> records = store.getUninstalledRecords();
		if (records.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("commands.dekubs_storage.orphans.empty"), false);
			return Command.SINGLE_SUCCESS;
		}
		for (Map.Entry<UUID, DiskRecord> entry : records.entrySet()) {
			Component line = Component.translatable(
				"commands.dekubs_storage.orphans.entry",
				uuidComponent(entry.getKey()),
				entry.getValue().storedCount(),
				entry.getValue().capacity()
			);
			source.sendSuccess(() -> line, false);
		}
		return records.size();
	}

	private static int deleteOrphan(CommandSourceStack source, UUID diskId) {
		DiskStore store = DiskStore.get(source.getServer());
		if (store.isInstalled(diskId)) {
			source.sendFailure(Component.translatable("commands.dekubs_storage.orphans.delete.installed", uuidComponent(diskId)));
			return 0;
		}
		if (!store.deleteUninstalledRecord(diskId)) {
			source.sendFailure(Component.translatable("commands.dekubs_storage.orphans.delete.not_found", uuidComponent(diskId)));
			return 0;
		}
		source.sendSuccess(
			() -> Component.translatable("commands.dekubs_storage.orphans.delete.success", uuidComponent(diskId)),
			true
		);
		return Command.SINGLE_SUCCESS;
	}

	private static int listNetworks(CommandSourceStack source) {
		DiskStore store = DiskStore.get(source.getServer());
		SortedMap<UUID, NetworkRecord> networks = store.getNetworks();
		if (networks.isEmpty()) {
			source.sendSuccess(() -> Component.translatable("commands.dekubs_storage.networks.empty"), false);
			return Command.SINGLE_SUCCESS;
		}
		for (Map.Entry<UUID, NetworkRecord> entry : networks.entrySet()) {
			NetworkRecord network = entry.getValue();
			Component owner = network.owner() == null
				? Component.translatable("commands.dekubs_storage.networks.no_owner")
				: uuidComponent(network.owner());
			int hubCount = store.boundHubCount(entry.getKey());
			Component line = Component.translatable(
				"commands.dekubs_storage.networks.entry",
				uuidComponent(entry.getKey()),
				owner,
				network.displayName(),
				hubCount,
				diskList(store, entry.getKey())
			);
			source.sendSuccess(() -> line, false);
		}
		return networks.size();
	}

	private static int deleteNetwork(CommandSourceStack source, UUID networkId) {
		DiskStore store = DiskStore.get(source.getServer());
		if (store.getNetwork(networkId) == null) {
			source.sendFailure(Component.translatable("commands.dekubs_storage.networks.delete.not_found", uuidComponent(networkId)));
			return 0;
		}
		List<UUID> unbound = store.removeNetwork(networkId);
		NetworkNameSync.broadcast(source.getServer());
		NetworkManagerService.broadcastRows(source.getServer());
		if (unbound.isEmpty()) {
			source.sendSuccess(
				() -> Component.translatable("commands.dekubs_storage.networks.delete.success", uuidComponent(networkId)),
				true
			);
		} else {
			source.sendSuccess(
				() -> Component.translatable(
					"commands.dekubs_storage.networks.delete.success_hubs",
					uuidComponent(networkId),
					unbound.size()
				),
				true
			);
		}
		return Command.SINGLE_SUCCESS;
	}

	private static Component diskList(DiskStore store, UUID networkId) {
		List<String> parts = new ArrayList<>();
		for (UUID hubId : store.boundHubIds(networkId)) {
			HubRecord hub = store.getHub(hubId);
			if (hub == null) {
				continue;
			}
			List<String> hubParts = new ArrayList<>();
			for (InstalledDisk entry : hub.diskEntries()) {
				UUID diskId = entry.disk().get(ModComponents.DISK_ID);
				hubParts.add(entry.slot() + ":" + diskId);
			}
			String hubDisks = hubParts.isEmpty() ? "empty" : String.join(",", hubParts);
			parts.add(hubId + "[" + hubDisks + "]");
		}
		return parts.isEmpty()
			? Component.translatable("commands.dekubs_storage.networks.no_disks")
			: Component.literal(String.join(", ", parts));
	}

	private static Component uuidComponent(UUID id) {
		String value = id.toString();
		return Component.literal(value).withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(value)));
	}
}
