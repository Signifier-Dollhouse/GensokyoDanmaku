package vibe.liteming.gensokyodanmaku.content.spell.preview;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.DanmakuEntityHelper;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.LaserBlockHitEffect;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity;
import vibe.liteming.gensokyodanmaku.content.spell.action.DataDrivenTrailAction;

import vibe.liteming.gensokyodanmaku.content.spell.spellcard.LivingCardHolder;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.fastprojectileapi.spellcircle.SpellCircleHolder;
import vibe.liteming.gensokyodanmaku.compat.ysm.YsmRenderOverrideTarget;
import vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.api.DanmakuLaser;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import dev.xkmc.danmakuapi.content.entity.ItemLaserEntity;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import dev.xkmc.danmakuapi.init.registrate.DanmakuItems;
import dev.xkmc.danmakuapi.init.data.DanmakuDamageTypes;






import vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuColor;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.action.SpellAction;
import vibe.liteming.gensokyodanmaku.content.spell.feedback.PreviewFeedbackSink;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.ProjectileCallbackContext;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterData;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity;

import dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard;
import dev.xkmc.danmakuapi.content.spell.spellcard.TrailAction;
import dev.xkmc.danmakuapi.init.registrate.DanmakuEntities;
import vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities;
import dev.xkmc.danmakuapi.init.data.DanmakuDamageTypes;


import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * A CardHolder implementation for the preview system.
 * Entities are stored in a local pool and never injected into the real world.
 */
public class PreviewCardHolder implements LivingCardHolder, YsmRenderOverrideTarget {

	public static class PreviewLaserState {
		public LaserHitDispositionEffect disposition = LaserHitDispositionEffect.UNRESOLVED;
		public SpellHitContext.HitType hitType = null;
		public boolean consumedCallback = false;
		public boolean expirySuppressed = false;
		public boolean expiryRan = false;
		public boolean blockPassThrough = false;

		public boolean tryConsumeHitCallback() {
			if (!consumedCallback) {
				consumedCallback = true;
				return true;
			}
			return false;
		}

		public void suppressExpiry() {
			expirySuppressed = true;
		}

		public void runExpiry(CardHolder holder, ItemLaserEntity laser, ProjectileCallbackContext ctx) {
			if (expiryRan || expirySuppressed) return;
			expiryRan = true;
			DanmakuEntityHelper.ProjectileData data = DanmakuEntityHelper.get(laser);
			if (data != null && data.onExpiry != null) {
				data.onExpiry.execute(holder, ctx);
			}
		}
	}
	private final java.util.Map<ItemLaserEntity, PreviewLaserState> laserStates = new java.util.WeakHashMap<>();
	private PreviewLaserState getLaserState(ItemLaserEntity laser) {
		return laserStates.computeIfAbsent(laser, l -> new PreviewLaserState());
	}
	private static vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity bulletState(ItemBulletEntity bullet) {
		return (vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity) bullet;
	}
	private static vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior bulletFallback(ItemBulletEntity bullet, boolean block) {
		var data = DanmakuEntityHelper.get(bullet);
		return data == null ? vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior.CONTINUE
				: block ? data.hitBehaviorBlock : data.hitBehaviorEntity;
	}
	private final PreviewFeedbackSink feedbackSink = new PreviewFeedbackSink();

	private final Level level;
	private final FakeCasterEntity fakeCaster;
	private final ArmorStand fakeVehicle;
	private final ArmorStand fakeTarget;
	private final List<Entity> localEntities = new ArrayList<>();
	private final List<Entity> pendingEntities = new ArrayList<>();
	private boolean ticking = false;

	/** Safety limit: maximum number of tracked entities. When exceeded, preview auto-pauses. */
	private static int maxEntityCount = 50_000;
	/** Whether the safety limit has been tripped. */
	private boolean safetyTripped = false;
	private final RandomSource random = RandomSource.create();
	/** Callback invoked when the preview runtime should switch to another spell definition. */
	private BiConsumer<SpellDefinition, Boolean> onSpellSwitch = null;
	/** Callback invoked when the preview runtime should switch to another phase. */
	private BiConsumer<ResourceLocation, Boolean> onPhaseSwitch = null;
	@Nullable
	private java.util.function.Supplier<vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntime> runtimeSupplier = null;

	public void setRuntimeSupplier(java.util.function.Supplier<vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntime> supplier) {
		this.runtimeSupplier = supplier;
	}
	private void forgetProjectile(SimplifiedProjectile p) {
		entityHitProjectiles.remove(p);
		blockContactStates.remove(p);
		if (p instanceof ItemLaserEntity laser) laserStates.remove(laser);
	}
	private final java.util.Set<SimplifiedProjectile> entityHitProjectiles = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
	/** Preview statistic: distinct projectiles that have collided with the entity target. */
	private int targetHitCount;
	private record BlockContactState(int lastHitTick, Vec3 lastNormal) {}
	private final java.util.Map<SimplifiedProjectile, BlockContactState> blockContactStates = new java.util.IdentityHashMap<>();

	// Simulated target properties for preview
	private boolean targetOnGround = true;
	private float targetHealthRatio = 1.0f;
	private boolean targetFlying = false;
	private boolean targetFallFlying = false;
	/** Preview-only player power override; never written back to the real player. */
	private double casterPower = 0;
	private Vec3 blockTargetPos = PreviewTarget.getRememberedBoxPos();
	private Vec3 targetBoxSize = PreviewTarget.getRememberedBoxSize();
	/** Real target velocity for aim-lead spells (updated by setTargetPos diff or pilot). */
	private Vec3 targetVelocity = Vec3.ZERO;

	/** Current action index being executed — set by SpellRuntime during tick, used to tag spawned danmaku. */
	private int currentSpawningActionIndex = -1;
	/** The action index currently selected in the editor (for highlighting). */
	private int highlightedActionIndex = -1;
	private final java.util.IdentityHashMap<SpellAction, Integer> previewActionIds = new java.util.IdentityHashMap<>();
	private String ysmModelOverride = "";
	private String previewModel = "", previewTexture = "default";
	private YsmPresentationSignals ysmSignals = YsmPresentationSignals.EMPTY;
	private String ysmTextureOverride = "";
	private String ysmAnimationOverride = "";
	private int ysmModelOverrideUntil = 0;
	private int ysmTextureOverrideUntil = 0;
	private int ysmAnimationOverrideUntil = 0;
	private boolean previewSpellCircleOverride = false;
	private boolean previewSpellCircleVisible = false;
	@Nullable
	private ResourceLocation previewSpellCircle = null;
	private float previewSpellCircleSize = 1.0f;

	public PreviewCardHolder(Level level) {
		this.level = level;
		this.fakeCaster = new FakeCasterEntity(level, this);
		this.fakeVehicle = new ArmorStand(EntityType.ARMOR_STAND, level);
		this.fakeVehicle.setInvisible(true);
		this.fakeVehicle.setNoGravity(true);
		this.fakeVehicle.setInvulnerable(true);
		setEntityCenter(this.fakeCaster, Vec3.ZERO);
		this.fakeCaster.setInvisible(true);
		this.fakeTarget = new ArmorStand(EntityType.ARMOR_STAND, level);
		setEntityCenter(this.fakeTarget, new Vec3(0, 0, -10));
		this.fakeTarget.setInvisible(true);
	}

	public PreviewFeedbackSink feedbackSink() {
		return feedbackSink;
	}

	@Override
	public Vec3 center() {
		return fakeCaster.getBoundingBox().getCenter();
	}

	@Override
	public Vec3 forward() {
		Vec3 t = target();
		if (t == null) return new Vec3(0, 0, -1);
		return t.subtract(center()).normalize();
	}

	@Nullable
	@Override
	public Vec3 target() {
		return fakeTarget.getBoundingBox().getCenter();
	}

	@Override
	public RandomSource random() {
		return random;
	}

		@Override
	public ItemBulletEntity prepareDanmaku(int life, Vec3 vec, DanmakuBullet type, DyeColor color) {
		ItemBulletEntity danmaku = new vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity(GDMEntities.RUNTIME_DANMAKU.get(), fakeCaster, level);
		danmaku.setPos(center());
		danmaku.setItem(type.get(color).asStack());
		danmaku.setup(4.0f, life, true, true, vec);
		bulletState(danmaku).setRetargetTarget(targetEntity());
		return danmaku;
	}

	public ItemBulletEntity prepareDanmaku(int life, Vec3 vec, DanmakuBullet type, DanmakuColor color) {
		return prepareDanmaku(life, vec, type, color.toDyeColor());
	}

	@Override
	public ItemLaserEntity prepareLaser(int life, Vec3 pos, Vec3 vec, float len, DanmakuLaser type, DyeColor color) {
		ItemLaserEntity laser = new RuntimeDanmakuLaserEntity(
				GDMEntities.RUNTIME_LASER.get(), fakeCaster, level);
		laser.setItem(type.get(color).asStack());
		laser.setup(4.0f, life, len, true, vec);
		laser.setPos(pos.subtract(0, laser.getBbHeight() / 2.0, 0));
		laser.setupLength = type.setupLength();
		return laser;
	}

	@Override
	public ShooterEntity prepareShooter(ShooterData data, SpellCard spell) {
		ShooterEntity shooter = new ShooterEntity(GDMEntities.SHOOTER.get(), level) {
			@Override
			public void shoot(SimplifiedProjectile danmaku) {
				PreviewCardHolder.this.shoot(danmaku);
			}

			@Override
			public void aiStep() {
				super.aiStep();
				if (level().isClientSide()) {
					serverAiStep();
				}
			}
		};
		shooter.setup(fakeCaster, targetEntity(), data, spell);
		return shooter;
	}

	@Override
	public vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity prepareTextDanmaku(
			int life, Vec3 pos, Vec3 dir, float size, String text, int textColor) {
		var danmaku = new vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity(
				GDMEntities.TEXT_DANMAKU.get(), fakeCaster, level);
		danmaku.configureText(text, size, textColor);
		var type = dev.xkmc.danmakuapi.init.registrate.DanmakuItems.Laser.PENCIL;
		danmaku.setup(getDamage(type), life, danmaku.length, true, dir);
		danmaku.setPos(pos.subtract(0, danmaku.getBbHeight() / 2.0, 0));
		danmaku.setupLength = type.setupLength();
		return danmaku;
	}

	@Override
	public void shoot(SimplifiedProjectile danmaku) {
		if (danmaku instanceof Entity e) {
			shoot(e);
		}
	}

	@Override
	public void shoot(ShooterEntity shooter) {
		shoot((Entity) shooter);
	}

	public void shoot(Entity danmaku) {
		if (safetyTripped) return;
		int total = localEntities.size() + pendingEntities.size();
		if (total >= maxEntityCount) {
			safetyTripped = true;
			return;
		}
		PreviewProjectileMetadata.setSourceActionIndex(danmaku, currentSpawningActionIndex);
		if (danmaku instanceof SimplifiedProjectile)
			DanmakuEntityHelper.getOrCreate(danmaku).previewFlight = true;
		if (danmaku instanceof ShooterEntity shooter) {
			shooter.setOldPosAndRot();
			shooter.yBodyRotO = shooter.yBodyRot;
			shooter.yHeadRotO = shooter.yHeadRot;
		}
		if (ticking) {
			pendingEntities.add(danmaku);
		} else {
			localEntities.add(danmaku);
		}
	}

	/** Returns true if the safety limit has been tripped and preview should pause. */
	public boolean isSafetyTripped() {
		return safetyTripped;
	}

	/** Reset the safety flag (e.g. after user clears entities or adjusts params). */
	public void resetSafety() {
		safetyTripped = false;
	}

	/** Get the current entity count safety limit. */
	public static int getMaxEntityCount() {
		return maxEntityCount;
	}

	/** Set the entity count safety limit. */
	public static void setMaxEntityCount(int limit) {
		maxEntityCount = Math.max(100, limit);
	}

	@Override
	public LivingEntity self() {
		return fakeCaster;
	}

	@Override
	public LivingEntity shooter() {
		return fakeCaster;
	}

	@Override
	public DamageSource getDanmakuDamageSource(IDanmakuEntity danmaku) {
		return DanmakuDamageTypes.danmaku(danmaku);
	}

	@Nullable
	@Override
	public Vec3 targetVelocity() {
		return targetVelocity;
	}

	public void setTargetVelocity(Vec3 velocity) {
		this.targetVelocity = velocity == null ? Vec3.ZERO : velocity;
	}

	@Nullable
	@Override
	public LivingEntity targetEntity() {
		return fakeTarget;
	}

	

	/**
	 * Tick all local entities.
	 * For SimplifiedProjectile (danmaku/laser): replicate ClientDanmakuCache.tick() exactly.
	 * For ShooterEntity: manual movement + lifetime + spell tick.
	 */
	public void tick() {
		expireYsmRenderOverride();
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationRuntime.tick(this);
		tickFakeCaster();
		// Auto-reset safety flag when entity count drops below limit
		if (safetyTripped && localEntities.size() + pendingEntities.size() < maxEntityCount) {
			safetyTripped = false;
		}
		ticking = true;
		var iterator = localEntities.iterator();
		while (iterator.hasNext()) {
			Entity e = iterator.next();

			if (e instanceof SimplifiedProjectile sp) {
				// Replicate ClientDanmakuCache.tick() behavior exactly
				sp.setOldPosAndRot();
				++sp.tickCount;
				sp.tick();
				if (!sp.isValid()) {
					// The last active tick can also be the expiry tick (including lifetime 1).
					boolean finalBeam = sp instanceof RuntimeDanmakuLaserEntity beam && beam.isFinalFlightTick();
					if (finalBeam) detectProjectileHits(sp);
					// ClientLevel never invokes terminate(). Keep natural expiry separate
					// from explicit discard/expire and run each callback once.
					if (e instanceof ItemBulletEntity bullet) bulletState(bullet).runPreviewNaturalExpiry();
					else if (e instanceof ItemLaserEntity laser && (finalBeam || !(laser instanceof RuntimeDanmakuLaserEntity))) {
						getLaserState(laser).runExpiry(this, laser, createPreviewLaserExpiryContext(
								laser, previewBeamStart(laser), laser.getDeltaMovement()));
					}
					forgetProjectile(sp);
					iterator.remove();
				}
			} else if (e instanceof ShooterEntity shooter) {
				if (!tickShooter(shooter)) {
					iterator.remove();
				}
			} else {
				e.tick();
				if (!e.isAlive() || e.isRemoved()) {
					if (e instanceof SimplifiedProjectile sp) forgetProjectile(sp);
					iterator.remove();
				}
			}
		}
		// Flush entities spawned during tick (by ShooterEntity spellCard, trail actions, etc.)
		// Must flush BEFORE releasing ticking flag so new entities are visible to hit detection
		if (!pendingEntities.isEmpty()) {
			localEntities.addAll(pendingEntities);
			pendingEntities.clear();
		}
		ticking = false;
		detectTargetHits();
	}

	private void detectTargetHits() {
		for (int i = 0, size = localEntities.size(); i < size; i++) {
			Entity entity = localEntities.get(i);
			if (!(entity instanceof SimplifiedProjectile projectile) || projectile.tickCount <= 0) continue;
			if (projectile instanceof ItemBulletEntity bullet && bulletState(bullet).isHolding()) continue;
			detectProjectileHits(projectile);
		}
		localEntities.removeIf(entity -> {
			if (entity instanceof SimplifiedProjectile projectile && !projectile.isValid()) {
				forgetProjectile(projectile);
				return true;
			}
			return false;
		});
	}

	private void detectProjectileHits(SimplifiedProjectile projectile) {
		List<PreviewHit> hits = new ArrayList<>(2);
		// Match the live projectile path: a pass-through projectile must not
		// spend time searching for a clipped endpoint.  This is especially
		// important for lasers with the default CONTINUE behavior and no hook.
		java.util.Optional<PreviewHit> blockHit = shouldProbeBlock(projectile)
				? findTargetHit(projectile, getBlockTargetCollisionBox(), PreviewTarget.HitType.BLOCK)
				: java.util.Optional.empty();
		if (projectile instanceof ItemLaserEntity laser) {
			laser.earlyTerminate = blockHit.map(hit -> Math.sqrt(hit.distanceSqr())).orElse(-1.0);
			if (laser instanceof RuntimeDanmakuLaserEntity runtimeLaser) {
				runtimeLaser.applyWallProjection(laser.earlyTerminate);
			}
		}
		if (!entityHitProjectiles.contains(projectile)) {
			findTargetHit(projectile, getEntityTargetCollisionBox(), PreviewTarget.HitType.ENTITY)
					.ifPresent(hits::add);
		}
		if (blockHit.isPresent()) {
			PreviewHit bh = blockHit.get();
			BlockContactState contact = blockContactStates.get(projectile);
			// Debounce block hit on the same contact surface within the same tick / recent contact
			boolean isSameContact = contact != null && contact.lastHitTick == projectile.tickCount && contact.lastNormal.dot(bh.normal()) > 0.9;
			if (!isSameContact) {
				hits.add(bh);
			}
		}
		hits.sort(java.util.Comparator.comparingDouble(PreviewHit::distanceSqr));
		for (PreviewHit hit : hits) {
			if (!projectile.isValid() && !(projectile instanceof RuntimeDanmakuLaserEntity beam && beam.isFinalFlightTick())) break;
			if (hit.type() == PreviewTarget.HitType.ENTITY) {
				entityHitProjectiles.add(projectile);
			} else {
				blockContactStates.put(projectile, new BlockContactState(projectile.tickCount, hit.normal()));
			}
			handlePreviewTargetHit(projectile, hit);
		}
	}

	private java.util.Optional<PreviewHit> findTargetHit(SimplifiedProjectile projectile, AABB targetBox,
												 PreviewTarget.HitType type) {
		Vec3 from;
		Vec3 to;
		java.util.Optional<Vec3> hit;
		Vec3 hitNormal = Vec3.ZERO;
		if (projectile instanceof ItemLaserEntity laser) {
			if (type == PreviewTarget.HitType.ENTITY && !laser.checkEntityHit()) {
				return java.util.Optional.empty();
			}
			if (type == PreviewTarget.HitType.ENTITY) {
				targetBox = targetBox.inflate(laser.getEffectiveHitRadius());
			}
			from = previewBeamStart(laser);
			// At expiry the visual beam has already faded. Sample the last active interval.
			float length = type == PreviewTarget.HitType.BLOCK
					? (float) laser.getLength() : laser.effectiveLength(laser.isValid() ? 0 : -1);
			to = from.add(laser.getForward().scale(length));
			if (type == PreviewTarget.HitType.BLOCK) {
				var surf = PreviewTarget.firstSurfaceIntersectionWithNormal(targetBox, from, to);
				hit = surf.map(PreviewTarget.SurfaceHit::pos);
				hitNormal = surf.map(PreviewTarget.SurfaceHit::normal).orElse(Vec3.ZERO);
			} else {
				hit = PreviewTarget.firstVolumeIntersection(targetBox, from, to);
			}
		} else {
			if (type == PreviewTarget.HitType.ENTITY) {
				targetBox = targetBox.inflate(projectile.getBbWidth() * 0.5);
			}
			// BaseProjectile sweeps from position(), while lasers use their vertical center line.
			from = new Vec3(projectile.xOld, projectile.yOld, projectile.zOld);
			to = projectile.position();
			if (type == PreviewTarget.HitType.BLOCK) {
				var surf = PreviewTarget.firstSurfaceIntersectionWithNormal(targetBox, from, to);
				hit = surf.map(PreviewTarget.SurfaceHit::pos);
				hitNormal = surf.map(PreviewTarget.SurfaceHit::normal).orElse(Vec3.ZERO);
			} else {
				hit = PreviewTarget.firstVolumeIntersection(targetBox, from, to);
			}
		}
		final Vec3 finalNormal = hitNormal;
		return hit.map(pos -> new PreviewHit(type, pos, from.distanceToSqr(pos), finalNormal));
	}

	private void handlePreviewTargetHit(SimplifiedProjectile projectile, PreviewHit hit) {
		if (hit.type() == PreviewTarget.HitType.ENTITY) {
			targetHitCount++;
		}
		DanmakuEntityHelper.ProjectileData data = DanmakuEntityHelper.get((Entity) projectile);
		var onHitAction = data == null ? null : (hit.type() == PreviewTarget.HitType.ENTITY ? data.onHitEntity : data.onHitBlock);
		var hitBehavior = data == null ? vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior.CONTINUE : (hit.type() == PreviewTarget.HitType.ENTITY ? data.hitBehaviorEntity : data.hitBehaviorBlock);
		var afterExpiry = data == null ? null : data.onExpiry;

		if (projectile instanceof ItemBulletEntity danmaku) {
			handlePreviewProjectileHook(projectile, hit, onHitAction, hitBehavior, afterExpiry);
		} else if (projectile instanceof ItemLaserEntity laser) {
			handlePreviewLaserHook(laser, hit, onHitAction, hitBehavior);
		}
	}

	private boolean shouldProbeBlock(SimplifiedProjectile projectile) {
		if (projectile instanceof ItemBulletEntity bullet) return !bulletState(bullet).isHolding();
		if (projectile instanceof ItemLaserEntity laser) {
			if (getLaserState(laser).blockPassThrough) return false;
			var data = DanmakuEntityHelper.get(laser);
			return data != null && (data.onHitBlock != null
					|| data.hitBehaviorBlock != vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior.CONTINUE);
		}
		return !(projectile instanceof dev.xkmc.fastprojectileapi.entity.BaseProjectile base)
				|| base.checkBlockHit();
	}

	private void handlePreviewLaserHook(ItemLaserEntity laser, PreviewHit hit,
			TrailAction hitAction,
			vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior behavior) {
		// A laser's hit callback is an edge-triggered hook: execute it only for
		// the first block/entity hit, even though the preview collision probe may
		// report the same overlap on every tick.  Keep a resolved CONTINUE result
		// authoritative for later overlap ticks, matching the live entity path.
		PreviewLaserState state = getLaserState(laser);
		boolean priorKeep = state.disposition == LaserHitDispositionEffect.KEEP;
		boolean priorKeepOnBlock = priorKeep
				&& state.hitType == SpellHitContext.HitType.BLOCK;
		SpellHitContext hitContext = createPreviewLaserHitContext(laser, hit);
		if (!priorKeep && hitAction != null && state.tryConsumeHitCallback()) {
			if (hitAction instanceof DataDrivenTrailAction ddta) {
				if (hit.type() == PreviewTarget.HitType.BLOCK) ddta.executeBlockHit(this, hitContext);
				else ddta.executeEntityHit(this, hitContext);
			} else {
				hitAction.execute(this, hit.position(), hitContext.incomingVelocity());
			}
		}

		LaserHitDispositionEffect effect = LaserHitDispositionEffect.from(hitContext.disposition());
		if (effect != LaserHitDispositionEffect.UNRESOLVED) {
			state.disposition = effect; state.hitType = hitContext.hitType();
			// A CONTINUE callback on a block intentionally overrides the block's
			// fallback behavior for that laser.  An entity callback does not suppress
			// clipping/expiry handling for a simultaneous wall hit.
			if (effect == LaserHitDispositionEffect.KEEP && hit.type() == PreviewTarget.HitType.BLOCK) {
				passPreviewLaserThroughBlocks(laser, state);
				return;
			}
			applyPreviewLaserDisposition(laser, hitContext, effect);
			return;
		}

		if (hit.type() == PreviewTarget.HitType.ENTITY) {
			if (priorKeep) return;
			switch (behavior) {
				case CONTINUE -> {
				}
				case DISCARD -> laser.markErased(false);
				case EXPIRE -> {
					state.runExpiry(this, laser, hitContext.callbackContext().orElseThrow().asExpiry(hit.position(), hitContext.incomingVelocity()));
					laser.markErased(false);
				}
			}
			return;
		}

		if (priorKeepOnBlock) return;
		switch (LaserBlockHitEffect.from(behavior)) {
			case PASS_THROUGH -> {
				passPreviewLaserThroughBlocks(laser, state);
			}
			case CLIP_ONLY -> {
			}
			case CLIP_AND_SUPPRESS_EXPIRY -> state.suppressExpiry();
			case CLIP_AND_RUN_EXPIRY -> state.runExpiry(this, laser, hitContext.callbackContext().orElseThrow().asExpiry(hit.position(), hitContext.incomingVelocity()));
		}
	}

	private static void passPreviewLaserThroughBlocks(ItemLaserEntity laser, PreviewLaserState state) {
		state.blockPassThrough = true;
		laser.earlyTerminate = -1;
		if (laser instanceof RuntimeDanmakuLaserEntity runtimeLaser) {
			runtimeLaser.applyWallProjection(-1);
		}
	}

	private static Vec3 previewBeamStart(ItemLaserEntity laser) {
		return laser.position().add(0, laser.getBbHeight() / 2.0, 0);
	}

	private void applyPreviewLaserDisposition(ItemLaserEntity laser, SpellHitContext hitContext,
			LaserHitDispositionEffect effect) {
		PreviewLaserState state = getLaserState(laser);
		switch (effect) {
			case KEEP, UNRESOLVED -> {
			}
			case DISCARD -> {
				state.suppressExpiry();
				laser.markErased(false);
			}
			case EXPIRE -> {
				state.runExpiry(this, laser, hitContext.callbackContext().orElseThrow().asExpiry(hitContext.hitPosition(), hitContext.incomingVelocity()));
				laser.markErased(false);
			}
		}
	}

	private SpellHitContext createPreviewLaserHitContext(ItemLaserEntity laser, PreviewHit hit) {
		Vec3 direction = laser.getForward();
		Vec3 start = previewBeamStart(laser);
		Vec3 end = start.add(direction.scale(laser.getLength()));
		Vec3 clippedEnd = !getLaserState(laser).blockPassThrough && laser.earlyTerminate >= 0
				? start.add(direction.scale(Math.min(laser.getLength(), laser.earlyTerminate))) : end;
		if (hit.type() == PreviewTarget.HitType.BLOCK) clippedEnd = hit.position();
		Vec3 movementStart = new Vec3(laser.xOld, laser.yOld + laser.getBbHeight() / 2.0, laser.zOld);
		Vec3 movementEnd = start;
		SpellHitContext.HitType type = hit.type() == PreviewTarget.HitType.BLOCK
				? SpellHitContext.HitType.BLOCK : SpellHitContext.HitType.ENTITY;
		Entity hitEntity = type == SpellHitContext.HitType.ENTITY ? targetEntity() : null;
		return SpellHitContext.laserHit(laser, type, start, laser.getDeltaMovement(),
				movementStart, movementEnd, direction, start, end, clippedEnd, hit.position(),
				hit.normal(), hitEntity);
	}

	private ProjectileCallbackContext createPreviewLaserExpiryContext(ItemLaserEntity laser,
			Vec3 position, Vec3 velocity) {
		Vec3 direction = laser.getForward();
		Vec3 start = previewBeamStart(laser);
		Vec3 end = start.add(direction.scale(laser.getLength()));
		Vec3 clippedEnd = !getLaserState(laser).blockPassThrough && laser.earlyTerminate >= 0
				? start.add(direction.scale(Math.min(laser.getLength(), laser.earlyTerminate))) : end;
		Vec3 movementStart = new Vec3(laser.xOld, laser.yOld + laser.getBbHeight() / 2.0, laser.zOld);
		var callback = ProjectileCallbackContext.laser(ProjectileCallbackContext.Kind.EXPIRY, laser,
				start, velocity, movementStart, start, direction,
				velocity.length(), start, end, clippedEnd, null, null, null);
		return callback.asExpiry(position, velocity);
	}

	private void handlePreviewProjectileHook(SimplifiedProjectile projectile, PreviewHit hit,
											 TrailAction hitAction,
											 vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior behavior,
											 TrailAction afterExpiry) {
		Vec3 from = new Vec3(projectile.xOld, projectile.yOld, projectile.zOld);
		Vec3 to = projectile.position();
		var hitCtx = new vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext(
				projectile,
				hit.type() == PreviewTarget.HitType.BLOCK ? vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext.HitType.BLOCK : vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext.HitType.ENTITY,
				from,
				hit.position(),
				to,
				hit.normal(),
				projectile.getDeltaMovement(),
				hit.type() == PreviewTarget.HitType.ENTITY ? targetEntity() : null
		);
		hitCtx.withCallbackContext(ProjectileCallbackContext.fromHit(hitCtx,
				hit.type() == PreviewTarget.HitType.BLOCK
						? ProjectileCallbackContext.Kind.HIT_BLOCK
						: ProjectileCallbackContext.Kind.HIT_ENTITY, null));

		if (hitAction != null) {
			if (hitAction instanceof DataDrivenTrailAction ddta) {
				if (hit.type() == PreviewTarget.HitType.BLOCK) {
					ddta.executeBlockHit(this, hitCtx);
				} else {
					ddta.executeEntityHit(this, hitCtx);
				}
			} else {
				hitAction.execute(this, hit.position(), hitCtx.incomingVelocity());
			}
		}

		if (hitCtx.isTerminal()) {
			applyPreviewHitDisposition(hitCtx, afterExpiry);
			return;
		}

		switch (behavior) {
		case CONTINUE -> {
			if (projectile instanceof ItemBulletEntity ide) {
				Vec3 resumePos = hit.type() == PreviewTarget.HitType.BLOCK
						? hitCtx.movementEnd()
						: ide.position();
				bulletState(ide).applyContinueState(resumePos, hitCtx.incomingVelocity());
			}
		}
			case DISCARD -> projectile.markErased(false);
			case EXPIRE -> {
				executePreviewExpiry(afterExpiry, hitCtx);
				projectile.markErased(false);
			}
		}
	}

	private void applyPreviewHitDisposition(
			vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext hitCtx,
			@Nullable TrailAction afterExpiry
	) {
		SimplifiedProjectile projectile = hitCtx.source();
		switch (hitCtx.disposition()) {
		case CONTINUE -> {
			if (projectile instanceof ItemBulletEntity ide) {
				Vec3 resumePos = hitCtx.hitType() == vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext.HitType.BLOCK
						? hitCtx.movementEnd()
						: ide.position();
				bulletState(ide).applyContinueState(resumePos, hitCtx.incomingVelocity());
			}
		}
			case EXPIRE -> {
				executePreviewExpiry(afterExpiry, hitCtx);
				projectile.markErased(false);
			}
			case DISCARD -> projectile.markErased(false);
			case HOLD -> {
				if (projectile instanceof ItemBulletEntity ide && hitCtx.deferredBody() != null) {
					Vec3 holdPos = hitCtx.hitPosition().add(hitCtx.hitNormal().normalize().scale(0.08));
					bulletState(ide).extendLifetimeForHold(hitCtx.holdTicks());
					bulletState(ide).enterHoldState(holdPos, hitCtx.incomingVelocity());
					var resume = hitCtx.holdResumeContext();
					var runtime = resume != null && resume.isUsable()
							? resume.runtime()
							: runtimeSupplier == null ? null : runtimeSupplier.get();
					if (runtime != null) {
						CardHolder resumeHolder = resume != null && resume.isUsable() ? resume.holder() : this;
						runtime.schedulePersistentDelayed(runtime.getTotalTick() + hitCtx.holdTicks(), List.of(
								new vibe.liteming.gensokyodanmaku.content.spell.action.SpellAction() {
									@Override
									public void execute(vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext ctx) {
										if (ide.isValid() && !ide.isRemoved()) {
											var releaseBody = hitCtx.beginResumeAndTakeBody();
											if (releaseBody != null) {
												var resumedCtx = new vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext(
														resume != null && resume.isUsable() ? resume.holder() : ctx.holder(),
												resume != null && resume.isUsable() ? resume.definition() : ctx.definition(),
												resume != null && resume.isUsable() ? resume.runtime() : ctx.runtime(),
												ctx.difficulty(), hitCtx, hitCtx.callbackContext().orElse(null));
												resumedCtx.executeList(releaseBody);
											}
											if (hitCtx.isTerminal()) {
												applyPreviewHitDisposition(hitCtx, afterExpiry);
											} else {
												vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior fallback = hitCtx.hitType() == vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext.HitType.BLOCK
														? bulletFallback(ide, true) : bulletFallback(ide, false);
												switch (fallback) {
													case CONTINUE -> {
														bulletState(ide).applyContinueState(hitCtx.movementEnd(), hitCtx.incomingVelocity());
													}
											case EXPIRE -> {
												bulletState(ide).clearHoldState();
												executePreviewExpiry(afterExpiry, hitCtx);
												projectile.markErased(false);
													}
														case DISCARD -> {
															bulletState(ide).clearHoldState();
															projectile.markErased(false);
														}
													}
										if (hitCtx.disposition() != vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext.HitDisposition.HOLD) {
											hitCtx.clearHoldResumeContext();
										}
											}
											}
										}
									}
						), resumeHolder, hitCtx.callbackContext().orElse(null));
					} else {
						bulletState(ide).clearHoldState();
						projectile.markErased(false);
					}
				}
			}
			case BOUNCE -> {
				if (projectile instanceof ItemBulletEntity ide) {
					var result = vibe.liteming.gensokyodanmaku.content.spell.physics.DanmakuBounceResolver.resolve(
							hitCtx.hitPosition(), hitCtx.incomingVelocity(), hitCtx.hitNormal(),
							hitCtx.bounceConfig(),
							bulletState(ide).currentBounces(), target());
					if (result.erased()) {
						bulletState(ide).clearHoldState();
						switch (bulletFallback(ide, true)) {
							case CONTINUE -> {
								bulletState(ide).applyContinueState(hitCtx.movementEnd(), hitCtx.incomingVelocity());
								return;
							}
							case EXPIRE -> {
								executePreviewExpiry(afterExpiry, hitCtx);
								projectile.markErased(false);
								return;
							}
							case DISCARD -> {
								projectile.markErased(false);
								return;
							}
						}
						projectile.markErased(false);
						return;
					}
					bulletState(ide).applyBounceState(result.newPos(), result.newVel(), result.updatedBounces());
				} else {
					Vec3 v = hitCtx.incomingVelocity();
					Vec3 normal = hitCtx.hitNormal();
					if (normal.lengthSqr() > 1e-4) {
						double dot = v.dot(normal);
						projectile.setDeltaMovement(v.subtract(normal.scale(2 * dot)));
						projectile.setPos(hitCtx.hitPosition().add(normal.scale(0.08)));
					} else {
						projectile.setDeltaMovement(new Vec3(-v.x, v.y, -v.z));
					}
				}
			}
			case UNRESOLVED -> projectile.markErased(false);
		}
	}

	private void executePreviewExpiry(
			@Nullable TrailAction afterExpiry,
			SpellHitContext hitContext) {
		if (afterExpiry == null) return;
		if (afterExpiry instanceof DataDrivenTrailAction ddta) {
			ProjectileCallbackContext hitCallback = hitContext.callbackContext().orElseGet(() ->
					ProjectileCallbackContext.fromHit(hitContext,
							hitContext.hitType() == SpellHitContext.HitType.BLOCK
									? ProjectileCallbackContext.Kind.HIT_BLOCK
									: ProjectileCallbackContext.Kind.HIT_ENTITY, null));
			ddta.execute(this,
					hitCallback.asExpiry(hitContext.hitPosition(), hitContext.incomingVelocity()));
		} else {
			afterExpiry.execute(this, hitContext.hitPosition(), hitContext.incomingVelocity());
		}
	}

	private record PreviewHit(PreviewTarget.HitType type, Vec3 position, double distanceSqr, Vec3 normal) {
	}

	private boolean tickShooter(ShooterEntity shooter) {
		int lifetime = Math.max(1, shooter.lifetime());
		if (shooter.tickCount >= lifetime) {
			shooter.discard();
			return false;
		}

		try {
			shooter.setOldPosAndRot();
			shooter.yBodyRotO = shooter.yBodyRot;
			shooter.yHeadRotO = shooter.yHeadRot;
			// tick() handles movement, aiStep(), and serverAiStep() (via our override)
			int beforeTick = shooter.tickCount;
			shooter.tick();
			if (shooter.tickCount == beforeTick) {
				++shooter.tickCount;
			}
		} catch (Exception ignored) {
			shooter.discard();
			return false;
		}
		if (shooter.tickCount >= lifetime) {
			shooter.discard();
			return false;
		}
		return shooter.isAlive() && !shooter.isRemoved();
	}

	public List<Entity> getLocalEntities() {
		return localEntities;
	}

	public int getEntityCount() {
		return localEntities.size();
	}

	public void clear() {
		ysmSignals = YsmPresentationSignals.EMPTY;
		localEntities.clear();
		pendingEntities.clear();
		entityHitProjectiles.clear();
		blockContactStates.clear();
		laserStates.clear();
		safetyTripped = false;
		targetVelocity = Vec3.ZERO;
		clearPreviewSpellCircle();
	}

	public int getTargetHitCount() {
		return targetHitCount;
	}

	public void resetTargetHitCount() {
		targetHitCount = 0;
	}

	public void setTargetDistance(float distance) {
		Vec3 dir = forward();
		setTargetCenter(center().add(dir.scale(distance)));
	}

	/** Editor-facing target coordinate. Always the center of the collision box. */
	public void setTargetCenter(Vec3 pos) {
		Vec3 prev = getTargetCenter();
		setEntityCenter(fakeTarget, pos);
		// Maintain velocity by finite difference unless explicitly set the same tick by pilot
		this.targetVelocity = pos.subtract(prev);
	}

	public void setTargetFacing(Vec3 facing) {
		if (facing == null || facing.lengthSqr() < 1.0e-12) return;
		Vec3 normalized = facing.normalize();
		double horizontal = normalized.horizontalDistance();
		float pitch = (float) Math.toDegrees(-Math.atan2(normalized.y, horizontal));
		float yaw = (float) Math.toDegrees(Math.atan2(-normalized.x, normalized.z));
		fakeTarget.setXRot(pitch);
		fakeTarget.setYRot(yaw);
		fakeTarget.xRotO = pitch;
		fakeTarget.yRotO = yaw;
		fakeTarget.yHeadRot = yaw;
		fakeTarget.yHeadRotO = yaw;
	}

	public Vec3 getTargetFacing() {
		return fakeTarget.getLookAngle();
	}

	/** Set feet position and velocity together (pilot path - avoids double-diff). */
	public void setTargetFeetPosAndVelocity(Vec3 pos, Vec3 velocity) {
		fakeTarget.setPos(pos);
		this.targetVelocity = velocity == null ? Vec3.ZERO : velocity;
	}

	/** Internal pilot coordinate. Minecraft entity positions are bottom-center. */
	public Vec3 getTargetFeetPos() {
		return fakeTarget.position();
	}

	public Vec3 getTargetCenter() {
		return fakeTarget.getBoundingBox().getCenter();
	}

	public Vec3 getCasterCenter() {
		return fakeCaster.getBoundingBox().getCenter();
	}

	public void setCasterCenter(Vec3 pos) {
		setEntityCenter(fakeCaster, pos);
	}

	private static void setEntityCenter(Entity entity, Vec3 center) {
		entity.setPos(center.x, center.y - entity.getBbHeight() * 0.5, center.z);
	}

	public AABB getEntityTargetCollisionBox() {
		return fakeTarget.getBoundingBox().inflate(0.3);
	}

	public AABB getBlockTargetCollisionBox() {
		return PreviewTarget.boxAt(blockTargetPos, targetBoxSize);
	}

	public void setCasterHealth(float ratio) {
		float maxHealth = fakeCaster.getMaxHealth();
		fakeCaster.setHealth(maxHealth * Math.max(0.01f, ratio));
	}

	public ArmorStand getFakeCaster() {
		return fakeCaster;
	}

	public ArmorStand getFakeTarget() {
		return fakeTarget;
	}

	public void setPreviewSpellCircle(ResourceLocation circle, float size) {
		previewSpellCircleOverride = true;
		previewSpellCircleVisible = true;
		previewSpellCircle = circle;
		previewSpellCircleSize = sanitizePreviewSpellCircleSize(size);
	}

	public void hidePreviewSpellCircle() {
		previewSpellCircleOverride = true;
		previewSpellCircleVisible = false;
		previewSpellCircle = null;
		previewSpellCircleSize = 1.0f;
	}

	public void clearPreviewSpellCircle() {
		previewSpellCircleOverride = false;
		previewSpellCircleVisible = false;
		previewSpellCircle = null;
		previewSpellCircleSize = 1.0f;
	}

	private boolean shouldShowPreviewSpellCircle() {
		return previewSpellCircleOverride && previewSpellCircleVisible && previewSpellCircle != null;
	}

	@Nullable
	private ResourceLocation getPreviewSpellCircle() {
		return shouldShowPreviewSpellCircle() ? previewSpellCircle : null;
	}

	private float getPreviewSpellCircleSize() {
		return shouldShowPreviewSpellCircle() ? previewSpellCircleSize : 0.0f;
	}

	private static float sanitizePreviewSpellCircleSize(float size) {
		if (!Float.isFinite(size)) {
			return 1.0f;
		}
		return Math.max(0.0f, Math.min(64.0f, size));
	}

	public void setPreviewYsmBinding(String model, String texture) {
		previewModel = YsmRenderOverrideTarget.normalizeYsmOverride(model);
		previewTexture = texture == null || texture.isBlank() ? "default" : texture;
	}

	@Override
	public long getYsmPresentationTime() {
		return fakeCaster.tickCount;
	}

	@Override
	public YsmPresentationSignals getYsmSignals() { return ysmSignals; }

	@Override
	public void setYsmSignals(YsmPresentationSignals signals) { ysmSignals = signals; }

	/** Advances only the isolated model clock; no spell, damage, AI or world ticks. */
	public void tickModelPreview() {
		fakeCaster.tickCount++;
		var state = ysmSignals.state();
		boolean walking = state == vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals.Trigger.WALK;
		boolean flying = state == vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals.Trigger.FLY;
		boolean sitting = state == vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals.Trigger.SIT;
		boolean swimming = state == vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals.Trigger.SWIM;
		if (sitting && !fakeCaster.isPassenger()) {
			// Keep the invisible vehicle at the existing preview origin; mounting must not move the model up.
			fakeVehicle.setPos(fakeCaster.position());
			fakeCaster.startRiding(fakeVehicle, true);
		}
		else if (!sitting && fakeCaster.isPassenger()) fakeCaster.stopRiding();
		fakeCaster.setSwimming(swimming);
		fakeCaster.setPose(swimming ? Pose.SWIMMING : Pose.STANDING);
		fakeCaster.setOnGround(!flying && !swimming && state != vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals.Trigger.FALLING);
		fakeCaster.setNoGravity(flying);
		// The native movement controller and Molang read more than the YH trigger:
		// provide real movement inputs on this isolated entity, without ticking AI/world physics.
		Vec3 motion = walking ? Vec3.directionFromRotation(0, fakeCaster.getYRot()).scale(0.2) : Vec3.ZERO;
		fakeCaster.setOldPosAndRot();
		fakeCaster.setDeltaMovement(motion);
		fakeCaster.setPos(fakeCaster.position().add(motion));
		fakeCaster.walkAnimation.update(walking ? 0.8f : 0, 0.4f);
	}

	@Override
	public boolean canMutateYsmPresentation() {
		return true; // Isolated editor simulation, never a world entity.
	}

	@Override
	public void setYsmRenderOverride(String modelId, String textureName, String animationHint, int duration, String clearTarget) {
		String model = YsmRenderOverrideTarget.normalizeYsmOverride(modelId);
		String texture = YsmRenderOverrideTarget.normalizeYsmOverride(textureName);
		String animation = YsmRenderOverrideTarget.normalizeYsmOverride(animationHint);
		if (!model.isBlank()) {
			ysmModelOverride = model;
		}
		if (!texture.isBlank()) {
			ysmTextureOverride = texture;
		}
		if (!animation.isBlank()) {
			ysmAnimationOverride = animation;
		}
		int changedMask = YsmRenderOverrideTarget.changedMask(model, texture, animation);
		updateYsmFieldExpirations(changedMask, YsmRenderOverrideTarget.clearMask(clearTarget, changedMask), duration);
	}

	@Override
	public void clearYsmRenderOverride(String target) {
		clearYsmRenderOverride(YsmRenderOverrideTarget.clearMask(target, YSM_CLEAR_ALL));
	}

	private void clearYsmRenderOverride(int mask) {
		if ((mask & YSM_CLEAR_MODEL) != 0) {
			ysmModelOverride = "";
			ysmModelOverrideUntil = 0;
		}
		if ((mask & YSM_CLEAR_TEXTURE) != 0) {
			ysmTextureOverride = "";
			ysmTextureOverrideUntil = 0;
		}
		if ((mask & YSM_CLEAR_ANIMATION) != 0) {
			ysmAnimationOverride = "";
			ysmAnimationOverrideUntil = 0;
		}
	}

	private void tickFakeCaster() {
		fakeCaster.setOldPosAndRot();
		fakeCaster.yBodyRotO = fakeCaster.yBodyRot;
		fakeCaster.yHeadRotO = fakeCaster.yHeadRot;
		syncFakeCasterFacing();
		fakeCaster.setOnGround(!hasYsmAnimationToken("fly"));
		fakeCaster.walkAnimation.update(hasYsmAnimationToken("walk") ? 0.8f : 0.0f, 0.4f);
		++fakeCaster.tickCount;
	}

	public void syncFakeCasterFacing() {
		Vec3 look = getCasterLookDirection();
		float yaw = getYawFromDirection(look, fakeCaster.getYRot());
		float pitch = getPitchFromDirection(look, fakeCaster.getXRot());
		if (fakeCaster.tickCount <= 0) {
			fakeCaster.yRotO = yaw;
			fakeCaster.xRotO = pitch;
			fakeCaster.yBodyRotO = yaw;
			fakeCaster.yHeadRotO = yaw;
		}
		fakeCaster.setYRot(yaw);
		fakeCaster.setXRot(pitch);
		fakeCaster.yBodyRot = yaw;
		fakeCaster.yHeadRot = yaw;
	}

	private Vec3 getCasterLookDirection() {
		Vec3 target = target();
		if (target != null) {
			Vec3 dir = target.subtract(center());
			if (dir.lengthSqr() > 1.0E-8) {
				return dir.normalize();
			}
		}
		return forward();
	}

	private static float getYawFromDirection(Vec3 dir, float fallback) {
		if (dir.horizontalDistanceSqr() < 1.0E-8) {
			return fallback;
		}
		return (float) -(Mth.atan2(dir.x, dir.z) * Mth.RAD_TO_DEG);
	}

	private static float getPitchFromDirection(Vec3 dir, float fallback) {
		double horizontal = dir.horizontalDistance();
		if (horizontal < 1.0E-8 && Math.abs(dir.y) < 1.0E-8) {
			return fallback;
		}
		return Mth.clamp((float) -(Mth.atan2(dir.y, horizontal) * Mth.RAD_TO_DEG), -90.0F, 90.0F);
	}

	@Override
	public boolean hasYsmRenderOverride() {
		return !getYsmModelOverride().isBlank() ||
				!getYsmTextureOverride().isBlank() ||
				!getYsmAnimationOverride().isBlank();
	}

	@Override
	public String getYsmModelOverride() {
		return hasActiveYsmField(ysmModelOverride, ysmModelOverrideUntil) ? ysmModelOverride : previewModel;
	}

	@Override
	public String getYsmTextureOverride() {
		return hasActiveYsmField(ysmTextureOverride, ysmTextureOverrideUntil) ? ysmTextureOverride :
				hasActiveYsmField(ysmModelOverride, ysmModelOverrideUntil) ? "default" : previewModel.isEmpty() ? "" : previewTexture;
	}

	@Override
	public String getYsmAnimationOverride() {
		return hasActiveYsmField(ysmAnimationOverride, ysmAnimationOverrideUntil) ? ysmAnimationOverride : "";
	}

	@Override
	public int getYsmOverrideTicksRemaining() {
		int remaining = 0;
		remaining = mergeYsmRemaining(remaining, ysmModelOverrideUntil);
		remaining = mergeYsmRemaining(remaining, ysmTextureOverrideUntil);
		remaining = mergeYsmRemaining(remaining, ysmAnimationOverrideUntil);
		return remaining;
	}

	@Override
	public String describeYsmRenderOverride() {
		if (!hasYsmRenderOverride()) {
			return "none";
		}
		return "model=" + displayYsmOverride(ysmModelOverride, ysmModelOverrideUntil) +
				", texture=" + displayYsmOverride(ysmTextureOverride, ysmTextureOverrideUntil) +
				", animation=" + displayYsmOverride(ysmAnimationOverride, ysmAnimationOverrideUntil);
	}

	public boolean hasYsmAnimationToken(String expected) {
		for (String token : getYsmAnimationOverride().split("[,;|\\s]+")) {
			int equals = token.indexOf('=');
			String key = equals >= 0 ? token.substring(0, equals) : token;
			if (expected.equals(key.trim())) {
				return true;
			}
		}
		return false;
	}

	private boolean hasActiveYsmField(String value, int until) {
		return !value.isBlank() && !isYsmFieldExpired(until);
	}

	private boolean isYsmFieldExpired(int until) {
		return until > 0 && fakeCaster.tickCount >= until;
	}

	private int mergeYsmRemaining(int current, int until) {
		if (until <= fakeCaster.tickCount) {
			return current;
		}
		int remaining = until - fakeCaster.tickCount;
		return current <= 0 ? remaining : Math.min(current, remaining);
	}

	private String displayYsmOverride(String value, int until) {
		if (value.isBlank()) {
			return "(keep)";
		}
		return until > 0 && fakeCaster.tickCount < until ? value + " (" + (until - fakeCaster.tickCount) + "t)" : value;
	}

	private void updateYsmFieldExpirations(int changedMask, int expireMask, int duration) {
		int until = duration > 0 ? fakeCaster.tickCount + duration : 0;
		if ((changedMask & YSM_CLEAR_MODEL) != 0 || (expireMask & YSM_CLEAR_MODEL) != 0) {
			ysmModelOverrideUntil = (expireMask & YSM_CLEAR_MODEL) != 0 ? until : 0;
		}
		if ((changedMask & YSM_CLEAR_TEXTURE) != 0 || (expireMask & YSM_CLEAR_TEXTURE) != 0) {
			ysmTextureOverrideUntil = (expireMask & YSM_CLEAR_TEXTURE) != 0 ? until : 0;
		}
		if ((changedMask & YSM_CLEAR_ANIMATION) != 0 || (expireMask & YSM_CLEAR_ANIMATION) != 0) {
			ysmAnimationOverrideUntil = (expireMask & YSM_CLEAR_ANIMATION) != 0 ? until : 0;
		}
	}

	private void expireYsmRenderOverride() {
		int mask = 0;
		if (isYsmFieldExpired(ysmModelOverrideUntil)) {
			mask |= YSM_CLEAR_MODEL;
		}
		if (isYsmFieldExpired(ysmTextureOverrideUntil)) {
			mask |= YSM_CLEAR_TEXTURE;
		}
		if (isYsmFieldExpired(ysmAnimationOverrideUntil)) {
			mask |= YSM_CLEAR_ANIMATION;
		}
		if (mask != 0) {
			clearYsmRenderOverride(mask);
		}
	}

	// --- Target property simulation ---

	public void setTargetOnGround(boolean onGround) { this.targetOnGround = onGround; }
	public boolean isTargetOnGround() { return targetOnGround; }

	public void setTargetHealthRatio(float ratio) { this.targetHealthRatio = ratio; }
	public float getTargetHealthRatio() { return targetHealthRatio; }

	public void setTargetFlying(boolean flying) { this.targetFlying = flying; }
	public boolean isTargetFlying() { return targetFlying; }

	public void setTargetFallFlying(boolean fallFlying) { this.targetFallFlying = fallFlying; }
	public boolean isTargetFallFlying() { return targetFallFlying; }

	public void setCasterPower(double power) { casterPower = Mth.clamp(power, 0, GrazeHelper.getMaximumPowerLevel()); }
	public double casterPower() { return casterPower; }

	public void setBlockTargetPos(Vec3 pos) {
		blockTargetPos = pos == null ? Vec3.ZERO : pos;
		PreviewTarget.rememberBoxPos(blockTargetPos);
		blockContactStates.clear();
	}
	public Vec3 getBlockTargetPos() { return blockTargetPos; }

	public void setTargetBoxSize(Vec3 size) {
		targetBoxSize = PreviewTarget.sanitizeSize(size);
		PreviewTarget.rememberBoxSize(targetBoxSize);
		blockContactStates.clear();
	}
	public Vec3 getTargetBoxSize() { return targetBoxSize; }

	public void setOnSpellSwitch(BiConsumer<SpellDefinition, Boolean> callback) { this.onSpellSwitch = callback; }
	public void setOnPhaseSwitch(BiConsumer<ResourceLocation, Boolean> callback) { this.onPhaseSwitch = callback; }

	public void setPreviewActionIds(java.util.Map<SpellAction, Integer> ids) {
		previewActionIds.clear();
		previewActionIds.putAll(ids);
	}

	public int beginPreviewAction(SpellAction action) {
		int previous = currentSpawningActionIndex;
		Integer id = previewActionIds.get(action);
		if (id != null) currentSpawningActionIndex = id;
		return previous;
	}

	public void restorePreviewAction(int previous) { currentSpawningActionIndex = previous; }
	public void setCurrentSpawningActionIndex(int index) { this.currentSpawningActionIndex = index; }
	public int getCurrentSpawningActionIndex() { return currentSpawningActionIndex; }
	public void setHighlightedActionIndex(int index) { this.highlightedActionIndex = index; }
	public int getHighlightedActionIndex() { return highlightedActionIndex; }
	public boolean switchSpell(SpellDefinition definition, boolean clearScreen) {
		if (onSpellSwitch == null) {
			return false;
		}
		onSpellSwitch.accept(definition, clearScreen);
		return true;
	}
	public boolean switchPhase(ResourceLocation phaseId, boolean clearScreen) {
		if (onPhaseSwitch == null) {
			return false;
		}
		onPhaseSwitch.accept(phaseId, clearScreen);
		return true;
	}

	/**
	 * A fake caster entity that implements CardHolder, so that danmaku
	 * using {@code getOwner() instanceof CardHolder} checks (AttachedMover,
	 * terminate trail actions, damage source) will work correctly in preview.
	 */
	static class FakeCasterEntity extends ArmorStand implements LivingCardHolder, SpellCircleHolder, YsmRenderOverrideTarget {

		@Override
		public LivingEntity shooter() { return this; }


		private final PreviewCardHolder holder;

		FakeCasterEntity(Level level, PreviewCardHolder holder) {
			super(EntityType.ARMOR_STAND, level);
			this.holder = holder;
		}

		@Override public void setYsmRenderOverride(String model, String texture, String animation, int duration, String clear) { holder.setYsmRenderOverride(model, texture, animation, duration, clear); }
		@Override public void clearYsmRenderOverride(String target) { holder.clearYsmRenderOverride(target); }
		@Override public boolean hasYsmRenderOverride() { return holder.hasYsmRenderOverride(); }
		@Override public String getYsmModelOverride() { return holder.getYsmModelOverride(); }
		@Override public String getYsmTextureOverride() { return holder.getYsmTextureOverride(); }
		@Override public String getYsmAnimationOverride() { return holder.getYsmAnimationOverride(); }
		@Override public int getYsmOverrideTicksRemaining() { return holder.getYsmOverrideTicksRemaining(); }
		@Override public String describeYsmRenderOverride() { return holder.describeYsmRenderOverride(); }
		@Override public long getYsmPresentationTime() { return holder.getYsmPresentationTime(); }
		@Override public YsmPresentationSignals getYsmSignals() { return holder.getYsmSignals(); }
		@Override public void setYsmSignals(YsmPresentationSignals value) { holder.setYsmSignals(value); }
		@Override public boolean canMutateYsmPresentation() { return true; }

		@Override
		public Vec3 center() {
			return holder.center();
		}

		@Override
		public Vec3 forward() {
			return holder.forward();
		}

		@Nullable
		@Override
		public Vec3 target() {
			return holder.target();
		}

		@Override
		public RandomSource random() {
			return holder.random();
		}

		@Override
		public ItemBulletEntity prepareDanmaku(int life, Vec3 vec, DanmakuBullet type, DyeColor color) {
			return holder.prepareDanmaku(life, vec, type, color);
		}

		@Override
		public ItemLaserEntity prepareLaser(int life, Vec3 pos, Vec3 vec, float len, DanmakuLaser type, DyeColor color) {
			return holder.prepareLaser(life, pos, vec, len, type, color);
		}

		@Override
		public vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity prepareTextDanmaku(
				int life, Vec3 pos, Vec3 dir, float size, String text, int textColor) {
			return holder.prepareTextDanmaku(life, pos, dir, size, text, textColor);
		}

		@Override
		public void shoot(SimplifiedProjectile danmaku) {
			holder.shoot(danmaku);
		}

		@Override
		public LivingEntity self() {
			return this;
		}

		public double casterPower() {
			return holder.casterPower();
		}

		@Override
		public boolean shouldShowSpellCircle() {
			return holder.shouldShowPreviewSpellCircle();
		}

		@Nullable
		@Override
		public ResourceLocation getSpellCircle() {
			return holder.getPreviewSpellCircle();
		}

		@Override
		public float getCircleSize(float pTick) {
			return holder.getPreviewSpellCircleSize();
		}

		public DamageSource getDanmakuDamageSource(IDanmakuEntity danmaku) {
			return holder.getDanmakuDamageSource(danmaku);
		}

		@Nullable
		@Override
		public Vec3 targetVelocity() {
			return holder.targetVelocity();
		}

		@Nullable
		@Override
		public LivingEntity targetEntity() {
			return holder.targetEntity();
		}

		
	}
}
