package vibe.liteming.gensokyodanmaku.content.spell.certification;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.entity.PartEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuProxyEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Idempotent No-Hit contact gateway (design doc §8, D8).
 * <p>
 * Main entry is {@code GrazeCapability.performDanmakuHit}, before invulnerability,
 * player spell bars and auto-bomb handling. Only contacts emitted by the author's
 * own active {@link SpellCertificationEntity} may fail the trial.
 */
public final class CertificationContactGateway {

	private CertificationContactGateway() {
	}

	/** Child shooters and player proxies inherit their caster's trial boundary. */
	public static Entity caster(Entity owner) {
		for (int depth = 0; depth < 8; depth++) {
			if (owner instanceof SpellCertificationEntity) break;
			Entity next;
			if (owner instanceof DanmakuProxyEntity proxy) next = proxy.owner();
			else if (owner instanceof EntitySpellProxyEntity proxy) next = proxy.owner();
			else if (owner instanceof ShooterEntity shooter) next = shooter.getOwner();
			else break;
			if (next == null || next == owner) break;
			owner = next;
		}
		return owner;
	}

	/** Photography erases bullets. Neither side may use it to assist a no-bomb trial. */
	public static boolean blocksCapture(Entity source) {
		Entity owner = caster(source);
		return owner instanceof SpellCertificationEntity
				|| owner instanceof ServerPlayer player && CertificationManager.INSTANCE.isOccupyingCombat(player);
	}

	/** Exclude unrelated targets both at collision selection and at damage resolution. */
	public static boolean blocksContact(Entity source, Entity target) {
		while (target instanceof PartEntity<?> part) target = part.getParent();
		Entity owner = caster(source);
		if (owner instanceof SpellCertificationEntity trial) {
			return !(target instanceof ServerPlayer player) || trial.controller() == null
					|| !trial.controller().isActive() || trial.controller().author() != player;
		}
		if (target instanceof SpellCertificationEntity trial) {
			return !(owner instanceof ServerPlayer player) || trial.controller() == null
					|| !trial.controller().isActive() || trial.controller().author() != player;
		}
		return target instanceof ServerPlayer victim && CertificationManager.INSTANCE.isOccupyingCombat(victim)
				|| owner instanceof ServerPlayer player && CertificationManager.INSTANCE.isOccupyingCombat(player);
	}

	public static boolean tryHandleContact(ServerPlayer target, @Nullable LivingEntity source) {
		if (!(source instanceof SpellCertificationEntity cert) || cert.controller() == null) return false;
		var trial = CertificationManager.INSTANCE.getActiveTrial(target);
		if (trial == null || !trial.isActive() || cert.controller() != trial) return false;
		trial.onProjectileContact(target);
		return true;
	}
}
