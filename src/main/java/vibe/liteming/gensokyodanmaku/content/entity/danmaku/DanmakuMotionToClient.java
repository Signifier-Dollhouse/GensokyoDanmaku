package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.l2serial.network.SerialPacketBase;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

import java.util.ArrayList;
import java.util.List;

/** Authoritative trajectory changes only; ordinary flight stays client-simulated. */
public record DanmakuMotionToClient(Reset[] resets) implements SerialPacketBase<DanmakuMotionToClient> {
	@SerialClass
	public record Reset(int id, Vec3 position, Vec3 velocity, int bounces, int age, int lifetime, int kind) {}

	public static void send(LivingEntity host, List<? extends SimplifiedProjectile> projectiles) {
		if (!(host.level() instanceof ServerLevel level)) return;
		boolean hasReset = false;
		for (var projectile : projectiles) {
			if (projectile instanceof RuntimeDanmakuBulletEntity bullet && bullet.hasPendingMotionReset()) {
				hasReset = true;
				break;
			}
		}
		if (!hasReset) return;
		var viewers = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(host.blockPosition()), false);
		// Do not consume authoritative resets until there is a client to receive them.
		// A player can enter tracking range after the reset was produced.
		if (viewers.isEmpty()) return;
		var changed = new ArrayList<Reset>();
		for (var projectile : projectiles) {
			if (projectile instanceof RuntimeDanmakuBulletEntity bullet) {
				var reset = bullet.takeMotionReset();
				if (reset != null && bullet.isValid()) changed.add(reset);
			}
		}
		if (changed.isEmpty()) return;
		for (int start = 0; start < changed.size(); start += DanmakuNetwork.MAX_PER_PACKET) {
			var packet = new DanmakuMotionToClient(changed.subList(start,
					Math.min(start + DanmakuNetwork.MAX_PER_PACKET, changed.size())).toArray(Reset[]::new));
			for (var player : viewers) GensokyoDanmaku.HANDLER.toClientPlayer(packet, player);
		}
	}

	@Override public void handle(Player player) {
		vibe.liteming.gensokyodanmaku.client.render.DanmakuMotionClient.apply(player, this);
	}
}
