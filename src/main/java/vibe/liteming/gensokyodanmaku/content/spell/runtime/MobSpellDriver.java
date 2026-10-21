package vibe.liteming.gensokyodanmaku.content.spell.runtime;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.fastprojectileapi.entity.EntityCachingUser;
import dev.xkmc.fastprojectileapi.collision.UserCacheHolder;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.VirtualDanmakuHolder;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.compat.stg.event.StgCombatEvent;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.capability.PvpDanmakuStatusToClient;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

public class MobSpellDriver implements SpellRuntimeHost, EntityCachingUser {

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

	public MobSpellDriver(LivingEntity host, SpellDefinition definition) {
		this.host = host;
		this.definition = definition;
		this.runtime = new SpellRuntime(definition);
		this.runtime.setOnPhaseChange(r -> syncSpellState());
	}

	public boolean tick() {
		if (host == null || host.isRemoved() || !host.isAlive()) {
			stop();
			return false;
		}
		if (host.hasEffect(vibe.liteming.gensokyodanmaku.init.registrate.YHEffects.BEATEN.holder())) {
			if (!danmakuHolder.isEmpty()) danmakuHolder.cleanup(host);
			closeCombatSession();
			activeTargetId = null;
			return true;
		}
		if (!active) {
			danmakuHolder.tickDanmaku(host, host);
			return !danmakuHolder.isEmpty();
		}

		LivingEntity target = targetEntity();
		updateCombatSession(target);
		if (host instanceof Mob mob) {
			if (target != null && target.isAlive()) {
				mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
			}
		}

		boolean hasMobTarget = !(host instanceof Mob) || target != null;
		if (runtime != null && !runtime.isFinished() && hasMobTarget) {
			runtime.tick(this);
			spellTickCount++;
			applySpellMovement();
		}

		danmakuHolder.tickDanmaku(host, host);

		if (runtime != null && runtime.isFinished() && danmakuHolder.isEmpty()) {
			stop();
			return false;
		}
		return true;
	}

	public void stop() {
		stop(true);
	}

	/** Stop emission while optionally allowing already emitted projectiles to finish. */
	public void stop(boolean eraseProjectiles) {
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(runtime);
		clearTemporarySpellCircle();
		active = false;
		if (runtime != null) {
			runtime = null;
		}
		syncSpellState();
		if (eraseProjectiles) danmakuHolder.cleanup(host);
		closeCombatSession();
	}

	public void switchSpell(SpellDefinition definition) {
		switchSpellDefinition(definition, true);
	}

	@Override
	public void switchSpellDefinition(SpellDefinition definition, boolean clearScreen) {
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(this.runtime);
		if (clearScreen) eraseDanmaku(null);
		clearTemporarySpellCircle();
		this.definition = definition;
		this.runtime = new SpellRuntime(definition);
		this.runtime.setOnPhaseChange(r -> syncSpellState());
		this.spellTickCount = 0;
		this.active = true;
		syncSpellState();
	}

	@Override
	public void switchSpellRuntime(SpellRuntime runtime, boolean clearScreen) {
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(this.runtime);
		if (clearScreen) eraseDanmaku(null);
		clearTemporarySpellCircle();
		this.definition = runtime.getDefinition();
		this.runtime = runtime;
		runtime.setOnPhaseChange(r -> syncSpellState());
		this.spellTickCount = 0;
		this.active = true;
		syncSpellState();
	}

	private void updateCombatSession(@Nullable LivingEntity target) {
		UUID nextTargetId = target == null ? null : target.getUUID();
		if (!Objects.equals(activeTargetId, nextTargetId)) {
			if (activeTargetId != null) eraseDanmaku(null);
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

	public java.util.List<SimplifiedProjectile> captureSnapshot() { return danmakuHolder.snapshot(); }

	public boolean eraseCaptured(SimplifiedProjectile projectile) {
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
		if (!(host instanceof Mob mob)) return null;
		LivingEntity target = mob.getTarget();
		return target != null && target.isAlive() && !target.isRemoved() && target.level() == host.level()
				? target : null;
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
		if (danmaku instanceof ItemBulletEntity bullet && bullet.afterExpiry != null) {
			bullet.afterExpiry.setup(this);
		}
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
		return runtime;
	}

	@Override
	public void setSpellRuntime(@Nullable SpellRuntime runtime) {
		if (runtime == null) {
			stop(false);
			return;
		}
		vibe.liteming.gensokyodanmaku.compat.ysm.YsmSpellHints.clearRuntime(this.runtime);
		this.runtime = runtime;
		this.definition = runtime.getDefinition();
		this.spellTickCount = 0;
		this.active = true;
		runtime.setOnPhaseChange(r -> syncSpellState());
		syncSpellState();
	}

	@Override
	public void eraseDanmaku(@Nullable Player player) {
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
		return runtime == null
				? PvpDanmakuStatusToClient.clear(host.getId())
				: PvpDanmakuStatusToClient.spell(host, runtime);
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
	public boolean isBossHost() {
		return false;
	}
}
