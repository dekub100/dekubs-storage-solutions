package com.dekubs.dekubsstorage.command;

import com.dekubs.dekubsstorage.storage.DiskRecord;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.mojang.brigadier.Command;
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

	private static Component uuidComponent(UUID diskId) {
		String value = diskId.toString();
		return Component.literal(value).withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(value)));
	}
}
