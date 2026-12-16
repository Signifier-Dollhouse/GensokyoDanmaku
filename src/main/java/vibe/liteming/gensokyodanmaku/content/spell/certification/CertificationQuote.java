package vibe.liteming.gensokyodanmaku.content.spell.certification;

import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysis;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHealthPlan;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellDraftBudget;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter;
import vibe.liteming.gensokyodanmaku.content.spell.payment.PaymentQuote;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;

public record CertificationQuote(
		String quoteId,
		String definitionHash,
		int durationTicks,
		double arenaHalfSize,
		PaymentQuote startPayment,
		@Nullable PaymentQuote issuePayment,
		double refundRatio,
		long castCostUnits,
		int rewardDurationTicks,
		int spellHp,
		int specialNodeQuota,
		SpellDraftBudget draftBudget,
		SpecialNodeCounter.Summary nodeSummary,
		boolean operatorTest,
		SpellHealthPlan healthPlan,
		SpellAnalysis analysis,
		int maxSpawnPerTickBudget,
		long issuedAtGameTime
) {
	public long startCostUnits() {
		return startPayment.costUnits();
	}

	public long issueCostUnits() {
		return issuePayment == null ? 0 : issuePayment.costUnits();
	}

	/** Preview the default refund, then apply the same rule to the actual receipt at settlement. */
	public long failureRefund(long paidAmount) {
		// Use the configured decimal percentage before truncating to a whole provider unit.
		return BigDecimal.valueOf(paidAmount).multiply(BigDecimal.valueOf(refundRatio)).longValue();
	}
}
