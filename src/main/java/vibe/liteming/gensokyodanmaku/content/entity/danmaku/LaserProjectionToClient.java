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
		var changed = new ArrayList<RuntimeDanmakuLaserEntity>();
		for (var projectile : projectiles) {
			if (projectile instanceof RuntimeDanmakuLaserEntity laser && laser.consumeProjectionDirty()
					&& laser.isValid()) changed.add(laser);
		}
		if (changed.isEmpty()) return;
		int[] ids = new int[changed.size()];
		double[] distances = new double[changed.size()];
		for (int i = 0; i < changed.size(); i++) {
			ids[i] = changed.get(i).getId();
			distances[i] = changed.get(i).wallDistance();
		}
		var packet = new LaserProjectionToClient(ids, distances);
		for (var player : level.getChunkSource().chunkMap.getPlayers(new ChunkPos(host.blockPosition()), false)) {
			GensokyoDanmaku.HANDLER.toClientPlayer(packet, player);
		}
	}

	@Override
	public void handle(Player player) {
		vibe.liteming.gensokyodanmaku.client.render.LaserProjectionClient.apply(player, this);
	}
}
