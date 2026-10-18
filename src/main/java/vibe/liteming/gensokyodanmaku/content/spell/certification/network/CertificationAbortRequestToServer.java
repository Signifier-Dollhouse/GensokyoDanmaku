package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record CertificationAbortRequestToServer() implements SerialPacketBase<CertificationAbortRequestToServer> {
	@Override
	public void handle(Player player) {
		if (player instanceof ServerPlayer sp) {
			var trial = CertificationManager.INSTANCE.getActiveTrial(sp);
			if (trial != null) {
				trial.abort();
			}
		}
	}
}
