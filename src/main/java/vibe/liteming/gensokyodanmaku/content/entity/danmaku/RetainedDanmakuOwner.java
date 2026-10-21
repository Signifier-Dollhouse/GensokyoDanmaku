package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;

/** YH's explicit DRAIN opt-in, scoped to GD projectiles instead of changing the API jar. */
public interface RetainedDanmakuOwner {

	void retainOwnerAfterRemoval();

	static void retain(SimplifiedProjectile projectile) {
		if (projectile instanceof RetainedDanmakuOwner retained) retained.retainOwnerAfterRemoval();
	}
}
