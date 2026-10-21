package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.spell.action.DataDrivenTrailAction;
import vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.DanmakuEntityHelper;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.ProjectileCallbackContext;
import net.minecraft.world.phys.Vec3;

/** Shared server-side collision policy for data-driven danmaku entities. */
final class RuntimeDanmakuSupport {

	private RuntimeDanmakuSupport() {}

	static void hurtTarget(SimplifiedProjectile projectile, EntityHitResult hit) {
		if (projectile.level().isClientSide()) return;
		Entity owner = projectile.getOwner();
		Entity targetEntity = hit.getEntity();
		while (targetEntity instanceof net.neoforged.neoforge.entity.PartEntity<?> part) targetEntity = part.getParent();
		if (!(targetEntity instanceof LivingEntity target)) {
			if (projectile instanceof IDanmakuEntity dan) dan.hurtTarget(hit);
			return;
		}
		if (target instanceof ServerPlayer player && owner instanceof LivingEntity source
				&& source != player) {
			// A player hit is always resolved by the STG state machine. Falling back to
			// IDanmakuEntity.hurtTarget here bypasses life/bomb/power, invulnerability,
			// spell bars and combat-session setup when the context is not eligible.
			GrazeCapability cap = GrazeCapability.HOLDER.get(player);
			if (cap.prepareDanmakuHitContext(source)) {
				cap.performDanmakuHit(source,
						projectile instanceof IDanmakuEntity dan ? dan.damage(target) : 0,
						owner instanceof net.minecraft.world.entity.player.Player);
			}
			return;
		}
		if (owner instanceof ServerPlayer player) {
			// Establish the attacker's session on the first actual entity hit. The
			// collision filter uses the side-effect-free companion predicate below.
			GrazeCapability cap = GrazeCapability.HOLDER.get(player);
			if (!cap.shouldHurt(target)) return;
		}
		if (projectile instanceof IDanmakuEntity dan) DanmakuDamagePolicy.hurt(dan, target);
	}

	static SpellHitContext context(SimplifiedProjectile source, SpellHitContext.HitType type,
				Vec3 start, Vec3 position, Vec3 end, Vec3 normal, Vec3 velocity, Entity entity) {
		SpellHitContext context = new SpellHitContext(source, type, start, position, end,
				normal, velocity, entity);
		return context.withCallbackContext(ProjectileCallbackContext.fromHit(context,
				type == SpellHitContext.HitType.BLOCK
						? ProjectileCallbackContext.Kind.HIT_BLOCK
						: ProjectileCallbackContext.Kind.HIT_ENTITY, null));
	}

	static SpellHitContext.HitDisposition callback(SimplifiedProjectile source,
				SpellHitContext context, DataDrivenTrailAction action) {
		if (action != null && action.hasRuntimeContext()) action.executeEntityHit(context);
		return context.disposition();
	}

	static HitBehavior fallback(DanmakuEntityHelper.ProjectileData data, boolean block) {
		return block ? data.hitBehaviorBlock : data.hitBehaviorEntity;
	}

	static void runExpiry(SimplifiedProjectile source, SpellHitContext context,
				DanmakuEntityHelper.ProjectileData data) {
		DataDrivenTrailAction action = data == null ? null : data.onExpiry;
		if (action == null || !action.hasRuntimeContext()) return;
		var callback = context.callbackContext().orElseGet(() ->
				ProjectileCallbackContext.point(ProjectileCallbackContext.Kind.EXPIRY, source,
						context.hitPosition(), context.incomingVelocity(), context.movementStart(),
						context.movementEnd(), context.hitPosition(), context.hitNormal(), context.hitEntity()));
		action.execute(action.cachedHolder(), callback.asExpiry(
				context.hitPosition(), context.incomingVelocity()));
	}

	static void runNaturalExpiry(SimplifiedProjectile source) {
		var data = DanmakuEntityHelper.get(source);
		DataDrivenTrailAction action = data == null ? null : data.onExpiry;
		if (action == null || !action.hasRuntimeContext()) return;
		Vec3 position = source.position();
		Vec3 velocity = source.getDeltaMovement();
		var callback = ProjectileCallbackContext.point(ProjectileCallbackContext.Kind.EXPIRY, source,
				position, velocity, position, position, null, null, null);
		action.execute(action.cachedHolder(), callback);
	}

	static void runTrailBeforeMove(SimplifiedProjectile source) {
		if (source.level().isClientSide()) return;
		var data = DanmakuEntityHelper.get(source);
		DataDrivenTrailAction action = data == null ? null : data.onTrail;
		if (action == null || !action.hasRuntimeContext()) return;
		int interval = Math.max(1, data.trailInterval);
		int age = source.tickCount + 1;
		if (age <= 0 || age % interval != 0) return;
		Vec3 position = source.position();
		Vec3 velocity = source.getDeltaMovement();
		Vec3 previous = new Vec3(source.xOld, source.yOld, source.zOld);
		var callback = ProjectileCallbackContext.point(ProjectileCallbackContext.Kind.TRAIL, source,
				position, velocity, position, position.add(velocity), null, null, null);
		action.execute(action.cachedHolder(), callback);
	}
}
