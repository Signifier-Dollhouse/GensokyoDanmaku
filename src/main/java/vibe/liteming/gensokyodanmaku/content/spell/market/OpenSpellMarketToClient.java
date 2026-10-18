package vibe.liteming.gensokyodanmaku.content.spell.market;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.player.Player;

public record OpenSpellMarketToClient() implements SerialPacketBase<OpenSpellMarketToClient> {

	@Override
	public void handle(Player player) {
		SpellMarketClientHandler.open();
	}
}
