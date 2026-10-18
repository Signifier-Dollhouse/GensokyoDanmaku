package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationService;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record CertificationStartRequestToServer(String quoteId) implements SerialPacketBase<CertificationStartRequestToServer> {
	@Override
	public void handle(Player player) {
		if (player instanceof ServerPlayer sp) {
			var quote = CertificationManager.INSTANCE.getQuote(sp);
			if (quote != null && quote.quoteId().equals(quoteId)) {
				CertificationService.start(sp, quote);
			}
		}
	}
}
