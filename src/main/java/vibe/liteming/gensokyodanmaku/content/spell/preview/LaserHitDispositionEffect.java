package vibe.liteming.gensokyodanmaku.content.spell.preview;

import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;

public enum LaserHitDispositionEffect {
	UNRESOLVED,
	KEEP,
	DISCARD,
	EXPIRE;

	public static LaserHitDispositionEffect from(SpellHitContext.HitDisposition disposition) {
		return switch (disposition) {
			case CONTINUE -> KEEP;
			case DISCARD -> DISCARD;
			case EXPIRE -> EXPIRE;
			case BOUNCE, HOLD, UNRESOLVED -> UNRESOLVED;
		};
	}
}
