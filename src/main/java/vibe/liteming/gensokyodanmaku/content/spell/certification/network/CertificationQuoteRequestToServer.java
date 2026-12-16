package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record CertificationQuoteRequestToServer(String spellId, long requestId) implements SerialPacketBase<CertificationQuoteRequestToServer> {
	@Override
	public void handle(Player player) {
		if (player instanceof ServerPlayer sp) {
			CertificationQuoteRequestHandler.accept(sp, spellId, requestId);
		}
	}
}
