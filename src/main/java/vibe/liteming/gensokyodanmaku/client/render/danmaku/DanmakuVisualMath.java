package vibe.liteming.gensokyodanmaku.client.render.danmaku;

/** Shared bounded arithmetic for client configuration, also used by the headless regression checks. */
public final class DanmakuVisualMath {
	private DanmakuVisualMath() {}

	public static int meshDetail(int base, float radius, boolean adaptive, int min, int max) {
		float factor = !adaptive ? 1 : radius < 0.75f ? 0.75f : radius > 1.5f ? 1.5f : 1;
		return Math.clamp(Math.round(base * factor), min, max);
	}

	public static double distanceFade(double distance, double start, double end, double amount) {
		if (distance < start) return 1;
		return 1 - Math.clamp((distance - start) / Math.max(0.0001, end - start), 0, 1) * amount;
	}
}
