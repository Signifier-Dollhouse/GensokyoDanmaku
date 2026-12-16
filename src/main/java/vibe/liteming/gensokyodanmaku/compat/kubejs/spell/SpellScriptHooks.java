package vibe.liteming.gensokyodanmaku.compat.kubejs.spell;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationState;
import vibe.liteming.gensokyodanmaku.content.spell.payment.*;

/** Loaded only behind the optional KubeJS mod guard. Common signatures contain no KubeJS types. */
public final class SpellScriptHooks {

	private SpellScriptHooks() {}

	public static boolean allowCast(ServerPlayer player, ItemStack stack, ResourceLocation id,
			boolean singleUse, boolean consume, boolean cooldown) {
		return !YHSpellKubeJSEvents.DYNAMIC_SPELL_CAST.hasListeners()
				|| !YHSpellKubeJSEvents.DYNAMIC_SPELL_CAST.post(
						new DynamicSpellCastEventJS(player, stack, id, singleUse, consume, cooldown)).interruptFalse();
	}

	public static void singleUse(ServerPlayer player, ItemStack stack, ResourceLocation id) {
		if (YHSpellKubeJSEvents.DYNAMIC_SPELL_SINGLE_USE.hasListeners()) {
			YHSpellKubeJSEvents.DYNAMIC_SPELL_SINGLE_USE.post(new DynamicSpellSingleUseEventJS(player, stack, id));
		}
	}

	public static void certification(ServerPlayer player, CertificationState state, String hash, String reason) {
		if (YHSpellKubeJSEvents.CERTIFICATION.hasListeners()) {
			YHSpellKubeJSEvents.CERTIFICATION.post(new CertificationEventJS(player, state, hash, reason));
		}
	}

	public static PaymentResult pay(ServerPlayer player, long units, SpellCostContext context,
			SpellPaymentProvider provider) {
		return pay(player, units, context, provider, null);
	}

	public static PaymentResult payQuoted(ServerPlayer player, PaymentQuote offer) {
		return pay(player, offer.costUnits(), offer.context(), offer.provider(), offer);
	}

	private static PaymentResult pay(ServerPlayer player, long units, SpellCostContext context,
			SpellPaymentProvider provider, @org.jetbrains.annotations.Nullable PaymentQuote offer) {
		if (!YHSpellKubeJSEvents.SPELL_PAYMENT.hasListeners()) {
			return provider.tryPay(player, offer == null ? provider.quote(player, units, context) : offer);
		}
		var select = new SpellPaymentEventJS(player, context, units, provider);
		if (YHSpellKubeJSEvents.SPELL_PAYMENT.post(select).interruptFalse()) {
			return PaymentResult.failure(select.reason() == null ? "script_rejected" : select.reason());
		}
		if (select.handled()) return PaymentResult.takenOver();
		provider = select.provider();
		var quote = new SpellPaymentEventJS(player, context, units, provider);
		quote.setQuote(offer != null && provider == offer.provider() ? offer : provider.quote(player, units, context));
		if (YHSpellKubeJSEvents.SPELL_PAYMENT.post(quote).interruptFalse()) {
			return PaymentResult.failure(quote.reason() == null ? "script_rejected" : quote.reason());
		}
		if (quote.handled()) return PaymentResult.takenOver();
		if (quote.quote() == null) return PaymentResult.failure("script_missing_quote");
		return provider.tryPay(player, quote.quote());
	}
}
