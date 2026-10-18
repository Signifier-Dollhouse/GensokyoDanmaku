package vibe.liteming.gensokyodanmaku.content.spell.pilot;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.predict.BallisticProvider;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.predict.MoverExactProvider;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.predict.ObservedMotionProvider;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.predict.ThreatProviderRegistry;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.threat.LevelCollisionOracle;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.threat.SelfBoxModel;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.threat.ThreatFilters;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.threat.ThreatSnapshot;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import vibe.liteming.gensokyodanmaku.init.registrate.YHEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Server-side pilot used by live {@link LivingEntity} instances. */
public final class YoukaiDodgePilot {

	private final ThreatProviderRegistry registry = new ThreatProviderRegistry();
	private final ObservedMotionProvider observed = new ObservedMotionProvider();
	private DodgePilot pilot = new DodgePilot(PilotProfile.SERVER_BUDGET);
	private long profileFingerprint = Long.MIN_VALUE;
	private Vec3 heldVelocity = Vec3.ZERO;
	private Vec3 anchor;
	private int holdTicks;

	public YoukaiDodgePilot() {
		registry.register(new MoverExactProvider());
		registry.register(new BallisticProvider());
		registry.register(observed);
	}

	public void tick(LivingEntity entity) {
		if (!(entity instanceof Mob mob)) return;
		var config = YHModConfig.COMMON;
		if (!config.youkaiAutoDodgeEnabled.get() || !entity.hasEffect(YHEffects.AUTO_DODGE) ||
				mob.getTarget() == null || !entity.isAlive()) {
			reset();
			return;
		}

		if (holdTicks > 0) {
			holdTicks--;
			apply(entity, heldVelocity, config.youkaiAutoDodgeMaxSpeed.get());
			return;
		}

		refreshProfile();
		double radius = config.youkaiAutoDodgeScanRadius.get();
		List<Entity> threats = entity.level().getEntities(entity, entity.getBoundingBox().inflate(radius),
				candidate -> isProjectile(candidate) && ThreatFilters.isHostileTo(entity, candidate));
		if (threats.isEmpty()) {
			reset();
			return;
		}

		Vec3 feet = entity.position();
		if (anchor == null) anchor = feet;
		ThreatSnapshot snapshot = ThreatSnapshot.capture(threats, registry,
				pilot.profile().predictHorizon(), pilot.profile().threatTopK(), feet);
		if (snapshot.size() == 0) {
			reset();
			return;
		}

		PilotState state = new PilotState(feet, entity.getDeltaMovement(),
				SelfBoxModel.youkaiDanmaku(entity.getBbWidth(), entity.getBbHeight(),
						entity.getEyeY() - entity.getY(), 1.0f));
		state.oracle = new LevelCollisionOracle(entity.level(), entity);
		state.anchor = anchor;
		state.arena = new AABB(anchor.x - 10, anchor.y - 5, anchor.z - 10,
				anchor.x + 10, anchor.y + 7, anchor.z + 10);
		state.tick = entity.tickCount;
		state.wallClearanceRadius = config.youkaiAutoDodgeWallClearanceRadius.get();
		state.wallClearanceGain = config.youkaiAutoDodgeWallClearanceGain.get();
		state.wallClearanceDangerDist = config.youkaiAutoDodgeWallClearanceDangerDist.get();
		state.wallClearanceSafeDist = config.youkaiAutoDodgeWallClearanceSafeDist.get();

		Vec3 desired = pilot.tick(snapshot, state);
		if (entity.onGround()) {
			desired = new Vec3(desired.x, entity.getDeltaMovement().y, desired.z);
		}
		heldVelocity = desired;
		holdTicks = Math.max(0, config.youkaiAutoDodgeTickInterval.get() - 1);
		apply(entity, desired, config.youkaiAutoDodgeMaxSpeed.get());
	}

	private void refreshProfile() {
		var config = YHModConfig.COMMON;
		long fingerprint = Double.doubleToLongBits(config.youkaiAutoDodgeHighSpeed.get())
				^ Double.doubleToLongBits(config.youkaiAutoDodgeLowSpeed.get()) * 31
				^ ((long) config.youkaiAutoDodgeThreatTopK.get() << 16)
				^ config.youkaiAutoDodgePredictHorizon.get();
		if (fingerprint == profileFingerprint) return;
		profileFingerprint = fingerprint;
		pilot = new DodgePilot(PilotProfile.SERVER_BUDGET.withMotion(
				config.youkaiAutoDodgeHighSpeed.get(),
				config.youkaiAutoDodgeLowSpeed.get(),
				config.youkaiAutoDodgeThreatTopK.get(),
				config.youkaiAutoDodgePredictHorizon.get()));
	}

	private static boolean isProjectile(Entity entity) {
		return entity instanceof Projectile || entity instanceof SimplifiedProjectile || entity instanceof IDanmakuEntity;
	}

	private static void apply(LivingEntity entity, Vec3 desired, double maxSpeed) {
		if (!(entity instanceof Mob mob)) return;
		if (desired.length() > maxSpeed) {
			desired = desired.normalize().scale(maxSpeed);
		}
		var oracle = new LevelCollisionOracle(entity.level(), entity);
		if (desired.lengthSqr() > 1.0e-8 && (!oracle.isPathFree(entity.getBoundingBox(), desired)
				|| !oracle.isFree(entity.getBoundingBox().move(desired)))) return;
		mob.getNavigation().stop();
		entity.setDeltaMovement(desired);
		entity.hasImpulse = true;
	}

	private void reset() {
		pilot.reset();
		observed.clear();
		heldVelocity = Vec3.ZERO;
		anchor = null;
		holdTicks = 0;
	}
}
