package vibe.liteming.gensokyodanmaku.content.spell.action;

import com.mojang.serialization.Codec;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;

public record ContinueSourceAction() implements SpellAction {
	public static final Codec<ContinueSourceAction> CODEC = Codec.unit(ContinueSourceAction::new);

	@Override
	public void execute(SpellContext ctx) {
		ctx.hitContext().ifPresent(hit -> hit.resolve(SpellHitContext.HitDisposition.CONTINUE));
	}
}
