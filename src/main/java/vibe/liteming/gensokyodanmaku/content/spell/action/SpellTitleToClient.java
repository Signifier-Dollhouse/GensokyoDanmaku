package vibe.liteming.gensokyodanmaku.content.spell.action;

import dev.xkmc.l2serial.network.SerialPacketBase;
import vibe.liteming.gensokyodanmaku.content.spell.client.SpellTitleOverlay;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

public record SpellTitleToClient(
	String titleId,
	String name,
	String description,
	int duration,
	CompoundTag presentation
) implements SerialPacketBase<SpellTitleToClient> {

	@Override
	public void handle(Player player) {
		SpellTitleOverlay.show(titleId, name, description, duration, presentation);
	}
}
