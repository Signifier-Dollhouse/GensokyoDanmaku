package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationContactGateway;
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
public final class RuntimeDanmakuSupport {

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
		if (CertificationContactGateway.blocksContact(owner, target)) return;
		if (target instanceof ServerPlayer victim && CertificationContactGateway.caster(owner) instanceof
				vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity trial) {
			CertificationContactGateway.tryHandleContact(victim, trial);
			return;
		}
		if (target instanceof ServerPlayer player) {
			if (!(owner instanceof LivingEntity source) || source == player
					|| source.level() != player.level() || source.isAlliedTo(player)
					|| !vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper.canReceiveDanmaku(player)) return;
			// YH resolves STG resources first. In manual mode an unarmed opponent
			// remains outside STG and receives ordinary health damage instead.
			GrazeCapability cap = GrazeCapability.HOLDER.get(player);
			if (cap.prepareDanmakuHitContext(source)) {
				cap.performDanmakuHit(source,
						projectile instanceof IDanmakuEntity dan ? dan.damage(target) : 0,
						projectile instanceof RuntimeDanmakuBulletEntity bullet && bullet.isPlayerSpellProjectile()
								|| projectile instanceof RuntimeDanmakuLaserEntity laser && laser.isPlayerSpellProjectile());
				if (source instanceof dev.xkmc.danmakuapi.api.IYoukaiEntity youkai
						&& projectile instanceof IDanmakuEntity dan) youkai.onDanmakuHit(player, dan);
			} else if (projectile instanceof IDanmakuEntity dan) {
				DanmakuDamagePolicy.hurt(dan, player);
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
		var callback = flightCallback(ProjectileCallbackContext.Kind.EXPIRY, source, position, velocity, position);
		action.execute(action.cachedHolder(), callback);
	}

	static void runTrailBeforeMove(SimplifiedProjectile source) {
		if (source.level().isClientSide()) return;
		runTrail(source);
	}

	static void runTrailForFlight(SimplifiedProjectile source, Vec3 start, Vec3 incoming, Vec3 end) {
		runTrailForFlight(source, start, incoming, end, null);
	}

	static void runTrailForFlight(SimplifiedProjectile source, Vec3 start, Vec3 incoming, Vec3 end, Vec3 clippedEnd) {
		if (source.level().isClientSide()) return;
		var data = DanmakuEntityHelper.get(source);
		var action = data == null ? null : data.onTrail;
		if (action == null || !action.hasRuntimeContext() || source.tickCount <= 0
				|| source.tickCount % Math.max(1, data.trailInterval) != 0) return;
		action.execute(action.cachedHolder(), flightCallback(ProjectileCallbackContext.Kind.TRAIL,
				source, start, incoming, end, clippedEnd));
	}

	/** Explicit editor simulation path; live client projectiles never call this. */
	public static void runPreviewTrailBeforeMove(SimplifiedProjectile source) {
		if (!source.level().isClientSide()) return;
		runTrail(source);
	}

	private static void runTrail(SimplifiedProjectile source) {
		var data = DanmakuEntityHelper.get(source);
		DataDrivenTrailAction action = data == null ? null : data.onTrail;
		if (action == null || !action.hasRuntimeContext()) return;
		int interval = Math.max(1, data.trailInterval);
		// ServerLevel and VirtualDanmakuHolder both advance age before tick().
		int age = source.tickCount;
		if (age <= 0 || age % interval != 0) return;
		Vec3 position = source.position();
		Vec3 velocity = source.getDeltaMovement();
		var callback = flightCallback(ProjectileCallbackContext.Kind.TRAIL, source,
				position, velocity, position.add(velocity));
		action.execute(action.cachedHolder(), callback);
	}

	private static ProjectileCallbackContext flightCallback(ProjectileCallbackContext.Kind kind,
			SimplifiedProjectile source, Vec3 position, Vec3 velocity, Vec3 movementEnd) {
		return flightCallback(kind, source, position, velocity, movementEnd, null);
	}

	private static ProjectileCallbackContext flightCallback(ProjectileCallbackContext.Kind kind,
			SimplifiedProjectile source, Vec3 position, Vec3 velocity, Vec3 movementEnd, Vec3 clippedEnd) {
		if (source instanceof RuntimeDanmakuLaserEntity laser) {
			Vec3 anchor = position.add(0, laser.getBbHeight() / 2.0, 0);
			Vec3 direction = laser.getForward();
			Vec3 end = anchor.add(direction.scale(laser.getLength()));
			Vec3 clipped = laser.wallDistance() < 0 ? end
					: anchor.add(direction.scale(Math.min(laser.getLength(), laser.wallDistance())));
			if (clippedEnd != null) clipped = clippedEnd;
			return ProjectileCallbackContext.laser(kind, source, anchor, velocity, anchor,
					movementEnd.add(0, laser.getBbHeight() / 2.0, 0), direction, velocity.length(),
					anchor, end, clipped, null, null, null);
		}
		return ProjectileCallbackContext.point(kind, source, position, velocity,
				position, movementEnd, null, null, null);
	}
}
