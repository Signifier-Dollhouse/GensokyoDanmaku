package vibe.liteming.gensokyodanmaku.content.spell.action;

import com.mojang.serialization.Codec;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;

public record ExpireSourceAction() implements SpellAction {
	public static final Codec<ExpireSourceAction> CODEC = Codec.unit(ExpireSourceAction::new);

	/** Selects expiry (including on_expiry) without suppressing later on-hit effects. */
	@Override
	public void execute(SpellContext ctx) {
		ctx.hitContext().ifPresent(hit -> hit.resolve(SpellHitContext.HitDisposition.EXPIRE));
	}
}
