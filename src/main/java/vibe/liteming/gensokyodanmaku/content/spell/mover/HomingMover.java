package vibe.liteming.gensokyodanmaku.content.spell.mover;
import dev.xkmc.danmakuapi.content.spell.mover.DanmakuMover;
import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;

import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Mob;
import dev.xkmc.danmakuapi.content.entity.DanmakuHelper;
import vibe.liteming.gensokyodanmaku.content.spell.spellcard.LivingCardHolder;

/**
 * Live tracking with optional steering limits and target-relative offsets.
 *
 * <p>The current synchronous ticker resolves the target before evaluating movement.
 * If the live target disappears, the projectile keeps its
 * current direction. A fixed aim fallback is approached once, then passed.</p>
 */
@SerialClass
public final class HomingMover extends DanmakuMover {

	public enum OffsetSpace implements StringRepresentable {
		WORLD("world"), TARGET_FACING("target_facing"), CASTER_FACING("caster_facing");

		private final String name;

		OffsetSpace(String name) {
			this.name = name;
		}

		@Override public String getSerializedName() {
			return name;
		}
	}

	public static final double DEFAULT_TURN_RATE = 12;
	@SerialField private Vec3 origin = Vec3.ZERO;
	@SerialField private boolean retarget;
	@SerialField private OffsetSpace offsetSpace = OffsetSpace.WORLD;
	@SerialField private String offsetX = "0";
	@SerialField private String offsetY = "0";
	@SerialField private String offsetZ = "0";
	private transient FormulaExpr.RichEvaluable[] offsets;
	private transient LivingCardHolder caster;
	@SerialField
	private Vec3 targetPos = Vec3.ZERO;
	@SerialField
	private Vec3 initialDirection = new Vec3(0, 0, 1);
	@SerialField
	private double speed = 0.45;
	@SerialField
	private double turnRate = Math.toRadians(6);
	@SerialField
	private int delay;
	@SerialField
	private int targetEntityId = -1;
	@SerialField
	private boolean hasTargetReference;
	@Nullable
	@SerialField
	private UUID targetUuid;
	@SerialField
	private boolean fallbackApproachStarted;
	@SerialField
	private boolean fallbackComplete;

	/** Transient reference resolved by the synchronous projectile ticker. */
	private transient LivingEntity targetCache;
	private transient boolean liveTargetAvailable;

	@Deprecated
	public HomingMover() {
	}

	public HomingMover(Vec3 velocity, double speed, double turnRateDegrees, int delay,
						   @Nullable LivingEntity target, Vec3 targetPos) {
		this.initialDirection = velocity.lengthSqr() > 1.0e-8 ? velocity.normalize() : new Vec3(0, 0, 1);
		this.speed = Math.max(0, finiteOr(speed, 0.45));
		this.turnRate = Math.toRadians(clamp(finiteOr(turnRateDegrees, 6), 0, 180));
		this.delay = Math.max(0, delay);
		this.targetPos = finiteVec(targetPos) ? targetPos : Vec3.ZERO;
		if (target != null) {
			this.hasTargetReference = true;
			this.targetCache = target;
			this.liveTargetAvailable = true;
			this.targetEntityId = target.getId();
			this.targetUuid = target.getUUID();
		}
	}

	public HomingMover(Vec3 velocity, double speed, double turn, int delay, Vec3 target, Vec3 origin,
			@Nullable LivingCardHolder holder, boolean retarget, OffsetSpace space, String x, String y, String z) {
		this(velocity, speed, turn, delay, holder == null ? null : holder.targetEntity(), target);
		this.origin = origin;
		this.caster = holder;
		this.retarget = retarget;
		this.offsetSpace = space;
		this.offsetX = x;
		this.offsetY = y;
		this.offsetZ = z;
	}

	private void prepareTarget(Level level, @Nullable Entity owner) {
		liveTargetAvailable = false;
		if (!isUsableTarget(targetCache, level)) {
			targetCache = null;
			Entity resolved = null;
			if (level instanceof ServerLevel server && targetUuid != null) {
				resolved = server.getEntity(targetUuid);
			}
			if (resolved == null && targetEntityId >= 0) {
				resolved = level.getEntity(targetEntityId);
			}
			if (resolved instanceof LivingEntity living && isUsableTarget(living, level)
					&& (targetUuid == null || targetUuid.equals(living.getUUID()))) {
				targetCache = living;
			}
		}
		// Reacquire only the caster's combat target. Never select a bystander.
		if (targetCache == null && retarget && (level instanceof ServerLevel || caster != null)) {
			LivingEntity next = caster != null ? caster.targetEntity()
					: owner instanceof LivingCardHolder holder ? holder.targetEntity()
					: owner instanceof Mob mob ? mob.getTarget() : null;
			if (next != owner && isUsableTarget(next, level)) {
				targetCache = next;
				targetUuid = next.getUUID();
				targetEntityId = next.getId();
				hasTargetReference = true;
			}
		}
		if (targetCache != null) {
			liveTargetAvailable = true;
			targetPos = targetCache.position().add(0, targetCache.getBbHeight() / 2, 0);
		}
	}

	@Override
	public ProjectileMovement move(MoverInfo info) {
		Entity entity = MoverOwner.entity(info);
		var traceable = info.self() == null ? null : info.self().asTraceable();
		Entity owner = traceable == null ? null : traceable.getOwner();
		if (owner == null && caster != null) owner = caster.self();
		if (entity != null) prepareTarget(entity.level(), owner);
		else if (owner != null) prepareTarget(owner.level(), owner);
		Vec3 current = info.prevVel();
		Vec3 currentDirection = current.lengthSqr() > 1.0e-8 ? current.normalize() : initialDirection;
		if (info.tick() <= delay) {
			return ProjectileMovement.of(initialDirection.scale(speed));
		}
		if (hasTargetReference && !liveTargetAvailable) {
			return ProjectileMovement.of(currentDirection.scale(speed));
		}

		Vec3 delta = resolveGoal(info.tick(), targetCache, owner).subtract(info.prevPos());
		if (delta.lengthSqr() <= 1.0e-8) {
			return ProjectileMovement.of(currentDirection.scale(speed));
		}
		if (!hasTargetReference) {
			if (fallbackComplete) {
				return ProjectileMovement.of(currentDirection.scale(speed));
			}
			double alignment = currentDirection.dot(delta);
			if (alignment > 0) {
				fallbackApproachStarted = true;
			} else if (fallbackApproachStarted) {
				fallbackComplete = true;
				return ProjectileMovement.of(currentDirection.scale(speed));
			}
		}
		Vec3 desired = delta.normalize();
		Vec3 direction = turnTowards(currentDirection, desired, turnRate);
		return ProjectileMovement.of(direction.scale(speed));
	}

	private Vec3 resolveGoal(int tick, @Nullable LivingEntity live, @Nullable Entity caster) {
		Vec3 center = live == null ? targetPos : live.position().add(0, live.getBbHeight() * .5, 0);
		Vec3 casterPos = caster == null ? origin : caster.position();
		Vec3 offset = offsetAt(tick, center, casterPos);
		Vec3 facing = switch (offsetSpace) {
			case WORLD -> Vec3.ZERO;
			case TARGET_FACING -> live == null ? center.subtract(casterPos) : live.getLookAngle();
			case CASTER_FACING -> caster == null ? center.subtract(origin) : caster.getLookAngle();
		};
		if (facing.lengthSqr() > 1e-8 && offset.lengthSqr() > 0) {
			var basis = DanmakuHelper.getOrientation(facing.normalize());
			offset = basis.side().scale(offset.x).add(basis.normal().scale(offset.y)).add(basis.forward().scale(offset.z));
		}
		return center.add(offset);
	}

	private Vec3 offsetAt(int tick, Vec3 center, Vec3 caster) {
		if (offsets == null) offsets = new FormulaExpr.RichEvaluable[]{
				FormulaExpr.parseRich(offsetX), FormulaExpr.parseRich(offsetY), FormulaExpr.parseRich(offsetZ)};
		return new Vec3(eval(offsets[0], tick, center, caster), eval(offsets[1], tick, center, caster),
				eval(offsets[2], tick, center, caster));
	}

	private double eval(@Nullable FormulaExpr.RichEvaluable expr, int tick, Vec3 center, Vec3 caster) {
		if (expr == null) return 0;
		double value = expr.eval(tick, center.x, center.y, center.z, caster.x, caster.y, caster.z,
				origin.x, origin.y, origin.z);
		return Double.isFinite(value) ? value : 0;
	}

	private static Vec3 turnTowards(Vec3 current, Vec3 desired, double maxAngle) {
		if (maxAngle >= Math.PI - 1.0e-8) return desired;
		double dot = clamp(current.dot(desired), -1, 1);
		double angle = Math.acos(dot);
		if (angle <= maxAngle) return desired;

		Vec3 axis = current.cross(desired);
		if (axis.lengthSqr() <= 1.0e-12) {
			if (dot >= 0) return current;
			Vec3 reference = Math.abs(current.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
			axis = current.cross(reference).normalize();
		} else {
			axis = axis.normalize();
		}

		double cos = Math.cos(maxAngle);
		double sin = Math.sin(maxAngle);
		return current.scale(cos)
				.add(axis.cross(current).scale(sin))
				.normalize();
	}

	private static boolean isUsableTarget(@Nullable LivingEntity target, Level level) {
		return target != null && target.isAlive() && !target.isRemoved() && !target.isSpectator() && target.level() == level;
	}

	private static double finiteOr(double value, double fallback) {
		return Double.isFinite(value) ? value : fallback;
	}

	private static boolean finiteVec(Vec3 value) {
		return value != null && Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
