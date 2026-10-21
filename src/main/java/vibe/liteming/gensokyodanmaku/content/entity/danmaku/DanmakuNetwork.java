package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.content.virtual.DanmakuToClientPacket;
import dev.xkmc.danmakuapi.init.DanmakuAPI;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;

import java.util.List;

/** Restores YH's bounded spawn batches without changing the API packet format. */
public final class DanmakuNetwork {
	// Original YH transport bound, not a gameplay projectile limit.
	public static final int MAX_PER_PACKET = 2000;

	private DanmakuNetwork() {}

	public static void send(LivingEntity host, List<SimplifiedProjectile> projectiles) {
		if (projectiles.isEmpty() || !(host.level() instanceof ServerLevel level)) return;
		var viewers = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(host.blockPosition()), false);
		if (viewers.isEmpty()) return;
		// Resolve friendliness once per viewer, and serialize spawn state once per batch.
		boolean[] friendly = new boolean[viewers.size()];
		for (int i = 0; i < viewers.size(); i++) friendly[i] = !IDanmakuEntity.canHurt(host, viewers.get(i));
		for (int start = 0; start < projectiles.size(); start += MAX_PER_PACKET) {
			int end = Math.min(start + MAX_PER_PACKET, projectiles.size());
			var packet = DanmakuToClientPacket.of(host.registryAccess(), projectiles.subList(start, end), false);
			var friendlyPacket = new DanmakuToClientPacket(packet.entities(), packet.data(), true);
			for (int i = 0; i < viewers.size(); i++) {
				DanmakuAPI.HANDLER.toClientPlayer(friendly[i] ? friendlyPacket : packet, viewers.get(i));
			}
		}
	}
}
