package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

public interface DanmakuDeathModeHolder {
	DanmakuDeathMode getDanmakuDeathMode();
	void setDanmakuDeathMode(DanmakuDeathMode mode);
	default void setDanmakuDeathMode(String mode) {
		setDanmakuDeathMode(DanmakuDeathMode.parse(mode));
	}
}
