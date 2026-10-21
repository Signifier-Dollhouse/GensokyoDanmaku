package vibe.liteming.gensokyodanmaku.content.spell.action;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuProxyEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;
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
			if (ownerPlayer == null) erased += eraseProxyDanmaku(sl, owner, center, range);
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

	private static int eraseProxyDanmaku(ServerLevel sl, Entity owner, Vec3 center, double radius) {
		Set<UUID> erasedHosts = new HashSet<>();
		int erased = 0;
		erased += eraseProxyDanmaku(sl, owner, center, radius, hostSearchArea(owner.position(), radius), erasedHosts);
		erased += eraseProxyDanmaku(sl, owner, center, radius, hostSearchArea(center, radius), erasedHosts);
		return erased;
	}

	private static int eraseProxyDanmaku(ServerLevel sl, Entity owner, Vec3 center, double radius,
										AABB hostArea, Set<UUID> erasedHosts) {
		int erased = 0;
		for (var proxy : sl.getEntitiesOfClass(DanmakuProxyEntity.class, hostArea)) {
			if (!erasedHosts.add(proxy.getUUID())) continue;
			LivingEntity proxyOwner = proxy.owner();
			if (proxyOwner == owner || proxyOwner != null && proxyOwner.isAlliedTo(owner)) continue;
			erased += proxy.eraseDanmakuInRadius(center, radius, owner instanceof Player player ? player : null);
		}
		for (var proxy : sl.getEntitiesOfClass(EntitySpellProxyEntity.class, hostArea)) {
			if (!erasedHosts.add(proxy.getUUID())) continue;
			LivingEntity proxyOwner = proxy.owner();
			if (proxyOwner == owner || proxyOwner != null && proxyOwner.isAlliedTo(owner)) continue;
			erased += proxy.eraseDanmakuInRadius(center, radius, owner instanceof Player player ? player : null);
		}
        for (var living : sl.getEntitiesOfClass(LivingEntity.class, hostArea)) {
            var driver = MobSpellManager.getDriver(living);
            if (driver == null || driver.targetEntity() != owner || living == owner || living.isAlliedTo(owner)
                    || !erasedHosts.add(living.getUUID())) continue;
            erased += driver.eraseDanmakuInRadius(center, radius, owner instanceof Player player ? player : null);
        }
        return erased;
    }

    private static AABB hostSearchArea(Vec3 center, double radius) {
        double range = Math.max(128, radius);
        return AABB.ofSize(center, range * 2, range * 2, range * 2);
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
