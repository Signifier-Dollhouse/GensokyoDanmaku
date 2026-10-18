package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;

import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class SpellCircleLifeAlpha {

	private static final int RESOURCE_UNIT = 5;

	private SpellCircleLifeAlpha() {
	}

	public static float compute(GrazeCapability cap) {
		double life = cap.getLife() / (double) RESOURCE_UNIT;
		double fadeStart = YHModConfig.COMMON.spellCirclePlayerFadeStartLife.get();
		double fadeEnd = YHModConfig.COMMON.spellCirclePlayerFadeEndLife.get();
		double minAlpha = YHModConfig.COMMON.spellCirclePlayerMinAlpha.get();
		if (life >= fadeStart) {
			return 1.0f;
		}
		if (fadeEnd >= fadeStart) {
			fadeEnd = 0.0;
		}
		float t = (float) clamp((life - fadeEnd) / (fadeStart - fadeEnd), 0.0, 1.0);
		float smooth = t * t * (3.0f - 2.0f * t);
		float floor = (float) clamp(minAlpha, 0.0, 1.0);
		return floor + (1.0f - floor) * smooth;
	}

	public static boolean shouldRender(float alpha) {
		return alpha > YHModConfig.COMMON.spellCirclePlayerRenderAlphaCutoff.get();
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
