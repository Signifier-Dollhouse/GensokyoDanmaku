package vibe.liteming.gensokyodanmaku.content.spell.payment;



import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

/**
 * Server-side payment routing (design doc §14). Selects the default provider per
 * context, lets KubeJS scripts override the provider or take over the payment
 * entirely (handled), then quotes and pays. Callers keep the failure messaging
 * responsibility (e.g. SpellItemCost preserves its historical messages).
 */
public final class SpellPaymentRouter {

	private SpellPaymentRouter() {
	}

	public static SpellPaymentProvider defaultProvider(SpellCostContext context) {
		return switch (context) {
			case SPELL_CAST_STG -> SpellPaymentProviders.get(SpellPaymentProviders.BOMB);
			case SPELL_CAST_NON_STG -> SpellPaymentProviders.get(SpellPaymentProviders.EXPERIENCE);
			// INV-8: the certification start/issue provider is config-driven
			// (certification.startPaymentProvider, default experience) — never
			// hard-code a second default here.
			case CERTIFICATION_START, CERTIFICATION_ISSUE -> providerFromConfig(
					YHModConfig.COMMON.certificationStartPaymentProvider.get());
		};
	}

	private static SpellPaymentProvider providerFromConfig(String id) {
		ResourceLocation parsed = ResourceLocation.tryParse(id);
		if (parsed == null) {
			return SpellPaymentProviders.get(SpellPaymentProviders.EXPERIENCE);
		}
		try {
			return SpellPaymentProviders.get(parsed);
		} catch (IllegalArgumentException e) {
			return SpellPaymentProviders.get(SpellPaymentProviders.EXPERIENCE);
		}
	}

	public static PaymentResult pay(ServerPlayer player, long costUnits, SpellCostContext context) {
		SpellPaymentProvider provider = defaultProvider(context);
		if (ModList.get().isLoaded("kubejs")) {
			return vibe.liteming.gensokyodanmaku.compat.kubejs.spell.SpellScriptHooks.pay(player, costUnits, context, provider);
		}
		return provider.tryPay(player, provider.quote(player, costUnits, context));
	}

	public static PaymentQuote quote(ServerPlayer player, long costUnits, SpellCostContext context) {
		SpellPaymentProvider provider = defaultProvider(context);
		return provider.quote(player, costUnits, context);
	}

	/** Pay the server's cached offer. Only the normal payment event may override it. */
	public static PaymentResult payQuoted(ServerPlayer player, PaymentQuote quote) {
		if (ModList.get().isLoaded("kubejs")) {
			return vibe.liteming.gensokyodanmaku.compat.kubejs.spell.SpellScriptHooks.payQuoted(player, quote);
		}
		return quote.provider().tryPay(player, quote);
	}

	public static ResourceLocation providerId(ServerPlayer player, SpellCostContext context) {
		return defaultProvider(context).id();
	}

	/** A provider may throw after crediting the player. Finish cleanup without retrying the transfer. */
	public static void refund(ServerPlayer player, PaymentReceipt receipt) {
		try {
			receipt.provider().refund(player, receipt);
		} catch (RuntimeException ex) {
			GensokyoDanmaku.LOGGER.error("Unconfirmed refund for player {} receipt {} context {} amount {}. Check provider records before retrying.",
					player.getUUID(), receipt.receiptId(), receipt.context(), receipt.amount(), ex);
		}
	}
}
