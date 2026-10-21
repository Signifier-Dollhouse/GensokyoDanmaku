package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.client.render.SpellCardTextureCache;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.player.Player;

public record CertifiedSpellSnapshotToClient(String definitionHash, byte[] pngBytes) implements SerialPacketBase<CertifiedSpellSnapshotToClient> {
	@Override
	public void handle(Player player) {
		if (pngBytes != null && pngBytes.length > 0 && definitionHash != null) {
			SpellCardTextureCache.onSnapshotReceived(definitionHash, pngBytes);
		}
	}
}
