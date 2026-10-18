package vibe.liteming.gensokyodanmaku.content.spell.client;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

public record ActiveSpellHudToClient(ArrayList<ActiveSpellHudToClient.Entry> entries) implements SerialPacketBase<ActiveSpellHudToClient> {

	public ActiveSpellHudToClient(List<ActiveSpellHudToClient.Entry> entries) {
		this(entries instanceof ArrayList<ActiveSpellHudToClient.Entry> al ? al : new ArrayList<>(entries));
	}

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
