package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.player.Player;

/** A rejected request must end the wait without reviving a previous quote. */
public record CertificationQuoteErrorToClient(String spellId, long requestId, String reasonKey)
		implements SerialPacketBase<CertificationQuoteErrorToClient> {
	@Override
	public void handle(Player player) {
		CertificationClientHandler.rejectQuote(spellId, requestId, reasonKey);
	}
}
