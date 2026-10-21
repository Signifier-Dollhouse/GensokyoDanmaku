package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.api.IYoukaiEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.UUID;

/** YH spell emission targets, shared by collision and per-viewer fading. */
public interface SpellProjectileTargets {

	boolean isPlayerSpellProjectile();
	@Nullable UUID playerSpellTargetId();
	void setHarmfulPlayerSnapshot(Collection<UUID> players);
	boolean hasHarmfulPlayerSnapshot();
	boolean isHarmfulToPlayer(UUID player);

	default void captureHarmfulPlayerSnapshot(LivingEntity source, @Nullable LivingEntity target) {
		var players = new LinkedHashSet<UUID>();
		if (source instanceof Player caster) {
			if (target instanceof Player selected && selected != caster && !caster.isAlliedTo(selected))
				players.add(selected.getUUID());
			for (Player candidate : caster.level().players()) {
				if (GrazeHelper.isUntargetedPlayerSpellTarget(caster, candidate)) players.add(candidate.getUUID());
			}
		} else if (source instanceof IYoukaiEntity youkai) {
			// The API exposes target membership rather than YH's target-container list.
			for (Player candidate : source.level().players()) {
				if (youkai.isTarget(candidate)) players.add(candidate.getUUID());
			}
		} else if (target instanceof Player player && !source.isAlliedTo(player)) {
			players.add(player.getUUID());
		} else {
			return;
		}
		setHarmfulPlayerSnapshot(players);
	}

	/** Called after the API's physical projectile filter, replacing only owner-level policy. */
	default boolean canHurtSpellTarget(@Nullable Entity owner, Entity target) {
		while (target instanceof PartEntity<?> part) target = part.getParent();
		if (target instanceof Player player) {
			if (!GrazeHelper.canReceiveDanmaku(player)) return false;
			if (hasHarmfulPlayerSnapshot()) return isHarmfulToPlayer(player.getUUID());
			if (isPlayerSpellProjectile()) return false;
		}
		if (isPlayerSpellProjectile() && owner instanceof Player player && target instanceof LivingEntity living) {
			return living.getUUID().equals(playerSpellTargetId())
					|| GrazeHelper.isUntargetedPlayerSpellTarget(player, living);
		}
		return IDanmakuEntity.canHurt(owner, target);
	}
}
