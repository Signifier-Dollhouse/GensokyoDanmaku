package vibe.liteming.gensokyodanmaku.client.render;

import dev.xkmc.danmakuapi.content.virtual.ClientDanmakuCache;
import net.minecraft.world.entity.player.Player;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.LaserProjectionAccess;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.LaserProjectionToClient;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity;

public final class LaserProjectionClient {
	private LaserProjectionClient() {}

	public static void apply(Player player, LaserProjectionToClient packet) {
		var cache = (LaserProjectionAccess) ClientDanmakuCache.get(player.level());
		for (int i = 0; i < Math.min(packet.ids().length, packet.wallDistances().length); i++) {
			int id = packet.ids()[i];
			double distance = packet.wallDistances()[i];
			cache.gensokyoDanmaku$applyLaserProjection(id, distance);
			if (player.level().getEntity(id) instanceof RuntimeDanmakuLaserEntity laser) {
				laser.applyWallProjection(distance);
			}
		}
	}
}
