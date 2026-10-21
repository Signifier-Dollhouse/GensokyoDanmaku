package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.content.virtual.ClientDanmakuCache;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.player.Player;

/** Bounded clear batch; every entry preserves the kill/discard disposition. */
public record BatchEraseDanmakuToClient(int[] ids, boolean kill)
		implements SerialPacketBase<BatchEraseDanmakuToClient> {
	@Override
	public void handle(Player player) {
		var cache = ClientDanmakuCache.get(player.level());
		((DanmakuErasureAccess) cache).gensokyoDanmaku$eraseBatch(ids, kill);
	}
}
