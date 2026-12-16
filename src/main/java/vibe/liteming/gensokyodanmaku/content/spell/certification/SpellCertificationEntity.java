package vibe.liteming.gensokyodanmaku.content.spell.certification;

import dev.xkmc.fastprojectileapi.collision.UserCacheHolder;
import dev.xkmc.fastprojectileapi.entity.EntityCachingUser;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.init.data.DanmakuDamageTypes;
import vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.VirtualDanmakuHolder;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationClientHandler;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntime;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntimeHost;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

@dev.xkmc.l2serial.serialization.marker.SerialClass
public class SpellCertificationEntity extends ShooterEntity implements SpellRuntimeHost, EntityCachingUser {
	private static final int DEFEAT_ANIMATION_TICKS = 20;
	private static final int FALL_ANIMATION_MIN_TICKS = 6;

	public static AttributeSupplier.Builder createAttributes() {
		return ShooterEntity.createAttributes();
	}


	@Nullable
	private UUID authorId;
	@Nullable
	private CertificationController controller;
	private final VirtualDanmakuHolder danmakuHolder = new VirtualDanmakuHolder();
	private int defeatPhaseTicks;
	@Nullable
	private Float spellHealth;
	private int spellHealthMaximum;
	private YsmPresentationSignals.Trigger defeatPhase = YsmPresentationSignals.Trigger.IDLE;

	public SpellCertificationEntity(EntityType<? extends ShooterEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setInvisible(true);
	}

	@Override
	public net.minecraft.resources.ResourceLocation getSpellCircle() {
		return vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.loc("boss");
	}

	@Override
	public boolean isInvisible() {
		return true;
	}

	@Override
	public int lifetime() {
		// The certification controller owns the lifecycle; ShooterEntity's default
		// projectile lifetime would otherwise discard a long trial after 100 ticks.
		return Integer.MAX_VALUE;
	}

	@Override
	protected void projectileMove() {
		// The server controller owns movement. BaseHealthEntity bypasses
		// LivingEntity.aiStep, so consume its network lerp targets explicitly
		// on the client instead of integrating a second projectile velocity.
		if (!level().isClientSide()) return;
		if (lerpSteps > 0) {
			lerpPositionAndRotationStep(lerpSteps, lerpX, lerpY, lerpZ, lerpYRot, lerpXRot);
			lerpSteps--;
		}
		if (lerpHeadSteps > 0) {
			lerpHeadRotationStep(lerpHeadSteps, lerpYHeadRot);
			lerpHeadSteps--;
		}
	}

	@Override
	public void knockback(double strength, double dx, double dz) {
	}

	public void initCertification(ServerPlayer author, SpellDefinition definition, String definitionHash,
								  CertificationQuote quote,
								  long movementSeed, boolean timeoutCompletes) {
		this.authorId = author.getUUID();
		this.controller = new CertificationController(this, author, definition, definitionHash, quote,
				movementSeed, timeoutCompletes);
	}

	@Nullable
	public CertificationController controller() {
		return controller;
	}

	@Nullable
	public UUID authorId() {
		return authorId;
	}

	public SpellRuntime spellRuntime;
	public static class TargetSet extends java.util.HashSet<net.minecraft.world.entity.LivingEntity> {
		@Override
		public boolean remove(Object o) {
			if (o instanceof java.util.UUID uuid) {
				return removeIf(e -> e.getUUID().equals(uuid));
			}
			return super.remove(o);
		}
	}
	public final TargetSet targets = new TargetSet();

	public void setSpellRuntime(vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntime runtime) {
		this.spellRuntime = runtime;
	}

	public SpellRuntime getSpellRuntime() {
		return this.spellRuntime;
	}

	public void eraseAllDanmaku(@Nullable LivingEntity target) {
		danmakuHolder.erase(this, target instanceof Player player ? player : null);
	}


	public record DanmakuHolderShim(SpellCertificationEntity entity) {
		public int activeProjectileCount() {
			return entity.danmakuHolder.activeProjectileCount();
		}
		public void clearSentQueue() {
			entity.danmakuHolder.clearSentQueue();
		}
	}

	public DanmakuHolderShim getDanmakuHolder() {
		return new DanmakuHolderShim(this);
	}

	/** Snapshot used by server-side danmaku integrations such as camera capture. */
	public java.util.List<SimplifiedProjectile> captureSnapshot() {
		return danmakuHolder.snapshot();
	}

	/** Erases one projectile selected from a previously captured frame. */
	public boolean eraseCaptured(SimplifiedProjectile projectile) {
		return danmakuHolder.eraseProjectile(this, projectile, true);
	}

	@Nullable
	public net.minecraft.resources.ResourceLocation getSpellDefinitionId() {
		return spellRuntime == null ? null : spellRuntime.getDefinition().id;
	}

	public void beginDanmakuDefeat() {
		if (level().isClientSide()) return;
		defeatPhase = YsmPresentationSignals.Trigger.DEFEAT;
		defeatPhaseTicks = 0;
		long now = level().getGameTime();
		setYsmSignals(getYsmSignals().advance(defeatPhase, false, now)
				.withCombatMode(YsmPresentationSignals.CombatMode.NONE, now));
	}

	public boolean defeatPresentationComplete() {
		return defeatPhase == YsmPresentationSignals.Trigger.PRONE;
	}

	private void tickDefeatPresentation() {
		if (defeatPhase == YsmPresentationSignals.Trigger.IDLE
				|| defeatPhase == YsmPresentationSignals.Trigger.PRONE) return;
		defeatPhaseTicks++;
		int limit = defeatPhase == YsmPresentationSignals.Trigger.DEFEAT
				? DEFEAT_ANIMATION_TICKS : FALL_ANIMATION_MIN_TICKS;
		if (defeatPhaseTicks < limit) return;
		defeatPhase = defeatPhase == YsmPresentationSignals.Trigger.DEFEAT
				? YsmPresentationSignals.Trigger.FALLING : YsmPresentationSignals.Trigger.PRONE;
		defeatPhaseTicks = 0;
		setYsmSignals(getYsmSignals().advance(defeatPhase, false, level().getGameTime()));
	}

	public void applySpellMovement() {
		if (controller != null && spellRuntime != null) {
			controller.applySpellMovement(this, spellRuntime.getMovementDirective());
		}
	}


	public boolean shouldTickSpell() {
		return controller != null && controller.isActive();
	}

	public boolean shouldShowSpellCircle() {
		if (level().isClientSide()) {
			var state = CertificationClientHandler.getState(getId());
			return state != null && state.active();
		}
		if (controller == null) {
			return false;
		}
		return controller.state() == CertificationState.PREPARE || controller.state() == CertificationState.ACTIVE;
	}

	public boolean shouldHurt(LivingEntity target) {
		return target instanceof ServerPlayer p && p.getUUID().equals(authorId);
	}

	private boolean isOwnedByAuthor(DamageSource source) {
		var direct = source.getDirectEntity();
		var owner = direct instanceof net.minecraft.world.entity.projectile.Projectile projectile
				? projectile.getOwner() : null;
		return controller != null && CertificationContactGateway.caster(owner != null ? owner : source.getEntity())
				== controller.author();
	}

	@Override
	protected void actuallyHurt(DamageSource source, float amount) {
		if (level().isClientSide || controller == null || !controller.canBeBroken()
				|| !isDanmakuDamage(source) || !isOwnedByAuthor(source)) {
			return;
		}
		if (controller.state() != CertificationState.ACTIVE) {
			return;
		}
		if (spellRuntime != null) {
			spellRuntime.hurt(this, source, amount);
		}
		float remaining = this.getHealth() - amount;
		if (remaining > 0) {
			this.setHealth(remaining);
			return;
		}
		if (spellRuntime != null) {
			boolean next = spellRuntime.hasSpellBreakTarget();
			if (spellRuntime.triggerSpellHealthBreak(this, source)) return;
			if (next) {
				controller.onTransitionFailed();
				return;
			}
		}
		controller.onSpellBroken();
	}

	private static boolean isDanmakuDamage(DamageSource source) {
		return source.getDirectEntity() instanceof IDanmakuEntity || source.is(DanmakuDamageTypes.DANMAKU_TYPE);
	}

	@Override
	public void initializeSpellHealth(int maxHealth) {
		spellHealthMaximum = Math.max(1, maxHealth);
		spellHealth = (float) spellHealthMaximum;
		super.setHealth(Math.min(spellHealth, getMaxHealth()));
	}

	@Override
	public float getHealth() {
		return spellHealth == null ? super.getHealth() : spellHealth;
	}

	@Override
	public void setHealth(float health) {
		if (!Float.isFinite(health)) return;
		if (spellHealth == null) {
			super.setHealth(health);
			return;
		}
		spellHealth = Math.max(0, Math.min(health, spellHealthMaximum));
		// Like YH CombatProgress, DATA_HEALTH_ID is only a bounded projection.
		super.setHealth(Math.min(spellHealth, getMaxHealth()));
	}

	int spellHealthMaximum() {
		return spellHealth == null ? (int) getMaxHealth() : spellHealthMaximum;
	}

	public void spellHealthTransitionFailed() {
		if (controller != null) controller.onTransitionFailed();
	}

	@Override
	public boolean spellHealthTimeoutEndsFight() {
		return controller != null && controller.canBeBroken();
	}

	public void settleSpellHealthTimeout() {
		if (controller != null) controller.onSpellTimeout();
	}

	@Override
	public void die(DamageSource source) {
	}

	@Override
	public void aiStep() {
		if (!level().isClientSide() && controller != null) {
			controller.tick(this);
			tickDefeatPresentation();
			if (controller.isActive() && spellRuntime != null && !spellRuntime.isFinished()) {
				spellRuntime.tick(this);
				applySpellMovement();
			}
			controller.syncDisplayItem(this);
			if (controller.isActive() || !danmakuHolder.isEmpty()) {
				danmakuHolder.tickDanmaku(this, targetEntity());
			}
		}
		super.aiStep();
	}

	@Override
	public void shoot(SimplifiedProjectile danmaku) {
		if (isRemoved() || level().isClientSide()) {
			danmaku.markErased(true);
			return;
		}
		if (danmaku instanceof net.minecraft.world.entity.Entity entity) {
			if (!danmakuHolder.shoot(entity)) {
				super.shoot(danmaku);
			}
		} else {
			super.shoot(danmaku);
		}
	}

	@Override
	public int activeDanmakuCount() {
		return danmakuHolder.activeProjectileCount();
	}

	@Override
	public UserCacheHolder entityCache() {
		return danmakuHolder.entityCache();
	}

	@Override
	public void eraseDanmaku(@Nullable Player player) {
		danmakuHolder.erase(this, player);
	}

	@Override
	public void syncSpellState() {
		// CertificationStateToClient is sent by CertificationController.syncState().
	}

	@Override
	public boolean isBossHost() {
		return true;
	}

	@Override
	public @Nullable LivingEntity owner() {
		return this;
	}

	@Override
	public @Nullable LivingEntity targetEntity() {
		for (LivingEntity target : targets) {
			if (target != null && target.isAlive() && !target.isRemoved()) return target;
		}
		return null;
	}

	@Override
	public float getDamage() {
		return super.getDamage();
	}

	public boolean shouldBeSaved() {
		return false;
	}

	public boolean isPersistenceRequired() {
		return false;
	}

	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	public void remove(RemovalReason reason) {
		if (!level().isClientSide && controller != null && !isRemoved()) {
			controller.abortIfUnfinished();
		}
		super.remove(reason);
	}
}
