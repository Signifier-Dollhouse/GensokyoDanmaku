package vibe.liteming.gensokyodanmaku.compat.stg;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.api.IYoukaiEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.entity.PartEntity;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;

/** Routes native Danmaku API hits from Youkai into GD's server-authoritative STG rules. */
public final class DanmakuApiStgBridge {

	private DanmakuApiStgBridge() {
	}

	public static boolean handleYoukaiHit(IDanmakuEntity danmaku, EntityHitResult hit) {
		if (danmaku.self().level().isClientSide) return false;
		Entity target = hit.getEntity();
		while (target instanceof PartEntity<?> part) target = part.getParent();
		if (!(target instanceof ServerPlayer player)
				|| !(danmaku.self().getOwner() instanceof LivingEntity attacker)
				|| !(attacker instanceof IYoukaiEntity youkai)
				|| attacker == player
				|| attacker.level() != player.level()) return false;

		GrazeCapability capability = GrazeCapability.HOLDER.get(player);
		if (capability.prepareDanmakuHitContext(attacker)) {
			capability.performDanmakuHit(attacker, danmaku.damage(player));
			youkai.onDanmakuHit(player, danmaku);
		}
		return true;
	}
}
