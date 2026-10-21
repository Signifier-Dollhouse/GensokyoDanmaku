package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

/** Client cache extension for one linear compaction per clear batch. */
public interface DanmakuErasureAccess {
	void gensokyoDanmaku$eraseBatch(int[] ids, boolean kill);
}
