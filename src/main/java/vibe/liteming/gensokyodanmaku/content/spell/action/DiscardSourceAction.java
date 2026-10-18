package vibe.liteming.gensokyodanmaku.content.spell.action;

import com.mojang.serialization.Codec;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;

public record DiscardSourceAction() implements SpellAction {
	public static final Codec<DiscardSourceAction> CODEC = Codec.unit(DiscardSourceAction::new);

	/** Selects erase-without-expiry and hard-stops the remaining hit callback. */
	@Override
	public void execute(SpellContext ctx) {
		ctx.hitContext().ifPresent(hit -> hit.resolve(SpellHitContext.HitDisposition.DISCARD));
	}
}
