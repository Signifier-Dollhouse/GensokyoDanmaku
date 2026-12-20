package vibe.liteming.gensokyodanmaku.content.spell.runtime;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.fastprojectileapi.entity.EntityCachingUser;
import dev.xkmc.fastprojectileapi.collision.UserCacheHolder;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.VirtualDanmakuHolder;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuDeathMode;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuDeathModeHolder;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RetainedDanmakuOwner;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.compat.stg.event.StgCombatEvent;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.capability.PvpDanmakuStatusToClient;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

public class MobSpellDriver implements SpellRuntimeHost, EntityCachingUser, DanmakuDeathModeHolder {

	private final LivingEntity host;
	private SpellDefinition definition;
	private SpellRuntime runtime;
	private final VirtualDanmakuHolder danmakuHolder = new VirtualDanmakuHolder();
	private int spellTickCount = 0;
	private boolean active = true;
	@Nullable
	private ServerPlayer combatTarget;
	@Nullable
	private UUID activeTargetId;
	private boolean ownsCombatSession;
	private float spellHealth;
	private DanmakuDeathMode deathMode = DanmakuDeathMode.CLEAR;
	@Nullable private EntitySpellProxyEntity drainingProxy;
	private boolean deathHandled;
	@Nullable private LivingEntity retaliationTarget;
	private boolean controllingAi;

	@Override
	public DanmakuDeathMode getDanmakuDeathMode() { return deathMode; }

	@Override
	public void setDanmakuDeathMode(DanmakuDeathMode mode) {
		deathMode = Objects.requireNonNull(mode, "mode");
	}

	public boolean hasDrainingDanmaku() {
		return drainingProxy != null && !drainingProxy.isRemoved();
	}

	/** Sessions tick before the manager's Post tick; preserve the death hand-off window. */
	public boolean keepsDeathSession() {
		return hasDrainingDanmaku() || !host.isAlive() && !deathHandled
				&& deathMode == DanmakuDeathMode.DRAIN
				&& (!danmakuHolder.isEmpty() || runtime != null && runtime.hasPendingHoldActions());
	}

	private void finishOnDeath() {
		if (deathHandled) return;
		deathHandled = true;
		if (deathMode == DanmakuDeathMode.DRAIN) {
			drainingProxy = EntitySpellProxyEntity.drainRemaining(host, danmakuHolder, this, runtime);
		}
		// Transfer first: callbacks keep their original driver while the proxy
		// owns the clock and projectile holder. Dead hosts cannot run cast loops.
		stop(drainingProxy == null);
		runtime = null;
	}

	public MobSpellDriver(LivingEntity host, SpellDefinition definition) {
		this.host = host;
		this.definition = definition;
		this.runtime = new SpellRuntime(definition);
		this.runtime.setOnPhaseChange(r -> syncSpellState());
	}

	public boolean tick() {
		if (drainingProxy != null) {
			if (host.hasEffect(vibe.liteming.gensokyodanmaku.init.registrate.YHEffects.BEATEN.holder())) {
				stop();
				return false;
			}
			if (hasDrainingDanmaku()) return true;
			drainingProxy = null;
			closeCombatSession();
			return false;
		}
		if (!host.isAlive()) {
			finishOnDeath();
			return hasDrainingDanmaku();
		}
		if (host.isRemoved()) {
			stop();
			return false;
		}
		if (!active && danmakuHolder.isEmpty()
				&& (runtime == null || !runtime.hasPendingHoldActions())) return false;
		if (host.hasEffect(vibe.liteming.gensokyodanmaku.init.registrate.YHEffects.BEATEN.holder())) {
			controllingAi = false;
			retaliationTarget = null;
			if (!active) {
				stop();
				return false;
			}
			if (!danmakuHolder.isEmpty()) danmakuHolder.cleanup(host);
			if (activeTargetId != null) resetSpellProgress();
			closeCombatSession();
			activeTargetId = null;
			return true;
		}
		if (!active) {
			if (runtime != null) runtime.tickDelayed(this);
			danmakuHolder.tickDanmaku(host, host);
			return !danmakuHolder.isEmpty() || runtime != null && runtime.hasPendingHoldActions();
		}

		LivingEntity target = targetEntity();
		updateCombatSession(target);
		if (host instanceof Mob mob) {
			if (target != null && target.isAlive()) {
				mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
			}
		}

		boolean hasMobTarget = !(host instanceof Mob) || target != null;
		if (runtime != null && hasMobTarget) {
			if (!runtime.isFinished()) {
				runtime.tick(this);
				spellTickCount++;
				applySpellMovement();
			} else {
				// A collision hold may outlive the final phase. Advance its release
				// clock without restarting the completed attack pattern.
				runtime.tickDelayed(this);
			}
		}

		danmakuHolder.tickDanmaku(host, host);

		if (runtime != null && runtime.isFinished() && danmakuHolder.isEmpty()
				&& !runtime.hasPendingHoldActions()) {
			stop();
			return false;
		}
		// Match the native YH state heartbeat, correcting client timer drift.
		if ((host.tickCount & 15) == 0) syncSpellState();
		return true;
	}

	public void stop() {
		stop(true);
	}

	@Override
	public void stopSpellRuntime(boolean eraseProjectiles) {
		stop(eraseProjectiles);
	}

	/** Stop emission while optionally allowing already emitted projectiles to finish. */
	public void stop(boolean eraseProjectiles) {
		controllingAi = false;
		retaliationTarget = null;
		if (runtime != null) runtime.clearActionTracks();
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(runtime);
		clearTemporarySpellCircle();
		active = false;
		spellHealth = 0;
		// A non-clearing stop retains the clock and contexts of in-flight holds.
		// Only their persistent callbacks run; the normal cast loop stays disabled.
		if (eraseProjectiles) {
			runtime = null;
		}
		syncSpellState();
		if (eraseProjectiles) {
			danmakuHolder.cleanup(host);
			if (drainingProxy != null) drainingProxy.cleanup();
			drainingProxy = null;
		}
		if (!hasDrainingDanmaku()) closeCombatSession();
	}

	public void switchSpell(SpellDefinition definition) {
		switchSpellDefinition(definition, true);
	}

	@Override
	public void switchSpellDefinition(SpellDefinition definition, boolean clearScreen) {
		if (this.runtime != null) this.runtime.clearActionTracks();
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(this.runtime);
		if (clearScreen) eraseDanmaku(null);
		clearTemporarySpellCircle();
		this.definition = definition;
		this.runtime = new SpellRuntime(definition);
		this.spellHealth = 0;
		this.runtime.setOnPhaseChange(r -> syncSpellState());
		this.spellTickCount = 0;
		this.active = true;
		syncSpellState();
	}

	@Override
	public void switchSpellRuntime(SpellRuntime runtime, boolean clearScreen) {
		if (this.runtime != null) this.runtime.clearActionTracks();
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(this.runtime);
		if (clearScreen) eraseDanmaku(null);
		clearTemporarySpellCircle();
		this.definition = runtime.getDefinition();
		this.runtime = runtime;
		this.spellHealth = 0;
		runtime.setOnPhaseChange(r -> syncSpellState());
		this.spellTickCount = 0;
		this.active = true;
		syncSpellState();
	}

	private void updateCombatSession(@Nullable LivingEntity target) {
		UUID nextTargetId = target == null ? null : target.getUUID();
		if (!Objects.equals(activeTargetId, nextTargetId)) {
			if (activeTargetId != null) eraseDanmaku(null);
			if (activeTargetId != null && nextTargetId == null) resetSpellProgress();
			closeCombatSession();
			activeTargetId = nextTargetId;
		}

		ServerPlayer nextCombatTarget = target instanceof ServerPlayer player
				&& player.level() == host.level() && player.isAlive() && !player.isRemoved() ? player : null;
		if (combatTarget != nextCombatTarget) {
			closeCombatSession();
			combatTarget = nextCombatTarget;
		}
		if (combatTarget == null) return;

		GrazeCapability capability = GrazeCapability.HOLDER.get(combatTarget);
		if (capability.isInSession(host.getUUID())) return;
		ownsCombatSession = false;
		capability.initSession(host);
		ownsCombatSession = capability.isInSession(host.getUUID());
	}

	private void resetSpellProgress() {
		if (runtime != null) runtime.reset();
		spellHealth = 0;
		spellTickCount = 0;
		clearTemporarySpellCircle();
		syncSpellState();
	}

	private void closeCombatSession() {
		ServerPlayer previousTarget = combatTarget;
		boolean shouldClose = ownsCombatSession;
		combatTarget = null;
		ownsCombatSession = false;
		if (shouldClose && previousTarget != null && !previousTarget.isRemoved()) {
			GrazeCapability.HOLDER.get(previousTarget).stopSession(
					host.getUUID(), StgCombatEvent.SessionEndReason.CLEARED);
		}
	}

	public int eraseDanmakuInRadius(Vec3 center, double radius, @Nullable Player player) {
		if (hasDrainingDanmaku()) return drainingProxy.eraseDanmakuInRadius(center, radius, player);
		return danmakuHolder.eraseDanmakuInRadius(host, center, radius, player);
	}

	public boolean isActive() {
		return active;
	}

	public LivingEntity getHost() {
		return host;
	}

	public SpellDefinition getDefinition() {
		return definition;
	}

	public java.util.List<SimplifiedProjectile> captureSnapshot() {
		return hasDrainingDanmaku() ? drainingProxy.getDanmakuHolder().snapshot() : danmakuHolder.snapshot();
	}

	public boolean eraseCaptured(SimplifiedProjectile projectile) {
		if (hasDrainingDanmaku()) return drainingProxy.eraseDanmaku(projectile);
		return danmakuHolder.eraseProjectile(host, projectile, true);
	}

	@Override
	public LivingEntity self() {
		return host;
	}

	@Override
	public LivingEntity shooter() {
		return host;
	}

	@Override
	public @Nullable LivingEntity targetEntity() {
		if (hasDrainingDanmaku()) return drainingProxy.targetEntity();
		if (!(host instanceof Mob mob)) return null;
		LivingEntity target = mob.getTarget();
		return validCombatTarget(retaliationTarget) ? retaliationTarget
				: validCombatTarget(target) ? target : null;
	}

	private boolean validCombatTarget(@Nullable LivingEntity target) {
		return target != null && target != host && target.isAlive() && !target.isRemoved()
				&& target.level() == host.level() && !host.isAlliedTo(target)
				&& host.distanceToSqr(target) <= GrazeHelper.SPELL_TARGET_RANGE * GrazeHelper.SPELL_TARGET_RANGE
				&& (!(target instanceof Player player) || GrazeHelper.canReceiveDanmaku(player));
	}

	/** A passive host need not have a native retaliation goal or an ATTACK_TARGET memory. */
	public void onAttacked(DamageSource source) {
		if (active && host instanceof Mob && source.getEntity() instanceof LivingEntity attacker
				&& validCombatTarget(attacker)) retaliationTarget = attacker;
	}

	public boolean isControllingAi() {
		return controllingAi;
	}

	/** Temporarily owns server AI; custom travel/hover physics remain on the original entity. */
	@SuppressWarnings("unchecked")
	public boolean tickControlledAi() {
		LivingEntity target = targetEntity();
		if (!(host instanceof Mob mob) || !active || runtime == null || runtime.isFinished()
				|| !host.isAlive() || target == null
				|| host.hasEffect(vibe.liteming.gensokyodanmaku.init.registrate.YHEffects.BEATEN.holder())) {
			controllingAi = false;
			return false;
		}
		if (!controllingAi) {
			retaliationTarget = target;
			((Brain<Mob>) mob.getBrain()).stopAll((ServerLevel) host.level(), mob);
			mob.getNavigation().stop();
			controllingAi = true;
		}
		mob.setSpeed(0);
		mob.xxa = mob.yya = mob.zza = 0;
		mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
		mob.getLookControl().tick();
		return true;
	}

	@Override
	public Vec3 center() {
		return host.position().add(0, host.getBbHeight() / 2, 0);
	}

	@Override
	public Vec3 forward() {
		var target = target();
		if (target != null) {
			Vec3 delta = target.subtract(center());
			if (delta.lengthSqr() >= 1e-6) return delta.normalize();
		}
		return host.getForward();
	}

	@Override
	public void shoot(SimplifiedProjectile danmaku) {
		if (hasDrainingDanmaku()) {
			drainingProxy.shoot(danmaku);
			return;
		}
		if (!active) {
			danmaku.markErased(true);
			return;
		}
		if (danmaku instanceof ItemBulletEntity bullet && bullet.afterExpiry != null) {
			bullet.afterExpiry.setup(this);
		}
		if (deathMode == DanmakuDeathMode.DRAIN) RetainedDanmakuOwner.retain(danmaku);
		if (!danmakuHolder.shoot(danmaku)) {
			SpellRuntimeHost.super.shoot(danmaku);
		}
	}

	@Override
	public @Nullable LivingEntity owner() {
		return host;
	}

	@Override
	public @Nullable SpellRuntime getSpellRuntime() {
		// Draining callbacks must not expose a stopped spell to damage hooks,
		// movement control, or registry reapply/stop queries.
		return active ? runtime : null;
	}

	@Override
	public void setSpellRuntime(@Nullable SpellRuntime runtime) {
		if (runtime != null && this.runtime != null && this.runtime != runtime) this.runtime.clearActionTracks();
		if (runtime == null) {
			stop(false);
			return;
		}
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(this.runtime);
		this.runtime = runtime;
		this.spellHealth = 0;
		this.definition = runtime.getDefinition();
		this.spellTickCount = 0;
		this.active = true;
		runtime.setOnPhaseChange(r -> syncSpellState());
		syncSpellState();
	}

	@Override
	public void eraseDanmaku(@Nullable Player player) {
		if (hasDrainingDanmaku()) drainingProxy.eraseDanmaku(player);
		danmakuHolder.erase(host, player);
	}

	@Override
	public void syncSpellState() {
		if (host.level().isClientSide()) return;
		GensokyoDanmaku.HANDLER.toTrackingPlayers(spellStatePacket(), host);
	}

	public void syncSpellStateToPlayer(ServerPlayer player) {
		GensokyoDanmaku.HANDLER.toClientPlayer(spellStatePacket(), player);
	}

	private PvpDanmakuStatusToClient spellStatePacket() {
		return !active || runtime == null || runtime.isFinished() || runtime.getSpellMaxHealth() <= 0
				|| host instanceof Mob && targetEntity() == null
				|| host.hasEffect(vibe.liteming.gensokyodanmaku.init.registrate.YHEffects.BEATEN.holder())
				? PvpDanmakuStatusToClient.clear(host.getId())
				: PvpDanmakuStatusToClient.spell(host, runtime, (int) Math.ceil(spellHealth));
	}

	@Override
	public void initializeSpellHealth(int maxHealth) {
		if (!(host instanceof Player)) spellHealth = maxHealth;
	}

	public boolean hasSpellHealth() {
		return active && !(host instanceof Player) && runtime != null && runtime.getSpellMaxHealth() > 0;
	}

	public float healthRatio() {
		// YH exposes combat progress through getHealth(), divided by the host's
		// vanilla maximum. Preserve that expression contract for generic hosts.
		return combatHealth() / host.getMaxHealth();
	}

	public float combatHealth() {
		return hasSpellHealth() ? spellHealth : host.getHealth();
	}

	/** Damage after armor and absorption. Returns only the damage still owed to vanilla HP. */
	public float hurtSpell(DamageSource source, float damage) {
		if (!hasSpellHealth()) return damage;
		if (!Float.isFinite(damage) || damage <= 0) return 0;
		spellHealth = Math.max(0, spellHealth - damage);
		if (spellHealth > 0) {
			syncSpellState();
			return 0;
		}
		// Preserve the upstream order: on_damage has already run, then on_break,
		// and only a terminal segment can settle the fight.
		if (runtime.triggerSpellHealthBreak(this, source)) {
			syncSpellState();
			return 0;
		}
		return settleSpellDefeat(source) ? 0 : host.getHealth();
	}

	@Override
	public void settleSpellHealthTimeout() {
		if (host instanceof Player) {
			stop();
			return;
		}
		DamageSource source = targetEntity() instanceof Player player
				? host.damageSources().playerAttack(player) : host.damageSources().generic();
		if (!settleSpellDefeat(source)) {
			// The runtime has stopped before this hit, so it cannot consume its own
			// terminal damage or invoke on_damage/on_break a second time.
			host.hurt(source, Float.MAX_VALUE);
		}
	}

	private boolean settleSpellDefeat(DamageSource source) {
		boolean defeated = false;
		if (source.getEntity() instanceof Player player) {
			defeated = GrazeHelper.tryDanmakuDefeat(player, host, source);
		}
		stop(defeated || deathMode == DanmakuDeathMode.CLEAR);
		return defeated;
	}

	@Override
	public int activeDanmakuCount() {
		if (hasDrainingDanmaku()) return drainingProxy.activeDanmakuCount();
		return danmakuHolder.activeProjectileCount();
	}

	@Override
	public UserCacheHolder entityCache() {
		return danmakuHolder.entityCache();
	}

	@Override
	public boolean isBossHost() {
		return false;
	}
}
