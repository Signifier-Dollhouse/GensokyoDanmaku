package vibe.liteming.gensokyodanmaku.content.spell.certification;

import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysis;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHealthPlan;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellDraftBudget;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter;

public record CertificationQuote(
		String quoteId,
		String definitionHash,
		int durationTicks,
		double arenaHalfSize,
		long startCostUnits,
		long issueCostUnits,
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
}
