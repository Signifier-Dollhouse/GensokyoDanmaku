package vibe.liteming.gensokyodanmaku.content.spell.action;

import vibe.liteming.gensokyodanmaku.content.spell.runtime.DanmakuEntityHelper;
import dev.xkmc.danmakuapi.init.registrate.DanmakuItems;
import dev.xkmc.danmakuapi.api.DanmakuLaser;
import dev.xkmc.danmakuapi.content.entity.ItemLaserEntity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xkmc.danmakuapi.content.entity.DanmakuHelper;
import vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior;
import vibe.liteming.gensokyodanmaku.content.spell.definition.*;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

import vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuDamageType;

import java.util.List;
import java.util.Optional;

/**
 * Data-driven action to fire laser projectiles.
 * <p>
 * When {@code delayed_v0} and {@code delayed_v1} are set, the laser uses a delayed mover:
 * <ol>
 *   <li>Stay in place for {@code setup_prepare} ticks</li>
 *   <li>Move forward at {@code delayed_v0} speed for {@code setup_start} ticks (expand phase)</li>
 *   <li>Move forward at {@code delayed_v1} speed for remaining lifetime</li>
 * </ol>
 * This replicates the legacy {@code ItemLaserEntity.setDelayedMover(v0, v1, prepare, setup)} pattern.
 */
public record FireLaserAction(
		DanmakuLaser laserType,
		DyeColor color,
		NumberProvider lifetime,
		NumberProvider length,
		NumberProvider angleOffset,
		NumberProvider elevation,
		AimMode aimMode,
		OriginConfig origin,
		Optional<MoverConfig> mover,
		int setupPrepare,
		int setupStart,
		int setupEnd,
		Optional<Double> delayedV0,
		Optional<Double> delayedV1,
		Optional<DanmakuDamageType> damageType,
		NumberProvider thickness,
		Optional<GroupRotation> groupRotation,
		Optional<List<SpellAction>> onExpiry,
		Optional<List<SpellAction>> onTrail,
		int trailInterval,
		Optional<List<SpellAction>> onHitEntity,
		Optional<List<SpellAction>> onHitBlock,
		HitBehavior hitBehaviorEntity,
		HitBehavior hitBehaviorBlock,
		Optional<YsmProjectileConfig> ysmProjectile
) implements SpellAction {

	/** Backwards-compatible constructor without elevation, delayed mover, and damage type fields. */
	public FireLaserAction(DanmakuLaser laserType, DyeColor color,
						   NumberProvider lifetime, NumberProvider length, NumberProvider angleOffset,
						   AimMode aimMode, OriginConfig origin, Optional<MoverConfig> mover,
						   int setupPrepare, int setupStart, int setupEnd) {
		this(laserType, color, lifetime, length, angleOffset, NumberProvider.constant(0), aimMode, origin, mover,
				setupPrepare, setupStart, setupEnd, Optional.empty(), Optional.empty(), Optional.empty(), NumberProvider.constant(1),
				Optional.empty(),
				Optional.empty(), Optional.empty(), 1, Optional.empty(), Optional.empty(),
				HitBehavior.CONTINUE, HitBehavior.CONTINUE, Optional.empty());
	}

	/** Constructor with delayed mover but no elevation or damage type. */
	public FireLaserAction(DanmakuLaser laserType, DyeColor color,
						   NumberProvider lifetime, NumberProvider length, NumberProvider angleOffset,
						   AimMode aimMode, OriginConfig origin, Optional<MoverConfig> mover,
						   int setupPrepare, int setupStart, int setupEnd,
						   Optional<Double> delayedV0, Optional<Double> delayedV1) {
		this(laserType, color, lifetime, length, angleOffset, NumberProvider.constant(0), aimMode, origin, mover,
				setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, Optional.empty(), NumberProvider.constant(1),
				Optional.empty(),
				Optional.empty(), Optional.empty(), 1, Optional.empty(), Optional.empty(),
				HitBehavior.CONTINUE, HitBehavior.CONTINUE, Optional.empty());
	}

	/** Constructor with all fields except damage type (14 args). */
	public FireLaserAction(DanmakuLaser laserType, DyeColor color,
						   NumberProvider lifetime, NumberProvider length, NumberProvider angleOffset,
						   NumberProvider elevation, AimMode aimMode, OriginConfig origin,
						   Optional<MoverConfig> mover, int setupPrepare, int setupStart, int setupEnd,
						   Optional<Double> delayedV0, Optional<Double> delayedV1) {
		this(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover,
				setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, Optional.empty(), NumberProvider.constant(1),
				Optional.empty(),
				Optional.empty(), Optional.empty(), 1, Optional.empty(), Optional.empty(),
				HitBehavior.CONTINUE, HitBehavior.CONTINUE, Optional.empty());
	}

	public FireLaserAction(DanmakuLaser laserType, DyeColor color,
						   NumberProvider lifetime, NumberProvider length, NumberProvider angleOffset,
						   NumberProvider elevation, AimMode aimMode, OriginConfig origin,
						   Optional<MoverConfig> mover, int setupPrepare, int setupStart, int setupEnd,
						   Optional<Double> delayedV0, Optional<Double> delayedV1,
						   Optional<DanmakuDamageType> damageType) {
		this(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover,
				setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, NumberProvider.constant(1),
				Optional.empty(),
				Optional.empty(), Optional.empty(), 1, Optional.empty(), Optional.empty(),
				HitBehavior.CONTINUE, HitBehavior.CONTINUE, Optional.empty());
	}

	/** Full constructor with all fields including hooks. */
	public FireLaserAction(DanmakuLaser laserType, DyeColor color,
						   NumberProvider lifetime, NumberProvider length, NumberProvider angleOffset,
						   NumberProvider elevation, AimMode aimMode, OriginConfig origin,
						   Optional<MoverConfig> mover, int setupPrepare, int setupStart, int setupEnd,
						   Optional<Double> delayedV0, Optional<Double> delayedV1,
						   Optional<DanmakuDamageType> damageType, NumberProvider thickness,
						   Optional<GroupRotation> groupRotation,
						   Optional<List<SpellAction>> onExpiry, Optional<List<SpellAction>> onTrail,
						   int trailInterval, Optional<List<SpellAction>> onHitEntity,
				Optional<List<SpellAction>> onHitBlock,
				HitBehavior hitBehaviorEntity, HitBehavior hitBehaviorBlock) {
		this(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover,
				setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness,
				groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock,
				hitBehaviorEntity, hitBehaviorBlock, Optional.empty());
	}

	/** Full constructor including optional YSM projectile presentation. */
	public FireLaserAction(DanmakuLaser laserType, DyeColor color,
						   NumberProvider lifetime, NumberProvider length, NumberProvider angleOffset,
						   NumberProvider elevation, AimMode aimMode, OriginConfig origin,
						   Optional<MoverConfig> mover, int setupPrepare, int setupStart, int setupEnd,
						   Optional<Double> delayedV0, Optional<Double> delayedV1,
						   Optional<DanmakuDamageType> damageType, NumberProvider thickness,
						   Optional<GroupRotation> groupRotation,
						   Optional<List<SpellAction>> onExpiry, Optional<List<SpellAction>> onTrail,
						   int trailInterval, Optional<List<SpellAction>> onHitEntity,
						   Optional<List<SpellAction>> onHitBlock,
						   HitBehavior hitBehaviorEntity, HitBehavior hitBehaviorBlock,
						   Optional<YsmProjectileConfig> ysmProjectile) {
		this.laserType = laserType;
		this.color = color;
		this.lifetime = lifetime;
		this.length = length;
		this.angleOffset = angleOffset;
		this.elevation = elevation;
		this.aimMode = aimMode;
		this.origin = origin;
		this.mover = mover;
		this.setupPrepare = setupPrepare;
		this.setupStart = setupStart;
		this.setupEnd = setupEnd;
		this.delayedV0 = delayedV0;
		this.delayedV1 = delayedV1;
		this.damageType = damageType;
		this.thickness = thickness;
		this.groupRotation = groupRotation;
		this.onExpiry = onExpiry;
		this.onTrail = onTrail;
		this.trailInterval = trailInterval;
		this.onHitEntity = onHitEntity;
		this.onHitBlock = onHitBlock;
		this.hitBehaviorEntity = hitBehaviorEntity;
		this.hitBehaviorBlock = hitBehaviorBlock;
		this.ysmProjectile = ysmProjectile == null ? Optional.empty() : ysmProjectile;
	}

	public static final com.mojang.serialization.MapCodec<FireLaserAction> BASE_MAP = RecordCodecBuilder.mapCodec(i -> i.group(
			SpellCodecs.LASER_CODEC.optionalFieldOf("laser", DanmakuItems.Laser.LASER).forGetter(FireLaserAction::laserType),
			SpellCodecs.DYE_COLOR_CODEC.fieldOf("color").forGetter(FireLaserAction::color),
			NumberProvider.CODEC.fieldOf("lifetime").forGetter(FireLaserAction::lifetime),
			NumberProvider.CODEC.optionalFieldOf("length", NumberProvider.constant(80)).forGetter(FireLaserAction::length),
			NumberProvider.CODEC.optionalFieldOf("angle_offset", NumberProvider.constant(0)).forGetter(FireLaserAction::angleOffset),
			NumberProvider.CODEC.optionalFieldOf("elevation", NumberProvider.constant(0)).forGetter(FireLaserAction::elevation),
			AimMode.CODEC.optionalFieldOf("aim_mode", new AimMode.AimModes.Target()).forGetter(FireLaserAction::aimMode),
			OriginConfig.CODEC.optionalFieldOf("origin", OriginConfig.caster()).forGetter(FireLaserAction::origin),
			MoverConfig.CODEC.optionalFieldOf("mover").forGetter(FireLaserAction::mover),
			Codec.INT.optionalFieldOf("setup_prepare", 0).forGetter(FireLaserAction::setupPrepare),
			Codec.INT.optionalFieldOf("setup_start", 0).forGetter(FireLaserAction::setupStart),
			Codec.INT.optionalFieldOf("setup_end", 0).forGetter(FireLaserAction::setupEnd),
			Codec.DOUBLE.optionalFieldOf("delayed_v0").forGetter(FireLaserAction::delayedV0),
			Codec.DOUBLE.optionalFieldOf("delayed_v1").forGetter(FireLaserAction::delayedV1),
			DanmakuDamageType.CODEC.optionalFieldOf("damage_type").forGetter(FireLaserAction::damageType),
			NumberProvider.CODEC.optionalFieldOf("thickness", NumberProvider.constant(1)).forGetter(FireLaserAction::thickness)
	).apply(i, (lt, c, lf, ln, ao, el, am, o, m, sp, ss, se, dv0, dv1, ddt, th) ->
			new FireLaserAction(lt, c, lf, ln, ao, el, am, o, m, sp, ss, se, dv0, dv1, ddt, th,
					Optional.empty(),
					Optional.empty(), Optional.empty(), 1, Optional.empty(), Optional.empty(),
					HitBehavior.CONTINUE, HitBehavior.CONTINUE)));

	// Extra hook fields beyond 16-field limit (merged at same JSON level via codec composition)
	public static final Codec<FireLaserAction> CODEC = RecordCodecBuilder.create(i -> i.group(
			BASE_MAP.forGetter(f -> f),
			GroupRotation.CODEC.optionalFieldOf("group_rotation").forGetter(FireLaserAction::groupRotation),
			SpellAction.CODEC.listOf().optionalFieldOf("on_expiry").forGetter(FireLaserAction::onExpiry),
			SpellAction.CODEC.listOf().optionalFieldOf("on_trail").forGetter(FireLaserAction::onTrail),
			Codec.INT.optionalFieldOf("trail_interval", 1).forGetter(FireLaserAction::trailInterval),
			SpellAction.CODEC.listOf().optionalFieldOf("on_hit_entity").forGetter(FireLaserAction::onHitEntity),
			SpellAction.CODEC.listOf().optionalFieldOf("on_hit_block").forGetter(FireLaserAction::onHitBlock),
			HitBehavior.CODEC.optionalFieldOf("hit_behavior_entity", HitBehavior.CONTINUE).forGetter(FireLaserAction::hitBehaviorEntity),
			HitBehavior.CODEC.optionalFieldOf("hit_behavior_block", HitBehavior.CONTINUE).forGetter(FireLaserAction::hitBehaviorBlock),
			YsmProjectileConfig.CODEC.optionalFieldOf("ysm_projectile").forGetter(FireLaserAction::ysmProjectile)
	).apply(i, (base, gr, oe, ot, ti, ohe, ohb, hbe, hbb, ysm) -> new FireLaserAction(
			base.laserType, base.color, base.lifetime, base.length, base.angleOffset, base.elevation,
			base.aimMode, base.origin, base.mover, base.setupPrepare, base.setupStart, base.setupEnd,
			base.delayedV0, base.delayedV1, base.damageType, base.thickness,
			gr,
			oe, ot, ti, ohe, ohb, hbe, hbb, ysm)));

	// withXxx helper methods for editor use (preserve all fields)
	private FireLaserAction all(DanmakuLaser lt, DyeColor c, NumberProvider lf, NumberProvider ln, NumberProvider ao, NumberProvider el, AimMode am, OriginConfig o, Optional<MoverConfig> m, int sp, int ss, int se, Optional<Double> dv0, Optional<Double> dv1, Optional<DanmakuDamageType> ddt, NumberProvider th, Optional<GroupRotation> gr, Optional<List<SpellAction>> oe, Optional<List<SpellAction>> ot, int ti, Optional<List<SpellAction>> ohe, Optional<List<SpellAction>> ohb, HitBehavior hbe, HitBehavior hbb) { return new FireLaserAction(lt, c, lf, ln, ao, el, am, o, m, sp, ss, se, dv0, dv1, ddt, th, gr, oe, ot, ti, ohe, ohb, hbe, hbb, ysmProjectile); }
	public FireLaserAction withYsmProjectile(Optional<YsmProjectileConfig> v) { return new FireLaserAction(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock, v); }
	public FireLaserAction withLaserType(DanmakuLaser v) { return all(v, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withColor(DyeColor v) { return all(laserType, v, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withLifetime(NumberProvider v) { return all(laserType, color, v, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withLength(NumberProvider v) { return all(laserType, color, lifetime, v, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withAngleOffset(NumberProvider v) { return all(laserType, color, lifetime, length, v, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withElevation(NumberProvider v) { return all(laserType, color, lifetime, length, angleOffset, v, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withAimMode(AimMode v) { return all(laserType, color, lifetime, length, angleOffset, elevation, v, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withOrigin(OriginConfig v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, v, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withMover(Optional<MoverConfig> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, v, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withSetupPrepare(int v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, v, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withSetupStart(int v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, v, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withSetupEnd(int v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, v, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withDelayedV0(Optional<Double> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, v, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withDelayedV1(Optional<Double> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, v, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withDamageType(Optional<DanmakuDamageType> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, v, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withThickness(NumberProvider v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, v, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withGroupRotation(Optional<GroupRotation> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, v, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withOnExpiry(Optional<List<SpellAction>> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, v, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withOnTrail(Optional<List<SpellAction>> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, v, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withTrailInterval(int v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, v, onHitEntity, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withOnHitEntity(Optional<List<SpellAction>> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, v, onHitBlock, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withOnHitBlock(Optional<List<SpellAction>> v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, v, hitBehaviorEntity, hitBehaviorBlock); }
	public FireLaserAction withHitBehaviorEntity(HitBehavior v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, v, hitBehaviorBlock); }
	public FireLaserAction withHitBehaviorBlock(HitBehavior v) { return all(laserType, color, lifetime, length, angleOffset, elevation, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, delayedV0, delayedV1, damageType, thickness, groupRotation, onExpiry, onTrail, trailInterval, onHitEntity, onHitBlock, hitBehaviorEntity, v); }

	@Override
	public void execute(SpellContext ctx) {
		if (mover.isPresent() && mover.get().missingVector(ctx)) return;
		CardHolder holder = ctx.holder();

		int life = (int) lifetime.get(ctx);
		if (life <= 0 || LaserTiming.total(life, setupPrepare, setupStart, setupEnd) < 0) return;
		float len = (float) length.get(ctx);
		double angle = angleOffset.get(ctx);
		double elev = elevation.get(ctx);

		Vec3 originPos = origin.resolve(ctx);
		Vec3 baseDir = aimMode.getBaseDirection(ctx, originPos);

		// Apply origin.rotation to base direction so the entire pattern rotates together
		double originRot = origin.rotation().get(ctx);
		if (originRot != 0) {
			double rad = Math.toRadians(originRot);
			double cos = Math.cos(rad), sin = Math.sin(rad);
			baseDir = new Vec3(
					baseDir.x * cos - baseDir.z * sin,
					baseDir.y,
					baseDir.x * sin + baseDir.z * cos
			);
		}

		var orientation = DanmakuHelper.getOrientation(baseDir);
		if (groupRotation.isPresent()) {
			orientation = groupRotation.get().apply(orientation, ctx);
			baseDir = orientation.forward();
		}

		Vec3 dir;
		if (angle != 0 || elev != 0) {
			dir = orientation.rotateDegrees(angle, elev);
		} else {
			dir = baseDir;
		}

		var laser = holder.prepareLaser(life, originPos, dir, (float) len, laserType, color);
		double resolvedThickness = thickness.get(ctx);
		NumberProvider scaleFunction = thickness instanceof NumberProviders.Constant ? null : thickness;
		DanmakuEntityHelper.getOrCreate(laser).visualScale = (float) resolvedThickness;
		if (laser instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity runtimeLaser) {
			runtimeLaser.configureVisualScale((float) resolvedThickness, scaleFunction);
			ysmProjectile.ifPresent(runtimeLaser.ysmProjectile()::configure);
		}
		DanmakuEntityHelper.getOrCreate(laser).color = DanmakuColor.of(color);
		DanmakuEntityHelper.getOrCreate(laser).callbackLifetime = life;
		// Apply per-action damage type override
		if (damageType.isPresent()) {
			DanmakuEntityHelper.getOrCreate(laser).damageTypeOverride = damageType.get();
		}
		// Per-laser action hooks (mirror FireDanmakuAction)
		if (onExpiry.isPresent()) {
			var expiryAction = new DataDrivenTrailAction(onExpiry.get(), ctx);
			expiryAction.setup(holder);
			DanmakuEntityHelper.getOrCreate(laser).onExpiry = expiryAction;
		}
		if (onTrail.isPresent()) {
			var trailAction = new DataDrivenTrailAction(onTrail.get(), ctx);
			trailAction.setup(holder);
			DanmakuEntityHelper.getOrCreate(laser).onTrail = trailAction;
			DanmakuEntityHelper.getOrCreate(laser).trailInterval = Math.max(1, trailInterval);
		}
		if (onHitEntity.filter(actions -> !actions.isEmpty()).isPresent()) {
			var hitAction = new DataDrivenTrailAction(onHitEntity.get(), ctx);
			hitAction.setup(holder);
			DanmakuEntityHelper.getOrCreate(laser).onHitEntity = hitAction;
		}
		if (onHitBlock.filter(actions -> !actions.isEmpty()).isPresent()) {
			var hitAction = new DataDrivenTrailAction(onHitBlock.get(), ctx);
			hitAction.setup(holder);
			DanmakuEntityHelper.getOrCreate(laser).onHitBlock = hitAction;
		}
		DanmakuEntityHelper.getOrCreate(laser).hitBehaviorEntity = hitBehaviorEntity;
		DanmakuEntityHelper.getOrCreate(laser).hitBehaviorBlock = hitBehaviorBlock;
		if (laser instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity runtimeLaser) {
			boolean collideBlocks = onHitBlock.filter(actions -> !actions.isEmpty()).isPresent()
					|| hitBehaviorBlock != HitBehavior.CONTINUE;
			runtimeLaser.configureCollision(collideBlocks, true);
		}
		laser.setupTime(setupPrepare, setupStart, life, setupEnd);
		// Delayed mover: prepare → slow expand → full speed (spawn-relative, skip init)
		if (delayedV0.isPresent() && delayedV1.isPresent()) {
			laser.setDelayedMover(delayedV0.get().floatValue(), delayedV1.get().floatValue(),
					setupPrepare, setupStart);
		} else if (mover.isPresent()) {
			Vec3 casterPos = holder.self() != null ? holder.self().position() : originPos;
			MoverConfig moverConfig = mover.get();
			Vec3 targetPos = moverConfig.resolveTargetPos(ctx, originPos);
			laser.mover = moverConfig.create(ctx, originPos, dir, baseDir, targetPos, casterPos);
			// Must happen after mover assignment and before shoot/network serialization:
			// place the laser at the mover's pos(0) and seed rotation from pos(1) - pos(0).
			if (laser instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity runtimeLaser) {
				runtimeLaser.initializeMoverAtSpawn();
			}
		}
		holder.shoot(laser);
	}

}
