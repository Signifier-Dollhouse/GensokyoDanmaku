package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.fastprojectileapi.collision.EntityStorageCache;
import dev.xkmc.fastprojectileapi.collision.IEntityCache;
import dev.xkmc.fastprojectileapi.collision.LaserHitHelper;
import dev.xkmc.fastprojectileapi.collision.ProjectileHitHelper;
import dev.xkmc.fastprojectileapi.entity.EntityCachingUser;
import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;
import java.util.ArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** YH laser plan/trim/collect state; wall hits clip the beam, never its moving anchor. */
final class LaserFlight {
	private Vec3 start, incoming, end;
	private final ArrayList<EntityHitResult> hits = new ArrayList<>();
	private final ArrayList<Player> grazed = new ArrayList<>();
	private LaserHitHelper.LaserHitResult hit;

	Vec3 start() { return start; }
	Vec3 incoming() { return incoming; }
	Vec3 end() { return end; }
	LaserHitHelper.LaserHitResult hit() { return hit; }
	ArrayList<Player> grazed() { return grazed; }

	void clearCollisionReferences() {
		hit = null;
		hits.clear();
		grazed.clear();
	}

	void collect(RuntimeDanmakuLaserEntity laser, ProjectileMovement movement) {
		clearCollisionReferences();
		start = laser.position();
		// Match YH incomingMovementOr: callbacks use this tick's planned step.
		incoming = movement.vec();
		end = start.add(incoming);
		Vec3 src = end.add(0, laser.getBbHeight() / 2.0, 0);
		Vec3 direction = Vec3.directionFromRotation((float) Math.toDegrees(movement.rot().x),
				(float) Math.toDegrees(movement.rot().y));
		Vec3 dst = src.add(direction.scale(laser.getLength()));
		BlockHitResult block = null;
		if (laser.level() instanceof ServerLevel level) {
			if (laser.checkBlockHit()) {
				var result = level.clip(new ClipContext(src, dst, ClipContext.Block.COLLIDER,
						ClipContext.Fluid.NONE, laser));
				if (result.getType() != HitResult.Type.MISS) {
					block = result;
					dst = result.getLocation();
				}
			}
			if (laser.checkEntityHit()) {
				float radius = laser.getEffectiveHitRadius();
				float graze = laser.grazeRange();
				var box = laser.getBoundingBox().move(end.subtract(start)).expandTowards(dst.subtract(src))
						.inflate(1 + radius + graze);
				IEntityCache cache = laser.getOwner() instanceof EntityCachingUser user
						? user.entityCache().get(level, user.self()) : EntityStorageCache.get(level);
				for (var entity : cache.foreach(box, laser::canHitEntity)) {
					if (entity == laser) continue;
					Vec3 contact = ProjectileHitHelper.checkHit(entity, laser.alterHitBox(entity, radius, 0), src, dst);
					if (contact != null) hits.add(new EntityHitResult(entity, contact));
					if (graze > 0 && entity instanceof Player player
							&& ProjectileHitHelper.checkHit(entity, laser.alterHitBox(entity, radius, graze), src, dst) != null)
						grazed.add(player);
				}
			}
		}
		hit = new LaserHitHelper.LaserHitResult(dst, block, hits);
	}
}
