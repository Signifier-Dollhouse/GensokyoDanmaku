package vibe.liteming.gensokyodanmaku.compat.stg;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.api.IYoukaiEntity;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationContactGateway;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.entity.PartEntity;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuDamagePolicy;

/** Routes native API hits through the same combat and damage rules as GD runtime shots. */
public final class DanmakuApiStgBridge {

	private DanmakuApiStgBridge() {
	}

	public static boolean handleHit(IDanmakuEntity danmaku, EntityHitResult hit) {
		if (danmaku.self() == null || danmaku.self().level().isClientSide) return false;
		Entity target = hit.getEntity();
		while (target instanceof PartEntity<?> part) target = part.getParent();
		if (!(target instanceof LivingEntity living)) return false;
		Entity owner = danmaku.self().getOwner();

		if (CertificationContactGateway.blocksContact(owner, living)) return true;
		if (living instanceof ServerPlayer victim && CertificationContactGateway.caster(owner) instanceof
				vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity trial) {
			CertificationContactGateway.tryHandleContact(victim, trial);
			return true;
		}
		if (living instanceof ServerPlayer player) {
			if (owner instanceof LivingEntity attacker && attacker != player && attacker.level() == player.level()
					&& !attacker.isAlliedTo(player)
					&& vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper.canReceiveDanmaku(player)) {
				GrazeCapability capability = GrazeCapability.HOLDER.get(player);
				if (capability.prepareDanmakuHitContext(attacker)) {
					// These are loose API shots, not player spell-card projectiles.
					capability.performDanmakuHit(attacker, danmaku.damage(player));
					if (attacker instanceof IYoukaiEntity youkai) youkai.onDanmakuHit(player, danmaku);
				} else {
					// YH keeps ordinary HP damage for contacts outside STG, notably
					// manual-mode PvP against an opponent without a spell card.
					DanmakuDamagePolicy.hurt(danmaku, player);
				}
			}
			return true;
		}
		if (owner instanceof ServerPlayer player && !GrazeCapability.HOLDER.get(player).shouldHurt(living)) return true;
		DanmakuDamagePolicy.hurt(danmaku, living);
		return true;
	}
}
