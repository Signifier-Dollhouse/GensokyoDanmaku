package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.fastprojectileapi.collision.EntityStorageCache;
import dev.xkmc.fastprojectileapi.collision.IEntityCache;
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

/** YH's plan/trim/collect inputs. Gameplay effects are resolved later on the game thread. */
final class BulletFlight {
	private Vec3 start, incoming, end;
	private ProjectileMovement movement;
	private BlockHitResult blockHit;
	private EntityHitResult entityHit;
	private final ArrayList<Player> grazed = new ArrayList<>();

	Vec3 start() { return start; }
	Vec3 incoming() { return incoming; }
	Vec3 end() { return end; }
	ProjectileMovement movement() { return movement; }
	BlockHitResult blockHit() { return blockHit; }
	EntityHitResult entityHit() { return entityHit; }
	ArrayList<Player> grazed() { return grazed; }

	void clearCollisionReferences() {
		blockHit = null;
		entityHit = null;
		grazed.clear();
	}

	void collect(RuntimeDanmakuBulletEntity projectile, ProjectileMovement movement) {
		clearCollisionReferences();
		Vec3 start = projectile.position();
		// YH's incomingMovementOr uses the current planned vector, before wall
		// clipping. The previous delta can point elsewhere for curved movers.
		Vec3 incoming = movement.vec();
		Vec3 end = start.add(incoming);
		Vec3 clipped = end;
		BlockHitResult block = null;
		EntityHitResult nearest = null;
		if (projectile.level() instanceof ServerLevel level) {
			if (projectile.checkBlockHit()) {
				var hit = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
						ClipContext.Fluid.NONE, projectile));
				if (hit.getType() != HitResult.Type.MISS) {
					block = hit;
					clipped = hit.getLocation();
					movement = new ProjectileMovement(clipped.subtract(start), movement.rot());
				}
			}
			float radius = projectile.getBbWidth() / 2f;
			float graze = projectile.grazeRange();
			var box = projectile.getBoundingBox().expandTowards(clipped.subtract(start)).inflate(1 + radius + graze);
			IEntityCache cache = projectile.getOwner() instanceof EntityCachingUser user
					? user.entityCache().get(level, user.self()) : EntityStorageCache.get(level);
			double distance = Double.MAX_VALUE;
			for (var entity : cache.foreach(box, projectile::canHitEntity)) {
				if (entity == projectile) continue;
				Vec3 hit = ProjectileHitHelper.checkHit(entity,
						projectile.alterHitBox(entity, radius, 0), start, clipped);
				if (hit != null) {
					double candidate = start.distanceToSqr(hit);
					if (candidate < distance) {
						distance = candidate;
						nearest = new EntityHitResult(entity, hit);
					}
				} else if (graze > 0 && entity instanceof Player player
						&& ProjectileHitHelper.checkHit(entity, projectile.alterHitBox(entity, radius, graze), start, clipped) != null) {
					grazed.add(player);
				}
			}
		}
		this.start = start;
		this.incoming = incoming;
		this.end = end;
		this.movement = movement;
		this.blockHit = block;
		this.entityHit = nearest;
	}
}
