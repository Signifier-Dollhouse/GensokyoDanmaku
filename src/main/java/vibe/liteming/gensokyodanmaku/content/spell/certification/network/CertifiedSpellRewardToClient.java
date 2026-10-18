package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record CertifiedSpellRewardToClient(String definitionHash, String spellName) implements SerialPacketBase<CertifiedSpellRewardToClient> {
	public static void send(ServerPlayer player, String definitionHash, String spellName) {
		GensokyoDanmaku.HANDLER.toClientPlayer(new CertifiedSpellRewardToClient(definitionHash, spellName), player);
	}

	@Override
	public void handle(Player player) {
		CertificationClientHandler.acceptReward(definitionHash, spellName);
	}
}
