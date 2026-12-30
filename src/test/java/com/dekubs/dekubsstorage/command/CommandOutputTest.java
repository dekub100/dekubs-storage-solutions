package com.dekubs.dekubsstorage.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.dekubs.dekubsstorage.TestSetup;
import com.dekubs.dekubsstorage.registry.ModComponents;
import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.DiskTiers;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CommandOutputTest {
	@BeforeAll
	static void beforeAll() {
		TestSetup.bootstrap();
	}

	private static ItemStack disk(String tierId) {
		return new ItemStack(DiskTiers.byId(tierId).item());
	}

	private static void collect(Component component, List<Component> out) {
		out.add(component);
		if (component.getContents() instanceof TranslatableContents translatable) {
			for (Object arg : translatable.getArgs()) {
				if (arg instanceof Component nested) {
					collect(nested, out);
				}
			}
		}
		for (Component sibling : component.getSiblings()) {
			collect(sibling, out);
		}
	}

	private static List<Component> flatten(Component component) {
		List<Component> out = new ArrayList<>();
		collect(component, out);
		return out;
	}

	private static Component findText(Component root, String text) {
		for (Component component : flatten(root)) {
			if (component.getContents() instanceof PlainTextContents plain && plain.text().equals(text)) {
				return component;
			}
		}
		throw new AssertionError("Missing text " + text + " in " + root);
	}

	private static Component findTranslation(Component root, String key) {
		for (Component component : flatten(root)) {
			if (component.getContents() instanceof TranslatableContents translatable && translatable.getKey().equals(key)) {
				return component;
			}
		}
		throw new AssertionError("Missing translation " + key + " in " + root);
	}

	private static TranslatableContents contents(Component component) {
		return assertInstanceOf(TranslatableContents.class, component.getContents());
	}

	private static void assertCopyableUuid(Component component, UUID expected) {
		assertEquals(expected.toString(), component.getString());
		assertInstanceOf(ClickEvent.CopyToClipboard.class, component.getStyle().getClickEvent());
		ClickEvent.CopyToClipboard click = (ClickEvent.CopyToClipboard) component.getStyle().getClickEvent();
		assertEquals(expected.toString(), click.value());
		HoverEvent hover = component.getStyle().getHoverEvent();
		HoverEvent.ShowText showText = assertInstanceOf(HoverEvent.ShowText.class, hover);
		assertEquals(
			"commands.dekubs_storage.copy_uuid",
			contents(showText.value()).getKey()
		);
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.WHITE), component.getStyle().getColor());
	}

	@Test
	void networkListRendersColorSummaryAndPerHubDisks() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID networkId = store.createNetwork(owner).id();
		store.renameNetwork(networkId, "Base");
		store.setNetworkColor(networkId, NetworkColor.CYAN);

		UUID firstHub = UUID.randomUUID();
		store.ensureHub(firstHub);
		store.bindHub(firstHub, networkId);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(firstHub, 0, disk("disk_tier_1")));
		UUID firstDisk = store.getHub(firstHub).diskEntries().getFirst().disk().get(ModComponents.DISK_ID);
		assertNotNull(firstDisk);

		UUID secondHub = UUID.randomUUID();
		store.ensureHub(secondHub);
		store.bindHub(secondHub, networkId);

		List<Component> lines = OrphanCommand.networkListLines(store);
		assertEquals(5, lines.size());

		Component header = lines.get(0);
		assertEquals("commands.dekubs_storage.networks.header", contents(header).getKey());
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GOLD), header.getStyle().getColor());
		assertEquals("1", ((Component) contents(header).getArgs()[0]).getString());

		Component nameLine = lines.get(1);
		TextColor expectedColor = TextColor.fromRgb(NetworkColor.CYAN.textRgb());
		assertEquals(expectedColor, findText(nameLine, "\u25A0").getStyle().getColor());
		assertEquals(expectedColor, findText(nameLine, "Base").getStyle().getColor());

		Component summary = findTranslation(lines.get(2), "commands.dekubs_storage.networks.summary");
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GRAY), summary.getStyle().getColor());
		Object[] summaryArgs = contents(summary).getArgs();
		assertEquals(4, summaryArgs.length);
		assertCopyableUuid((Component) summaryArgs[0], networkId);
		assertCopyableUuid((Component) summaryArgs[1], owner);
		assertEquals("2", ((Component) summaryArgs[2]).getString());
		assertEquals("1", ((Component) summaryArgs[3]).getString());
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.WHITE), ((Component) summaryArgs[2]).getStyle().getColor());

		Component firstHubLine = findHubLine(lines, firstHub);
		Object[] hubArgs = contents(findTranslation(firstHubLine, "commands.dekubs_storage.networks.hub")).getArgs();
		assertCopyableUuid((Component) hubArgs[0], firstHub);
		Component diskTranslation = findTranslation((Component) hubArgs[1], "commands.dekubs_storage.networks.disk");
		Object[] diskArgs = contents(diskTranslation).getArgs();
		assertEquals("0", ((Component) diskArgs[0]).getString());
		assertCopyableUuid((Component) diskArgs[1], firstDisk);

		Component secondHubLine = findHubLine(lines, secondHub);
		Object[] secondHubArgs = contents(findTranslation(secondHubLine, "commands.dekubs_storage.networks.hub")).getArgs();
		assertCopyableUuid((Component) secondHubArgs[0], secondHub);
		assertEquals(
			"commands.dekubs_storage.networks.hub.no_disks",
			contents(findTranslation((Component) secondHubArgs[1], "commands.dekubs_storage.networks.hub.no_disks")).getKey()
		);
	}

	private static Component findHubLine(List<Component> lines, UUID hubId) {
		String hubText = hubId.toString();
		for (Component line : lines) {
			boolean matches = flatten(line).stream().anyMatch(component ->
				component.getContents() instanceof PlainTextContents plain && plain.text().equals(hubText));
			if (matches) {
				return line;
			}
		}
		throw new AssertionError("Missing hub line for " + hubId);
	}

	@Test
	void networkListHandlesEmptyStoreAndOwnerlessNetworks() {
		DiskStore empty = new DiskStore();
		List<Component> emptyLines = OrphanCommand.networkListLines(empty);
		assertEquals(1, emptyLines.size());
		assertEquals("commands.dekubs_storage.networks.empty", contents(emptyLines.get(0)).getKey());
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GRAY), emptyLines.get(0).getStyle().getColor());

		UUID networkId = UUID.randomUUID();
		JsonObject network = new JsonObject();
		network.add("id", UUIDUtil.CODEC.encodeStart(JsonOps.INSTANCE, networkId).getOrThrow());
		network.addProperty("name", "Orphaned");
		network.addProperty("color", "red");
		JsonArray networks = new JsonArray();
		networks.add(network);
		JsonObject root = new JsonObject();
		root.add("networks", networks);
		DiskStore store = DiskStore.CODEC.parse(JsonOps.INSTANCE, root).getOrThrow();

		List<Component> lines = OrphanCommand.networkListLines(store);
		assertEquals(3, lines.size());
		assertEquals(
			TextColor.fromRgb(NetworkColor.RED.textRgb()),
			findText(lines.get(1), "Orphaned").getStyle().getColor()
		);
		Component summary = findTranslation(lines.get(2), "commands.dekubs_storage.networks.summary");
		Object[] args = contents(summary).getArgs();
		assertCopyableUuid((Component) args[0], networkId);
		Component noOwner = (Component) args[1];
		assertEquals("commands.dekubs_storage.networks.no_owner", contents(noOwner).getKey());
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GRAY), noOwner.getStyle().getColor());
		assertEquals("0", ((Component) args[2]).getString());
		assertEquals("0", ((Component) args[3]).getString());
	}

	@Test
	void orphanListShowsCountFormattingAndCopyableUuid() {
		DiskStore store = new DiskStore();
		UUID owner = UUID.randomUUID();
		UUID networkId = store.createNetwork(owner).id();
		UUID hubId = UUID.randomUUID();
		store.ensureHub(hubId);
		store.bindHub(hubId, networkId);
		assertEquals(DiskStore.InstallResult.SUCCESS, store.installDisk(hubId, 0, disk("disk_tier_1")));
		assertEquals(5, store.deposit(networkId, new ItemStack(Items.STONE), 5));
		ItemStack removed = store.removeDisk(hubId, 0);
		assertNotNull(removed);
		UUID diskId = removed.get(ModComponents.DISK_ID);
		assertNotNull(diskId);

		List<Component> lines = OrphanCommand.orphanListLines(store);
		assertEquals(2, lines.size());
		Component header = lines.get(0);
		assertEquals("commands.dekubs_storage.orphans.header", contents(header).getKey());
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GOLD), header.getStyle().getColor());
		assertEquals("1", ((Component) contents(header).getArgs()[0]).getString());

		Component entry = lines.get(1);
		assertCopyableUuid(findText(entry, diskId.toString()), diskId);
		Component details = findTranslation(entry, "commands.dekubs_storage.orphans.entry");
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GRAY), details.getStyle().getColor());
		Object[] args = contents(details).getArgs();
		assertEquals("5", ((Component) args[0]).getString());
		assertEquals("1,000", ((Component) args[1]).getString());
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.WHITE), ((Component) args[0]).getStyle().getColor());

		DiskStore empty = new DiskStore();
		List<Component> emptyLines = OrphanCommand.orphanListLines(empty);
		assertEquals(1, emptyLines.size());
		assertEquals("commands.dekubs_storage.orphans.empty", contents(emptyLines.get(0)).getKey());
		assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GRAY), emptyLines.get(0).getStyle().getColor());
	}
}
