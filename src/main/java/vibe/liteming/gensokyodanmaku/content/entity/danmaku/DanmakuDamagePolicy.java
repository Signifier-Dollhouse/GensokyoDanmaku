package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.api.IYoukaiEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;

/** Vanilla damage types already bypass cooldown; this is the GD danmaku-only guard. */
public final class DanmakuDamagePolicy {
	private DanmakuDamagePolicy() {}

	public static void hurt(IDanmakuEntity danmaku, LivingEntity target) {
		boolean protectedTarget = target instanceof Player || target instanceof IYoukaiEntity;
		if ((protectedTarget || YHModConfig.COMMON.invulFrameForDanmaku.get())
				&& target.hurtTime > 0 && target.getLastDamageSource() != null
				&& target.getLastDamageSource().getDirectEntity() instanceof IDanmakuEntity) return;
		var source = danmaku.source();
		if (danmaku.self().getOwner() instanceof IYoukaiEntity youkai) {
			youkai.danmakuHitTarget(danmaku, source, target);
		} else {
			target.hurt(source, danmaku.damage(target));
		}
	}
}
