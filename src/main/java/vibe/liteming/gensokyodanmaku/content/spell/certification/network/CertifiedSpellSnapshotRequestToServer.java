package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellStorage;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record CertifiedSpellSnapshotRequestToServer(String definitionHash) implements SerialPacketBase<CertifiedSpellSnapshotRequestToServer> {
	@Override
	public void handle(Player player) {
		if (definitionHash == null || !definitionHash.matches("[0-9a-fA-F]{64}")) return;
		if (player instanceof ServerPlayer sp && sp.getServer() != null) {
			byte[] bytes = CertifiedSpellStorage.loadSnapshot(sp.getServer(), definitionHash);
			if (bytes != null && bytes.length > 0) {
				GensokyoDanmaku.HANDLER.toClientPlayer(new CertifiedSpellSnapshotToClient(definitionHash, bytes), sp);
			}
		}
	}
}
