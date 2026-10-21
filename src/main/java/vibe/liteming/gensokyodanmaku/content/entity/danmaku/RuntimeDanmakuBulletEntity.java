package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import dev.xkmc.danmakuapi.content.spell.mover.DanmakuMover;
import net.minecraft.world.phys.Vec3;
import vibe.liteming.gensokyodanmaku.content.spell.physics.HitHoldMover;
import vibe.liteming.gensokyodanmaku.content.spell.physics.DanmakuBounceResolver;
import vibe.liteming.gensokyodanmaku.content.spell.mover.CollisionRebasableMover;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext;
import vibe.liteming.gensokyodanmaku.content.spell.action.SpellAction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.DanmakuEntityHelper;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;

/** Item bullet with authoritative data-driven hit callbacks. */
@SerialClass
public class RuntimeDanmakuBulletEntity extends ItemBulletEntity implements RetainedDanmakuOwner {
	@SerialField private boolean retainOwnerAfterRemoval;
	/** Freeze eligible player targets when the spell projectile is emitted. */
	@SerialField private boolean playerSpellDamageRestricted;
	@SerialField @Nullable private UUID playerSpellTargetId;
	@SerialField private List<UUID> playerSpellTargets = new ArrayList<>();
	private Entity retainedOwner;

	@Override
	public void setOwner(Entity owner) {
		super.setOwner(owner);
		if (owner != null) retainedOwner = owner;
	}

	@Override
	public void retainOwnerAfterRemoval() {
		retainOwnerAfterRemoval = true;
		if (retainedOwner == null) retainedOwner = super.getOwner();
	}

	@Override
	public Entity getOwner() {
		if (retainOwnerAfterRemoval && retainedOwner != null) return retainedOwner;
		Entity owner = super.getOwner();
		if (retainOwnerAfterRemoval) retainedOwner = owner;
		return owner;
	}

	@SerialField private int extendedLifetime;
	@SerialField private int currentBounces;
	@SerialField private DanmakuMover suspendedMover;
	@SerialField private ProjectileVisualScale visualScale = new ProjectileVisualScale();
	@SerialField private ProjectileModel ysmProjectile = new ProjectileModel();
	public ProjectileModel ysmProjectile() { return ysmProjectile; }
	@SerialField private boolean customTint;
	@SerialField private int tint = 0xffffffff;
	@SerialField private int colorAnimationMode;
	@SerialField private float colorAnimationPeriod = 120;
	@SerialField private float colorAnimationHueOffset;
	@SerialField private float colorAnimationSaturation = 1;
	@SerialField private float colorAnimationBrightness = 1;
	@SerialField private float colorAnimationAlpha = 1;
	private LivingEntity retargetTarget;
	private Vec3 retargetPosition;
	private boolean inTick, movedByHit;
	private boolean erased, expiryInvoked;
	private final BulletFlight flight = new BulletFlight();
	private DanmakuMotionToClient.Reset pendingReset;

	public RuntimeDanmakuBulletEntity(EntityType<? extends ItemBulletEntity> type, Level level) { super(type, level); }
	public RuntimeDanmakuBulletEntity(EntityType<? extends ItemBulletEntity> type, LivingEntity owner, Level level) { super(type, owner, level); }

	@Override
	public void tick() {
		if (visualScale.update(tickCount, random)) refreshDimensions();
		inTick = true;
		movedByHit = false;
		try {
			// SimplifiedEntity's base tick, followed by YH's plan/trim/collect/apply/resolve order.
			baseTick();
			if (erased) return;
			flight.collect(this, updateVelocity(getDeltaMovement(), position()));
			setDeltaMovement(flight.movement().vec());
			updateRotation(flight.movement().rot());
			setPos(flight.start().add(flight.movement().vec()));
			if (flight.blockHit() != null) onHitBlock(flight.blockHit());
			if (!erased && !movedByHit && flight.entityHit() != null) onHitEntity(flight.entityHit());
			if (!erased) {
				for (var player : flight.grazed()) doGraze(player);
				RuntimeDanmakuSupport.runTrailForFlight(this, flight.start(), flight.incoming(), flight.end());
				finishFlightTick();
			}
		} finally { inTick = false; flight.clearCollisionReferences(); }
		if (!level().isClientSide() && pendingReset != null && isAddedToLevel()
				&& getOwner() instanceof LivingEntity host) {
			DanmakuMotionToClient.send(host, java.util.List.of(this));
		}
	}

	private void finishFlightTick() {
		if (tickCount >= lifetime()) {
			if (!level().isClientSide()) {
				terminate();
				markErased(false);
			} else {
				var owner = getOwner();
				if (tickCount >= lifetime() + 10 || !retainOwnerAfterRemoval && (owner == null || !owner.isAlive()))
					markErased(false);
			}
		} else if (level() instanceof net.minecraft.server.level.ServerLevel server
				&& (!level().hasChunk(blockPosition().getX() >> 4, blockPosition().getZ() >> 4)
				|| isAddedToLevel() && !dev.xkmc.fastprojectileapi.collision.EntityStorageHelper.isTicking(server, this))) {
			markErased(false);
		}
	}

	public void configureVisualScale(float scale, vibe.liteming.gensokyodanmaku.content.spell.definition.NumberProvider function) {
		visualScale.configure(scale, function);
		visualScale.update(tickCount, random);
		refreshDimensions();
	}
	public void setTint(int argb) { tint = argb; customTint = true; }
	public boolean hasCustomTint() { return customTint; }
	public void configureColorAnimation(vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuColorAnimation.Resolved animation) {
		customTint = true;
		colorAnimationMode = animation.mode();
		colorAnimationPeriod = Math.max(1.0e-3f, animation.period());
		colorAnimationHueOffset = animation.hueOffset();
		colorAnimationSaturation = animation.saturation();
		colorAnimationBrightness = animation.brightness();
		colorAnimationAlpha = animation.alpha();
	}
	public int getRenderTint(float partialTick) {
		if (colorAnimationMode == vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuColorAnimation.Resolved.HUE_CYCLE) {
			float hue = colorAnimationHueOffset + (tickCount + partialTick) / colorAnimationPeriod;
			hue -= (float) Math.floor(hue);
			int rgb = net.minecraft.util.Mth.hsvToRgb(hue, colorAnimationSaturation, colorAnimationBrightness) & 0xffffff;
			int alpha = Math.clamp((int) (colorAnimationAlpha * 255), 0, 255);
			return alpha << 24 | rgb;
		}
		return tint;
	}
	@Override public float scale() { return super.scale() * (visualScale == null ? 1 : visualScale.current()); }
	@Override public void readSpawnData(net.minecraft.network.RegistryFriendlyByteBuf buffer) {
		super.readSpawnData(buffer);
		visualScale.update(tickCount, random);
		refreshDimensions();
	}
	@Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		visualScale.update(tickCount, random);
		refreshDimensions();
	}

	@Override
	public boolean checkBlockHit() {
		// Clients have no runtime hit callbacks. World raycasts there cannot
		// decide a disposition; apply the authoritative reset/erase packets.
		// The editor probes its virtual block target separately.
		return !level().isClientSide() && !isHolding() && super.checkBlockHit();
	}

	@Override public int lifetime() {
		return isHolding() ? Integer.MAX_VALUE : Math.max(super.lifetime(), extendedLifetime);
	}

	public boolean isHolding() { return mover instanceof HitHoldMover; }
	public void restrictPlayerSpellDamage(@Nullable LivingEntity target) {
		playerSpellDamageRestricted = true;
		playerSpellTargetId = target == null ? null : target.getUUID();
		playerSpellTargets.clear();
		if (getOwner() instanceof Player player) {
			var capability = vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability.HOLDER.get(player);
			if (target instanceof Player selected && capability.canPlayerDanmakuHit(selected))
				playerSpellTargets.add(selected.getUUID());
			for (Player candidate : player.level().players()) {
				if (candidate != target && capability.canPlayerDanmakuHit(candidate)) playerSpellTargets.add(candidate.getUUID());
			}
		}
	}
	public boolean isPlayerSpellProjectile() { return playerSpellDamageRestricted; }
	/** Emission-time eligibility, shared by collision and client visibility. */
	public boolean isHarmfulToPlayer(UUID playerId) {
		return !playerSpellDamageRestricted || playerSpellTargets.contains(playerId);
	}
	public void configureCollision(boolean collideBlocks, boolean collideEntities) {
		setup(damage, lifetime(), !collideBlocks, !collideEntities, getDeltaMovement());
	}
	public int currentBounces() { return currentBounces; }
	public void extendLifetimeForHold(int ticks) {
		extendedLifetime = (int) Math.min(Integer.MAX_VALUE - 1L,
				Math.max((long) Math.max(super.lifetime(), extendedLifetime) + ticks, (long) tickCount + ticks + 1));
	}
	public void setRetargetTarget(LivingEntity target) {
		retargetTarget = target;
		retargetPosition = target == null ? null : target.position().add(0, target.getBbHeight() / 2, 0);
	}
	private Vec3 bounceTarget() {
		if (retargetTarget != null && retargetTarget.isAlive()) setRetargetTarget(retargetTarget);
		if (retargetPosition != null) return retargetPosition;
		if (getOwner() instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() != null)
			return mob.getTarget().position().add(0, mob.getTarget().getBbHeight() / 2, 0);
		return null;
	}
	public void clearHoldState() {
		suspendedMover = null;
		if (isHolding()) mover = null;
	}
	private void resetMotion(Vec3 pos, Vec3 velocity, int kind) {
		setPos(pos);
		setDeltaMovement(velocity);
		var rot = dev.xkmc.fastprojectileapi.entity.ProjectileMovement.of(velocity).rot();
		setXRot((float) Math.toDegrees(rot.x)); setYRot((float) Math.toDegrees(rot.y));
		setOldPosAndRot();
		if (inTick) movedByHit = true;
		queueMotionReset(pos, velocity, kind);
	}
	private void queueMotionReset(Vec3 position, Vec3 velocity, int kind) {
		if (!level().isClientSide()) pendingReset = new DanmakuMotionToClient.Reset(getId(), position,
				velocity, currentBounces, tickCount, extendedLifetime, kind);
	}
	public void enterHoldState(Vec3 pos, Vec3 incoming) {
		if (!isHolding()) suspendedMover = mover;
		mover = new HitHoldMover(incoming);
		resetMotion(pos, Vec3.ZERO, 1);
		queueMotionReset(pos, incoming, 1);
	}
	public void applyContinueState(Vec3 pos, Vec3 velocity) {
		clearHoldState();
		resetMotion(pos, velocity, 2);
	}
	public void applyBounceState(Vec3 pos, Vec3 velocity, int bounces) {
		var original = suspendedMover != null ? suspendedMover : mover;
		suspendedMover = null;
		mover = original instanceof CollisionRebasableMover rebasable
				? rebasable.rebaseAfterCollision(pos, velocity, tickCount) : null;
		currentBounces = bounces;
		resetMotion(pos, velocity, 0);
	}
	@Override public void markErased(boolean kill) { erased = true; super.markErased(kill); }
	@Override protected void terminate() {
		if (erased || expiryInvoked) return;
		expiryInvoked = true;
		var data = DanmakuEntityHelper.get(this);
		if (data != null && data.onExpiry != null) RuntimeDanmakuSupport.runNaturalExpiry(this);
		else super.terminate();
	}
	/** The editor ticks ClientLevel projectiles, where BaseProjectile never terminates. */
	public void runPreviewNaturalExpiry() { terminate(); }

	DanmakuMotionToClient.Reset takeMotionReset() {
		var reset = pendingReset;
		pendingReset = null;
		return reset;
	}

	boolean hasPendingMotionReset() {
		return pendingReset != null;
	}
	public void applyMotionReset(DanmakuMotionToClient.Reset reset) {
		tickCount = reset.age();
		extendedLifetime = reset.lifetime();
		switch (reset.kind()) {
			case 0 -> applyBounceState(reset.position(), reset.velocity(), reset.bounces());
			case 1 -> enterHoldState(reset.position(), reset.velocity());
			case 2 -> applyContinueState(reset.position(), reset.velocity());
			default -> { }
		}
	}

	private Entity ignoredEmitter;
    public void ignoreEmitter(Entity entity) { ignoredEmitter = entity; }

	@Override
	public boolean canHitEntity(Entity target) {
		if (target == ignoredEmitter) return false;
		if (isHolding() || !super.canHitEntity(target)) return false;
		Entity owner = getOwner();
		if (owner instanceof Player player && target instanceof LivingEntity living) {
			if (!vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability.HOLDER
					.get(player).canPlayerDanmakuHit(living)) return false;
			if (playerSpellDamageRestricted) {
				if (living instanceof Player && !isHarmfulToPlayer(living.getUUID())) return false;
				if (!(living instanceof Player) && !living.getUUID().equals(playerSpellTargetId)
						&& !vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper
								.isUntargetedPlayerSpellTarget(player, living)) return false;
			}
		}
		return true;
	}

	@Override
	public void onHitEntity(EntityHitResult result) {
		if (level().isClientSide()) return;
		RuntimeDanmakuSupport.hurtTarget(this, result);
		DanmakuEntityHelper.ProjectileData data = DanmakuEntityHelper.get(this);
		SpellHitContext context = RuntimeDanmakuSupport.context(this, SpellHitContext.HitType.ENTITY,
				flightStart(), result.getLocation(), flightEnd(),
				flightVelocity().normalize().scale(-1),
				flightVelocity(), result.getEntity());
		if (data != null && data.onHitEntity != null && data.onHitEntity.hasRuntimeContext()) {
			data.onHitEntity.executeEntityHit(context);
		}
		applyHitDisposition(context, data);
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		if (level().isClientSide()) return;
		DanmakuEntityHelper.ProjectileData data = DanmakuEntityHelper.get(this);
		SpellHitContext context = RuntimeDanmakuSupport.context(this, SpellHitContext.HitType.BLOCK,
				flightStart(), result.getLocation(), flightEnd(),
				new net.minecraft.world.phys.Vec3(result.getDirection().getNormal().getX(),
						result.getDirection().getNormal().getY(), result.getDirection().getNormal().getZ()),
				flightVelocity(), null);
		if (data != null && data.onHitBlock != null && data.onHitBlock.hasRuntimeContext()) data.onHitBlock.executeBlockHit(context);
		applyHitDisposition(context, data);
	}

	private Vec3 flightStart() { return inTick ? flight.start() : position(); }
	private Vec3 flightEnd() { return inTick ? flight.end() : position().add(getDeltaMovement()); }
	private Vec3 flightVelocity() { return inTick ? flight.incoming() : getDeltaMovement(); }

	private void applyFallback(SpellHitContext context, DanmakuEntityHelper.ProjectileData data) {
		HitBehavior behavior = data == null ? HitBehavior.CONTINUE
				: RuntimeDanmakuSupport.fallback(data, context.hitType() == SpellHitContext.HitType.BLOCK);
		context.resolve(SpellHitContext.HitDisposition.valueOf(behavior.name()));
		applyHitDisposition(context, data);
	}
	private void applyHitDisposition(SpellHitContext context, DanmakuEntityHelper.ProjectileData data) {
		if (!isValid()) return;
		switch (context.disposition()) {
			case UNRESOLVED -> applyFallback(context, data);
			case DISCARD -> { clearHoldState(); markErased(false); }
			case EXPIRE -> {
				clearHoldState();
				expiryInvoked = true;
				RuntimeDanmakuSupport.runExpiry(this, context, data);
				markErased(false);
			}
			case CONTINUE -> {
				if (context.hitType() == SpellHitContext.HitType.BLOCK)
					applyContinueState(context.movementEnd(), context.incomingVelocity());
				else if (isHolding()) applyContinueState(position(), context.incomingVelocity());
				// Ordinary entity piercing keeps the mover and this tick's flight.
				// Damage cooldown is owned by the damage/combat policy, not a
				// projectile-lifetime UUID blacklist (which also swallowed callbacks).
			}
			case BOUNCE -> {
				var result = DanmakuBounceResolver.resolve(context.hitPosition(), context.incomingVelocity(),
						context.hitNormal(), context.bounceConfig(), currentBounces, bounceTarget());
				if (result.erased()) applyFallback(context, data);
				else applyBounceState(result.newPos(), result.newVel(), result.updatedBounces());
			}
			case HOLD -> {
				var resume = context.holdResumeContext();
				if (resume == null || !resume.isUsable() || context.deferredBody() == null) {
					clearHoldState(); markErased(false); return;
				}
				extendLifetimeForHold(context.holdTicks());
				enterHoldState(context.hitPosition().add(context.hitNormal().normalize().scale(0.08)), context.incomingVelocity());
				resume.runtime().schedulePersistentDelayed(resume.runtime().getTotalTick() + context.holdTicks(),
						java.util.List.<SpellAction>of(ctx -> {
							if (!isValid() || isRemoved()) { context.clearHoldResumeContext(); return; }
							var body = context.beginResumeAndTakeBody();
							if (body != null) new SpellContext(resume.holder(), resume.definition(), resume.runtime(),
									ctx.difficulty(), context, context.callbackContext().orElse(null)).executeList(body);
							applyHitDisposition(context, data);
							if (context.disposition() != SpellHitContext.HitDisposition.HOLD) context.clearHoldResumeContext();
						}), resume.holder(), context.callbackContext().orElse(null));
			}
		}
	}
}
