package vibe.liteming.gensokyodanmaku.client.render;

import dev.xkmc.danmakuapi.content.virtual.ClientDanmakuCache;
import net.minecraft.world.entity.player.Player;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuMotionAccess;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuMotionToClient;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity;

public final class DanmakuMotionClient {
	private DanmakuMotionClient() {}
	public static void apply(Player player, DanmakuMotionToClient packet) {
		var cache = (DanmakuMotionAccess) ClientDanmakuCache.get(player.level());
		for (var reset : packet.resets()) {
			cache.gensokyoDanmaku$resetMotion(reset);
			if (player.level().getEntity(reset.id()) instanceof RuntimeDanmakuBulletEntity bullet)
				bullet.applyMotionReset(reset);
		}
	}
}
