package vibe.liteming.gensokyodanmaku.init.registrate;

import com.tterrag.registrate.util.nullness.NonNullSupplier;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.l2core.init.reg.registrate.SimpleEntry;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

public class YHEffects {

	public static final SimpleEntry<MobEffect> BEATEN = genEffect("beaten",
			vibe.liteming.gensokyodanmaku.content.effect.BeatenEffect::new, "Beaten");

	public static final SimpleEntry<MobEffect> AUTO_DODGE = genEffect("auto_dodge",
			() -> new MobEffect(MobEffectCategory.BENEFICIAL, 0x88CCFF) {}, "Auto Dodge");

	private static <T extends MobEffect> SimpleEntry<MobEffect> genEffect(String name, NonNullSupplier<T> sup, String desc) {
		return new SimpleEntry<>(GensokyoDanmaku.REGISTRATE.effect(name, sup, desc).lang(MobEffect::getDescriptionId).register());
	}

	public static void register() {
	}
}
