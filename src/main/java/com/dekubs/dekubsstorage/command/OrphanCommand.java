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
import java.util.Locale;
import java.util.Map;
import java.util.SortedMap;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

public final class OrphanCommand {
	private static final String INDENT = "  ";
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
		int count = store.getUninstalledRecords().size();
		for (Component line : orphanListLines(store)) {
			source.sendSuccess(() -> line, false);
		}
		return count == 0 ? Command.SINGLE_SUCCESS : count;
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
		int count = store.getNetworks().size();
		for (Component line : networkListLines(store)) {
			source.sendSuccess(() -> line, false);
		}
		return count == 0 ? Command.SINGLE_SUCCESS : count;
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

	static List<Component> orphanListLines(DiskStore store) {
		SortedMap<UUID, DiskRecord> records = store.getUninstalledRecords();
		if (records.isEmpty()) {
			return List.of(Component.translatable("commands.dekubs_storage.orphans.empty").withStyle(ChatFormatting.GRAY));
		}
		List<Component> lines = new ArrayList<>(records.size() + 1);
		lines.add(Component.translatable(
			"commands.dekubs_storage.orphans.header",
			numberValue(records.size())
		).withStyle(ChatFormatting.GOLD));
		for (Map.Entry<UUID, DiskRecord> entry : records.entrySet()) {
			Component details = Component.translatable(
				"commands.dekubs_storage.orphans.entry",
				numberValue(entry.getValue().storedCount()),
				numberValue(entry.getValue().capacity())
			).withStyle(ChatFormatting.GRAY);
			lines.add(Component.empty()
				.append(uuidComponent(entry.getKey()))
				.append(" ")
				.append(details));
		}
		return List.copyOf(lines);
	}

	static List<Component> networkListLines(DiskStore store) {
		SortedMap<UUID, NetworkRecord> networks = store.getNetworks();
		if (networks.isEmpty()) {
			return List.of(Component.translatable("commands.dekubs_storage.networks.empty").withStyle(ChatFormatting.GRAY));
		}
		List<Component> lines = new ArrayList<>();
		lines.add(Component.translatable(
			"commands.dekubs_storage.networks.header",
			numberValue(networks.size())
		).withStyle(ChatFormatting.GOLD));
		for (Map.Entry<UUID, NetworkRecord> entry : networks.entrySet()) {
			NetworkRecord network = entry.getValue();
			lines.add(networkNameLine(network));
			lines.add(networkSummaryLine(store, entry.getKey(), network));
			for (UUID hubId : store.boundHubIds(entry.getKey())) {
				HubRecord hub = store.getHub(hubId);
				if (hub != null) {
					lines.add(hubLine(hubId, hub));
				}
			}
		}
		return List.copyOf(lines);
	}

	private static Component networkNameLine(NetworkRecord network) {
		int color = network.color().textRgb();
		MutableComponent swatch = Component.literal("\u25A0").withColor(color);
		MutableComponent name = network.displayName().copy().withColor(color);
		return Component.empty().append(swatch).append(" ").append(name);
	}

	private static Component networkSummaryLine(DiskStore store, UUID networkId, NetworkRecord network) {
		Component owner = network.owner() == null
			? Component.translatable("commands.dekubs_storage.networks.no_owner").withStyle(ChatFormatting.GRAY)
			: uuidComponent(network.owner());
		return Component.literal(INDENT).append(Component.translatable(
			"commands.dekubs_storage.networks.summary",
			uuidComponent(networkId),
			owner,
			numberValue(store.boundHubCount(networkId)),
			numberValue(store.installedDiskCount(networkId))
		).withStyle(ChatFormatting.GRAY));
	}

	private static Component hubLine(UUID hubId, HubRecord hub) {
		return Component.literal(INDENT).append(Component.translatable(
			"commands.dekubs_storage.networks.hub",
			uuidComponent(hubId),
			diskList(hub)
		).withStyle(ChatFormatting.GRAY));
	}

	private static Component diskList(HubRecord hub) {
		List<Component> disks = new ArrayList<>();
		for (InstalledDisk entry : hub.diskEntries()) {
			UUID diskId = entry.disk().get(ModComponents.DISK_ID);
			if (diskId == null) {
				continue;
			}
			disks.add(Component.translatable(
				"commands.dekubs_storage.networks.disk",
				value(Integer.toString(entry.slot())),
				uuidComponent(diskId)
			).withStyle(ChatFormatting.GRAY));
		}
		if (disks.isEmpty()) {
			return Component.translatable("commands.dekubs_storage.networks.hub.no_disks").withStyle(ChatFormatting.GRAY);
		}
		MutableComponent joined = Component.empty();
		for (int index = 0; index < disks.size(); index++) {
			if (index > 0) {
				joined.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
			}
			joined.append(disks.get(index));
		}
		return joined;
	}

	private static Component numberValue(int value) {
		return Component.literal(String.format(Locale.ROOT, "%,d", value)).withStyle(ChatFormatting.WHITE);
	}

	private static Component value(String value) {
		return Component.literal(value).withStyle(ChatFormatting.WHITE);
	}

	private static Component uuidComponent(UUID id) {
		String value = id.toString();
		Component tooltip = Component.translatable("commands.dekubs_storage.copy_uuid").withStyle(ChatFormatting.GRAY);
		return Component.literal(value).withStyle(style -> style
			.withColor(ChatFormatting.WHITE)
			.withClickEvent(new ClickEvent.CopyToClipboard(value))
			.withHoverEvent(new HoverEvent.ShowText(tooltip)));
	}
}
