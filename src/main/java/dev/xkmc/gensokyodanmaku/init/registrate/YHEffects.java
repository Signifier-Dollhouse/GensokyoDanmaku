package dev.xkmc.gensokyodanmaku.init.registrate;

import dev.xkmc.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2core.init.reg.registrate.SimpleEntry;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public class YHEffects {

	public static final SimpleEntry<MobEffect> BEATEN = new SimpleEntry<>(GensokyoDanmaku.REGISTRATE
			.simple("beaten", Registries.MOB_EFFECT, () -> new MobEffect(MobEffectCategory.HARMFUL, 0x555555) {}));

	public static final SimpleEntry<MobEffect> AUTO_DODGE = new SimpleEntry<>(GensokyoDanmaku.REGISTRATE
			.simple("auto_dodge", Registries.MOB_EFFECT, () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x88CCFF) {}));

	public static void register() {
	}
}
