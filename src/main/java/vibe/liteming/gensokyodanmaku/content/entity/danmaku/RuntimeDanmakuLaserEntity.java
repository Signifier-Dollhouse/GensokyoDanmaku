package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.content.entity.ItemLaserEntity;
import dev.xkmc.danmakuapi.content.spell.mover.*;
import vibe.liteming.gensokyodanmaku.content.spell.mover.CompositeMover;
import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;
import dev.xkmc.fastprojectileapi.collision.LaserHitHelper;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import java.util.UUID;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.DanmakuEntityHelper;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;

/** Item laser with authoritative data-driven hit callbacks. */
@SerialClass
public class RuntimeDanmakuLaserEntity extends ItemLaserEntity implements RetainedDanmakuOwner {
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

	private boolean blockCollision = true;
	private boolean entityCollision = true;
	private boolean erased;
	private boolean inTick;
	private final LaserFlight flight = new LaserFlight();
	private boolean expiryHandled;
	private final LaserHitCallbackGate hitCallbackGate = new LaserHitCallbackGate();
	// A one-shot CONTINUE remains authoritative on subsequent overlap ticks.
	private boolean hitCallbackContinues;
	private boolean projectionDirty;
	@SerialField private int configuredLifetime;
	@SerialField private double wallDistance = -1;
	@SerialField private ProjectileVisualScale visualScale = new ProjectileVisualScale();
	@SerialField private ProjectileModel ysmProjectile = new ProjectileModel();
	public ProjectileModel ysmProjectile() { return ysmProjectile; }

	public Vec3 beamStart() {
		return position().add(0, getBbHeight() / 2.0, 0);
	}

	public void setBeamStart(Vec3 start) {
		setPos(start.subtract(0, getBbHeight() / 2.0, 0));
	}

	/** Seed absolute trajectories before spawn serialization, matching YH. */
	public void initializeMoverAtSpawn() {
		if (!(mover instanceof TargetPosMover targetMover)) return;
		Vec3 velocity = getDeltaMovement();
		Vec3 start = targetMover.pos(new MoverInfo(0, beamStart(), velocity, this));
		setBeamStart(start);
		ProjectileMovement first = targetMover.move(new MoverInfo(1, start, velocity, this));
		setDeltaMovement(first.vec());
		setXRot((float) Math.toDegrees(first.rot().x()));
		setYRot((float) Math.toDegrees(first.rot().y()));
		xRotO = getXRot();
		yRotO = getYRot();
	}

	@Override
	protected ProjectileMovement updateVelocity(Vec3 velocity, Vec3 position) {
		if (mover == null) return new ProjectileMovement(velocity, rot());
		return mover.move(new MoverInfo(tickCount,
				position.add(0, getBbHeight() / 2.0, 0), velocity, this));
	}

	@Override
	public void setDelayedMover(float v0, float v1, int prepare, int setup) {
		Vec3 direction = getForward();
		Vec3 start = beamStart();
		var delayed = new CompositeMover();
		delayed.add(prepare, new ZeroMover(direction, direction, prepare));
		delayed.add(setup, new RectMover(start, direction.scale(v0), Vec3.ZERO));
		delayed.add(life, new RectMover(start.add(direction.scale(v0 * setup)), direction.scale(v1), Vec3.ZERO));
		mover = delayed;
	}

	public void setVisualScale(float scale) {
		configureVisualScale(scale, null);
	}
	public void configureVisualScale(float scale, vibe.liteming.gensokyodanmaku.content.spell.definition.NumberProvider function) {
		Vec3 beamStart = position().add(0, getBbHeight() / 2.0, 0);
		visualScale.configure(scale, function);
		visualScale.update(tickCount, random);
		refreshDimensions();
		setPos(beamStart.subtract(0, getBbHeight() / 2.0, 0));
	}

	@Override
	protected void updateRotation(Vec3 rotation) {
		// The mover owns the actual direction; partial-tick interpolation belongs to rendering.
		setXRot(xRotO + net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(rotation.x()) - xRotO));
		setYRot(yRotO + net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(rotation.y()) - yRotO));
	}

	@Override public float scale() { return super.scale() * (visualScale == null ? 1 : visualScale.current()); }

	@Override public float effectiveLength(float partialTick) {
		return LaserBlockHitEffect.clipLength(super.effectiveLength(partialTick), wallDistance);
	}

	public double wallDistance() { return wallDistance; }
	public void applyWallProjection(double distance) {
		wallDistance = Double.isFinite(distance) ? Math.max(-1, distance) : -1;
	}
	public boolean consumeProjectionDirty() {
		boolean dirty = projectionDirty;
		projectionDirty = false;
		return dirty;
	}
	public boolean isProjectionDirty() { return projectionDirty; }
	private void projectWall(double distance) {
		if (Math.abs(wallDistance - distance) < 1.0e-4) return;
		wallDistance = distance;
		projectionDirty = true;
	}
	private void expireOnce(SpellHitContext context, DanmakuEntityHelper.ProjectileData data) {
		if (expiryHandled) return;
		expiryHandled = true;
		RuntimeDanmakuSupport.runExpiry(this, context, data);
	}

	public RuntimeDanmakuLaserEntity(EntityType<? extends ItemLaserEntity> type, Level level) { super(type, level); }
	public RuntimeDanmakuLaserEntity(EntityType<? extends ItemLaserEntity> type, LivingEntity owner, Level level) { super(type, owner, level); }
	@Override public void setup(float damage, int life, float length, boolean bypassWall, Vec3 initVec) {
		configuredLifetime = life;
		super.setup(damage, life, length, bypassWall, initVec);
	}

	@Override
	public void readSpawnData(net.minecraft.network.RegistryFriendlyByteBuf buffer) {
		super.readSpawnData(buffer);
		// Item stack and visual scale are restored by PacketCodec without setters.
		visualScale.update(tickCount, random);
		refreshDimensions();
	}
	@Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		visualScale.update(tickCount, random);
		refreshDimensions();
	}

	@Override public boolean checkBlockHit() {
		// Block callbacks and their disposition are server-authoritative. The
		// client has no callback data, so probing walls there would clip a laser
		// that the server has already resolved as CONTINUE (or leave a DISCARD
		// laser visible until the next prediction tick).
		return !level().isClientSide() && blockCollision && super.checkBlockHit();
	}
	@Override public boolean checkEntityHit() { return entityCollision && super.checkEntityHit(); }
	public void configureCollision(boolean collideBlocks, boolean collideEntities) {
		setup(damage, configuredLifetime, (float) getLength(), !collideBlocks, getDeltaMovement());
		blockCollision = collideBlocks;
		entityCollision = collideEntities;
	}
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

	private Entity ignoredEmitter;
    public void ignoreEmitter(Entity entity) { ignoredEmitter = entity; }

	@Override
	public boolean canHitEntity(Entity target) {
		if (target == ignoredEmitter) return false;
		if (!super.canHitEntity(target)) return false;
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
	public boolean isValid() {
		return !erased && super.isValid();
	}

	@Override
	public void markErased(boolean kill) {
		erased = true;
		super.markErased(kill);
	}

	@Override
	public void tick() {
		Vec3 beamStart = position().add(0, getBbHeight() / 2.0, 0);
		if (visualScale.update(tickCount, random)) {
			refreshDimensions();
			setPos(beamStart.subtract(0, getBbHeight() / 2.0, 0));
		}
		// The upstream laser processes its final lifetime tick (collision, trail,
		// and callbacks) and expires in finishTick.  Checking isValid() here used
		// to expire at the start of that tick, dropping the last hit and trail.
		if (!level().isClientSide() && !erased && tickCount > life) {
			if (!expiryHandled) RuntimeDanmakuSupport.runNaturalExpiry(this);
			expiryHandled = true;
			markErased(false);
			return;
		}
		inTick = true;
		try {
			baseTick();
			if (erased) return;
			ProjectileMovement movement = updateVelocity(getDeltaMovement(), position());
			flight.collect(this, movement);
			setDeltaMovement(movement.vec());
			updateRotation(movement.rot());
			setPos(flight.end());
			onHit(flight.hit());
			if (!erased) {
				for (var player : flight.grazed()) doGraze(player);
				RuntimeDanmakuSupport.runTrailForFlight(this, flight.start(), flight.incoming(), flight.end(),
						flight.hit().bhit() == null ? null : flight.hit().dst());
			}
			// Match YHBaseLaserEntity.finishTick: natural expiry follows the final
			// collision and trail, and runs exactly once on the server.
			if (!level().isClientSide() && !erased && tickCount >= life) {
				if (!expiryHandled) RuntimeDanmakuSupport.runNaturalExpiry(this);
				expiryHandled = true;
				markErased(false);
			}
		} finally { inTick = false; flight.clearCollisionReferences(); }
		if (!level().isClientSide() && projectionDirty && isAddedToLevel()
				&& getOwner() instanceof LivingEntity owner) {
			LaserProjectionToClient.send(owner, java.util.List.of(this));
		}
	}

	@Override
	protected void onHit(LaserHitHelper.LaserHitResult hit) {
		if (level().isClientSide()) return;
		DanmakuEntityHelper.ProjectileData data = DanmakuEntityHelper.get(this);
		Vec3 start = position().add(0, getBbHeight() / 2f, 0);
		Vec3 movementStart = inTick ? flight.start().add(0, getBbHeight() / 2.0, 0)
				: new Vec3(xOld, yOld + getBbHeight() / 2.0, zOld);
		Vec3 incoming = inTick ? flight.incoming() : getDeltaMovement();
		Vec3 direction = getForward();
		Vec3 end = start.add(direction.scale(getLength()));
		for (EntityHitResult entityHit : hit.ehit()) {
			// Lasers remain dangerous after a target's invulnerability expires.
			// Damage/STG cooldowns, rather than a lifetime UUID set, gate repeat hits.
			RuntimeDanmakuSupport.hurtTarget(this, entityHit);
			SpellHitContext context = SpellHitContext.laserHit(this, SpellHitContext.HitType.ENTITY,
					start, incoming, movementStart, start, direction,
					start, end, hit.dst(), entityHit.getLocation(), null, entityHit.getEntity());
			if (data != null && data.onHitEntity != null && data.onHitEntity.hasRuntimeContext()
					&& hitCallbackGate.tryConsume()) {
				data.onHitEntity.executeEntityHit(context);
				if (context.disposition() == SpellHitContext.HitDisposition.CONTINUE) hitCallbackContinues = true;
			}
			HitBehavior behavior = context.isTerminal() || hitCallbackContinues ? null : data == null ? HitBehavior.CONTINUE : data.hitBehaviorEntity;
			if (context.disposition() == SpellHitContext.HitDisposition.DISCARD || behavior == HitBehavior.DISCARD) { markErased(false); return; }
			if (context.disposition() == SpellHitContext.HitDisposition.EXPIRE || behavior == HitBehavior.EXPIRE) {
				expireOnce(context, data);
				markErased(false);
				return;
			}
		}
		if (hit.bhit() != null) {
			SpellHitContext context = SpellHitContext.laserHit(this, SpellHitContext.HitType.BLOCK,
					start, incoming, movementStart, start, direction,
					start, end, hit.dst(), hit.bhit().getLocation(), new Vec3(
							hit.bhit().getDirection().getNormal().getX(), hit.bhit().getDirection().getNormal().getY(),
							hit.bhit().getDirection().getNormal().getZ()), null);
			if (data != null && data.onHitBlock != null && data.onHitBlock.hasRuntimeContext()
					&& hitCallbackGate.tryConsume()) {
				data.onHitBlock.executeBlockHit(context);
				if (context.disposition() == SpellHitContext.HitDisposition.CONTINUE) hitCallbackContinues = true;
			}
			HitBehavior behavior = context.isTerminal() ? null : data == null ? HitBehavior.CONTINUE : data.hitBehaviorBlock;
			// An explicit callback disposition acts on the whole laser. The fallback
			// wall policy instead clips the beam, matching the editor and upstream.
			if (context.disposition() == SpellHitContext.HitDisposition.DISCARD) {
				expiryHandled = true;
				markErased(false);
			} else if (context.disposition() == SpellHitContext.HitDisposition.EXPIRE) {
				expireOnce(context, data);
				markErased(false);
			} else if (context.disposition() == SpellHitContext.HitDisposition.CONTINUE || behavior == HitBehavior.CONTINUE) {
				blockCollision = false;
				projectWall(-1);
			} else {
				projectWall(start.distanceTo(hit.bhit().getLocation()));
				if (behavior == HitBehavior.DISCARD) expiryHandled = true;
				else if (behavior == HitBehavior.EXPIRE) expireOnce(context, data);
			}
		} else projectWall(-1);
	}
}
