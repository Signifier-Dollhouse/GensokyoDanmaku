package dev.xkmc.gensokyodanmaku.content.spell.client;

import dev.xkmc.l2serial.network.SerialPacketBase;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.util.List;

public record ActiveSpellHudToClient(List<ActiveSpellHudToClient.Entry> entries) implements SerialPacketBase<ActiveSpellHudToClient> {

	public record Entry(
			int hostId,
			String spellId,
			String displayName,
			boolean hostile,
			boolean own,
			String titleId,
			CompoundTag presentation
	) {
		public Entry(int hostId, String spellId, String displayName, boolean hostile, boolean own) {
			this(hostId, spellId, displayName, hostile, own, "", new CompoundTag());
		}
	}

	@Override
	public void handle(Player player) {
		ActiveSpellHudOverlay.update(this);
	}
}
