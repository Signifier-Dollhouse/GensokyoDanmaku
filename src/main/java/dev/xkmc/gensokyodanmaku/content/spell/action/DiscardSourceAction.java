package dev.xkmc.gensokyodanmaku.content.spell.action;

import com.mojang.serialization.Codec;
import dev.xkmc.gensokyodanmaku.content.spell.runtime.SpellContext;
import dev.xkmc.gensokyodanmaku.content.spell.runtime.SpellHitContext;

public record DiscardSourceAction() implements SpellAction {
	public static final Codec<DiscardSourceAction> CODEC = Codec.unit(DiscardSourceAction::new);

	/** Selects erase-without-expiry and hard-stops the remaining hit callback. */
	@Override
	public void execute(SpellContext ctx) {
		ctx.hitContext().ifPresent(hit -> hit.resolve(SpellHitContext.HitDisposition.DISCARD));
	}
}
