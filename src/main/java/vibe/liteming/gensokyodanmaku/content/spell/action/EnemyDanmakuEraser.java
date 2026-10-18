package vibe.liteming.gensokyodanmaku.content.spell.action;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntimeHost;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class EnemyDanmakuEraser {

	private EnemyDanmakuEraser() {
	}

	static int erase(CardHolder holder, Vec3 center, double radius, boolean sessionsOnly) {
		var unwrapped = unwrap(holder);
		var self = unwrapped.self();
		if (!(self.level() instanceof ServerLevel sl)) return 0;
		double range = Math.max(0, radius);
		Entity owner = ownerOf(unwrapped);
		Player ownerPlayer = owner instanceof Player player ? player : null;
		int erased = 0;
		if (ownerPlayer != null) {
			erased += GrazeCapability.HOLDER.get(ownerPlayer).eraseEnemyDanmakuInRadius(center, range, sessionsOnly);
		}
		if (!sessionsOnly) {
			erased += eraseEntityDanmaku(sl, owner, center, range);
		}
		return erased;
	}

	private static CardHolder unwrap(CardHolder holder) {
		if (holder instanceof TrailCardHolder trail) {
			return unwrap(trail.delegate());
		}
		return holder;
	}

	private static Entity ownerOf(CardHolder holder) {
		if (holder instanceof SpellRuntimeHost host) {
			LivingEntity owner = host.owner();
			if (owner != null) return owner;
		}
		return holder.self();
	}

	private static int eraseEntityDanmaku(ServerLevel sl, Entity owner, Vec3 center, double radius) {
		double radiusSq = radius * radius;
		int erased = 0;
		for (var projectile : sl.getEntitiesOfClass(SimplifiedProjectile.class, area(center, radius))) {
			if (!(projectile instanceof IDanmakuEntity)) continue;
			Entity projectileOwner = projectile.getOwner();
			if (projectileOwner == owner || projectileOwner != null && projectileOwner.isAlliedTo(owner)) continue;
			if (radius > 0 && projectile.position().distanceToSqr(center) > radiusSq) continue;
			projectile.markErased(true);
			erased++;
		}
		return erased;
	}

	private static AABB area(Vec3 center, double radius) {
		return new AABB(center, center).inflate(Math.max(0.1, radius));
	}
}
