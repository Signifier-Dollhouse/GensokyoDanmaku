package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import java.util.Locale;

public enum DanmakuDeathMode {
	CLEAR,
	DRAIN;

	public static DanmakuDeathMode parse(String mode) {
		if (mode == null || mode.isBlank()) {
			throw new IllegalArgumentException("Danmaku death mode is required: CLEAR or DRAIN");
		}
		return valueOf(mode.toUpperCase(Locale.ROOT));
	}
}
