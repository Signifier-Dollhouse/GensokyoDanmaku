package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

import java.util.ArrayList;
import java.util.List;

/** Batch only changed wall projections, addressed to the same chunk viewers as spawns. */
public record LaserProjectionToClient(int[] ids, double[] wallDistances)
		implements SerialPacketBase<LaserProjectionToClient> {
	public static void send(LivingEntity host, List<? extends SimplifiedProjectile> projectiles) {
		if (!(host.level() instanceof ServerLevel level)) return;
		boolean dirty = false;
		for (var projectile : projectiles) {
			if (projectile instanceof RuntimeDanmakuLaserEntity laser && laser.isProjectionDirty()) {
				dirty = true;
				break;
			}
		}
		if (!dirty) return;
		var viewers = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(host.blockPosition()), false);
		// Keep dirty projection state until a tracking client can receive it.
		if (viewers.isEmpty()) return;
		var changed = new ArrayList<RuntimeDanmakuLaserEntity>();
		for (var projectile : projectiles) {
			if (projectile instanceof RuntimeDanmakuLaserEntity laser && laser.consumeProjectionDirty()
					&& laser.isValid()) changed.add(laser);
		}
		if (changed.isEmpty()) return;
		for (int start = 0; start < changed.size(); start += DanmakuNetwork.MAX_PER_PACKET) {
			int size = Math.min(DanmakuNetwork.MAX_PER_PACKET, changed.size() - start);
			int[] ids = new int[size];
			double[] distances = new double[size];
			for (int i = 0; i < size; i++) {
				ids[i] = changed.get(start + i).getId();
				distances[i] = changed.get(start + i).wallDistance();
			}
			var packet = new LaserProjectionToClient(ids, distances);
			for (var player : viewers) GensokyoDanmaku.HANDLER.toClientPlayer(packet, player);
		}
	}

	@Override
	public void handle(Player player) {
		vibe.liteming.gensokyodanmaku.client.render.LaserProjectionClient.apply(player, this);
	}
}
