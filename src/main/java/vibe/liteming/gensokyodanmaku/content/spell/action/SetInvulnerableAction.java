package vibe.liteming.gensokyodanmaku.content.spell.action;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.LivingEntity;
import vibe.liteming.gensokyodanmaku.content.spell.definition.NumberProvider;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext;

/** Timed boss protection for declarations; never grants invulnerability to a player or a proxy owner. */
public record SetInvulnerableAction(NumberProvider duration) implements SpellAction {

	public static final Codec<SetInvulnerableAction> CODEC = RecordCodecBuilder.create(i -> i.group(
			NumberProvider.CODEC.fieldOf("duration").forGetter(SetInvulnerableAction::duration)
	).apply(i, SetInvulnerableAction::new));

	@Override
	public void execute(SpellContext ctx) {
		if (ctx.holder() instanceof vibe.liteming.gensokyodanmaku.content.spell.preview.PreviewCardHolder preview) {
			ctx.runtime().setCasterInvulnerability(preview.getYsmPresentationTime(), durationTicks(ctx));
			return;
		}
		if (ctx.self() == null || ctx.self().level().isClientSide()) return;
		// Child patterns protect the caster through its main runtime. Players and
		// player-owned proxies must never gain declaration invulnerability.
		var runtime = vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellCasterProtection.runtime(ctx.self());
		if (runtime != null) runtime.setCasterInvulnerability(ctx.self().level().getGameTime(), durationTicks(ctx));
	}

	private int durationTicks(SpellContext ctx) {
		double value = duration.get(ctx);
		return Double.isFinite(value) ? Math.max(0, (int) value) : 0;
	}
}
