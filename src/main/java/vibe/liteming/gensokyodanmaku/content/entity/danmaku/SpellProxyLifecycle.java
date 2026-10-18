package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

public final class SpellProxyLifecycle {
	private SpellProxyLifecycle() {}

	public static boolean castLoopActive(int maxDuration, int elapsedTicks, boolean runtimeFinished) {
		return maxDuration >= 0 ? elapsedTicks < maxDuration : !runtimeFinished;
	}

	public static boolean shouldCleanup(int maxDuration, int elapsedTicks,
			boolean runtimeFinished, boolean pendingHold) {
		return !castLoopActive(maxDuration, elapsedTicks, runtimeFinished) && !pendingHold;
	}

	public static boolean isFinished(int maxDuration, int elapsedTicks,
			boolean runtimeFinished, boolean pendingHold, boolean danmakuEmpty) {
		return shouldCleanup(maxDuration, elapsedTicks, runtimeFinished, pendingHold) && danmakuEmpty;
	}

	public static boolean shouldFinishStoppedGeneration(boolean generationStopped, boolean danmakuEmpty) {
		return generationStopped && danmakuEmpty;
	}
}
