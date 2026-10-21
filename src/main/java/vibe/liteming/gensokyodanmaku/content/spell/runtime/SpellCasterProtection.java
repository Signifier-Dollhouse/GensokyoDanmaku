package vibe.liteming.gensokyodanmaku.content.spell.runtime;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Declaration protection belongs to the enemy's main spell, never its owner. */
public final class SpellCasterProtection {
	private SpellCasterProtection() {}

	@Nullable
	public static SpellRuntime runtime(LivingEntity caster) {
		if (caster instanceof Player) return null;
		if (caster instanceof SpellRuntimeHost host) {
			if (host.owner() instanceof Player) return null;
			return host.getSpellRuntime();
		}
		var driver = MobSpellManager.getDriver(caster);
		return driver == null ? null : driver.getSpellRuntime();
	}

	public static boolean blocks(LivingEntity caster, DamageSource source) {
		if (caster.level().isClientSide() || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
		var runtime = runtime(caster);
		return runtime != null && runtime.isCasterInvulnerable(caster.level().getGameTime());
	}
}
