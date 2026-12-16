package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellItemCost;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysisLimits;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationQuote;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.content.spell.payment.PaymentQuote;
import vibe.liteming.gensokyodanmaku.content.spell.payment.SpellCostContext;
import vibe.liteming.gensokyodanmaku.content.spell.payment.SpellPaymentRouter;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;

public record CertificationQuoteToClient(
		String spellId,
		long requestId,
		String quoteId,
		String definitionHash,
		int durationTicks,
		double arenaHalfSize,
		Payments payments,
		long nodeCostUnits,
		long totalSpawnUpperBound,
		long projectileTicks,
		int maxSpawnPerTick,
		int peakAliveUpperBound,
		long hookExecutionUpperBound,
		int rewardDurationTicks,
		int spellHp,
		int specialNodeQuota,
		int ordinaryNodes,
		int freeNodeCount,
		int experimentalNodes,
		int operatorOnlyNodes,
		int maxSpawnBudget,
		int maxPeakBudget,
		long maxProjectileTicksBudget,
		long maxHookExecutionsBudget,
		String capabilities,
		double budgetMultiplier
) implements SerialPacketBase<CertificationQuoteToClient> {

	/** Only display data crosses the wire. The server keeps the executable quotes. */
	public record Payment(String provider, long amount, String description) {
		static Payment of(PaymentQuote quote) {
			return new Payment(quote.provider().id().toString(), quote.amount(),
					quote.description() == null ? "" : quote.description());
		}
	}

	public record Payments(Payment start, @Nullable Payment issue, long failureRefund, double refundRatio,
			SpellCardType cardType, @Nullable Payment castStg, @Nullable Payment castNonStg) {
		static Payments of(ServerPlayer player, CertificationQuote quote) {
			var type = quote.healthPlan().rootDefinition().itemForm.cardType();
			boolean last = type == SpellCardType.LAST_SPELL;
			return new Payments(Payment.of(quote.startPayment()),
					quote.issuePayment() == null ? null : Payment.of(quote.issuePayment()),
					quote.failureRefund(quote.startPayment().amount()), quote.refundRatio(), type,
					last ? null : cast(player, quote.castCostUnits(), type, SpellCostContext.SPELL_CAST_STG),
					last ? null : cast(player, quote.castCostUnits(), type, SpellCostContext.SPELL_CAST_NON_STG));
		}

		private static Payment cast(ServerPlayer player, long cost, SpellCardType type, SpellCostContext context) {
			long units = SpellItemCost.certifiedUnitsForContext(cost, type, context);
			return Payment.of(SpellPaymentRouter.quote(player, units, context));
		}
	}

	public CertificationQuoteToClient(ServerPlayer player, long requestId, CertificationQuote quote) {
		this(player, requestId, quote, SpellAnalysisLimits.certification());
	}

	private CertificationQuoteToClient(ServerPlayer player, long requestId, CertificationQuote quote, SpellAnalysisLimits limits) {
		this(
				quote.healthPlan().rootDefinition().id.toString(),
				requestId,
				quote.quoteId(),
				quote.definitionHash(),
				quote.durationTicks(),
				quote.arenaHalfSize(),
				Payments.of(player, quote),
				quote.draftBudget().nodeCostUnits(quote.nodeSummary()),
				quote.analysis().totalSpawnUpperBound(),
				quote.analysis().projectileTicks(),
				quote.analysis().maxSpawnPerTick(),
				quote.analysis().peakAliveUpperBound(),
				quote.analysis().hookExecutionUpperBound(),
				quote.rewardDurationTicks(),
				quote.spellHp(),
				quote.specialNodeQuota(),
				quote.nodeSummary().ordinaryNodes(),
				quote.draftBudget().freeNodeCount(),
				quote.nodeSummary().experimentalNodes(),
				quote.nodeSummary().operatorOnlyNodes(),
				Math.min(quote.maxSpawnPerTickBudget(), limits.maxSpawnPerTick()),
				Math.min(quote.draftBudget().maxPeakAlive(), limits.maxPeakAlive()),
				Math.min(quote.draftBudget().maxProjectileTicks(), limits.maxProjectileTicks()),
				Math.min(quote.draftBudget().maxHookExecutions(), limits.maxHookExecutions()),
				quote.analysis().requiredCapabilities().toString(),
				YHModConfig.COMMON.certificationBudgetMultiplier.get()
		);
	}

	@Override
	public void handle(Player player) {
		CertificationClientHandler.acceptQuote(this);
	}
}
