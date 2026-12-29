package com.dekubs.dekubsstorage.compat.overlay;

import com.dekubs.dekubsstorage.storage.DiskStore;
import com.dekubs.dekubsstorage.storage.HubRecord;
import com.dekubs.dekubsstorage.storage.NetworkColor;
import com.dekubs.dekubsstorage.storage.NetworkRecord;
import com.dekubs.dekubsstorage.storage.NetworkSummary;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public record NetworkOverlayData(boolean connected, @Nullable String name, NetworkColor color, long stored, long capacity) {
	public static final String KEY_CONNECTED = "dekubs_storage:connected";
	public static final String KEY_NAME = "dekubs_storage:name";
	public static final String KEY_COLOR = "dekubs_storage:color";
	public static final String KEY_STORED = "dekubs_storage:stored";
	public static final String KEY_CAPACITY = "dekubs_storage:capacity";

	public NetworkOverlayData {
		color = color == null ? NetworkColor.DEFAULT : color;
		stored = Math.max(0L, stored);
		capacity = Math.max(0L, capacity);
	}

	public static NetworkOverlayData unconnected() {
		return new NetworkOverlayData(false, null, NetworkColor.DEFAULT, 0L, 0L);
	}

	public static NetworkOverlayData fromHub(DiskStore store, @Nullable UUID hubId) {
		HubRecord hub = store.getHub(hubId);
		if (hub == null) {
			return unconnected();
		}
		NetworkRecord network = store.getNetwork(hub.boundNetwork());
		if (network == null) {
			return unconnected();
		}
		NetworkSummary summary = store.summary(network.id());
		return new NetworkOverlayData(true, network.name(), network.color(), summary.stored(), summary.capacity());
	}

	public static NetworkOverlayData fromAccessPoint(DiskStore store, @Nullable UUID networkId) {
		NetworkRecord network = store.getNetwork(networkId);
		if (network == null) {
			return unconnected();
		}
		return new NetworkOverlayData(true, network.name(), network.color(), 0L, 0L);
	}

	public void write(CompoundTag tag) {
		tag.putBoolean(KEY_CONNECTED, this.connected);
		if (!this.connected) {
			tag.remove(KEY_NAME);
			tag.remove(KEY_STORED);
			tag.remove(KEY_CAPACITY);
			return;
		}
		if (this.name != null && !this.name.isEmpty()) {
			tag.putString(KEY_NAME, this.name);
		} else {
			tag.remove(KEY_NAME);
		}
		tag.putInt(KEY_COLOR, this.color.id());
		tag.putLong(KEY_STORED, this.stored);
		tag.putLong(KEY_CAPACITY, this.capacity);
	}

	public static @Nullable NetworkOverlayData read(CompoundTag tag) {
		if (tag == null || !tag.contains(KEY_CONNECTED)) {
			return null;
		}
		if (!tag.getBooleanOr(KEY_CONNECTED, false)) {
			return unconnected();
		}
		String name = tag.contains(KEY_NAME) ? tag.getStringOr(KEY_NAME, "") : "";
		NetworkColor color = NetworkColor.fromId(tag.getIntOr(KEY_COLOR, NetworkColor.DEFAULT.id()));
		long stored = Math.max(0L, tag.getLongOr(KEY_STORED, 0L));
		long capacity = Math.max(0L, tag.getLongOr(KEY_CAPACITY, 0L));
		return new NetworkOverlayData(true, name.isEmpty() ? null : name, color, stored, capacity);
	}

	public Component displayName() {
		if (this.name != null && !this.name.isEmpty()) {
			return Component.literal(this.name);
		}
		return Component.translatable(NetworkRecord.DEFAULT_NAME_TRANSLATION_KEY);
	}

	public Component swatch() {
		return Component.literal("\u25A0").withColor(this.color.rgb());
	}

	public Component identityLine() {
		return Component.empty().append(this.swatch()).append(" ").append(this.displayName());
	}

	public Component capacityLine() {
		return Component.translatable(
			"gui.dekubs_storage.capacity",
			formatLong(this.stored),
			formatLong(this.capacity)
		);
	}

	public static Component unconnectedLine() {
		return Component.translatable("gui.dekubs_storage.not_connected");
	}

	public static String formatLong(long value) {
		return String.format(Locale.ROOT, "%,d", value);
	}
}
