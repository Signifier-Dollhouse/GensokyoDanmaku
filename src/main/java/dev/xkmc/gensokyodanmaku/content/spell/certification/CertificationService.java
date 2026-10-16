package dev.xkmc.gensokyodanmaku.content.spell.certification;

import dev.xkmc.gensokyodanmaku.content.spell.analysis.CertificationActionPlacement;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellAnalysis;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellAnalysisLimits;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellAnalysisProfile;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellAnalyzer;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellAnalysisException;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellCapability;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellCapabilityPolicies;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellDraftBudget;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellCardRank;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellHash;
import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellHealthPlan;
import dev.xkmc.gensokyodanmaku.content.spell.definition.SpellDefinition;
import dev.xkmc.gensokyodanmaku.content.spell.definition.SpellCardType;
import dev.xkmc.gensokyodanmaku.content.item.danmaku.SpellItemCost;
import dev.xkmc.gensokyodanmaku.content.spell.payment.CastCost;
import dev.xkmc.gensokyodanmaku.content.spell.payment.SpellCostContext;
import dev.xkmc.gensokyodanmaku.init.data.YHModConfig;
import dev.xkmc.gensokyodanmaku.content.capability.GrazeHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

public final class CertificationService {

	private static final Logger LOGGER = LoggerFactory.getLogger("GensokyoDanmaku/Certification");

	private CertificationService() {
	}

	public static CertificationQuote quote(ServerPlayer player, SpellDefinition definition) {
		return quote(player, definition, false);
	}

	public static CertificationQuote quoteOperatorTest(ServerPlayer player, SpellDefinition definition) {
		return quote(player, definition, true);
	}

	private static CertificationQuote quote(ServerPlayer player, SpellDefinition definition, boolean operatorTest) {
		if (definition.itemForm.cardType() == SpellCardType.NON_SPELL) {
			throw new SpellAnalysisException("Non-spells do not enter certification");
		}
		CertificationActionPlacement.validate(definition);
		SpellHealthPlan healthPlan = SpellHealthPlan.analyze(definition, spellId -> {
			SpellDefinition dependency = dev.xkmc.gensokyodanmaku.content.spell.runtime.SpellRegistry.get(spellId);
			if (dependency != null) CertificationActionPlacement.validate(dependency);
			return dependency;
		});
		int durationTicks = healthPlan.totalDurationTicks();
		int spellHp = healthPlan.totalHealth();
		double halfSize = YHModConfig.COMMON.certificationFixedArenaHalfSize.get();
		SpecialNodeCounter.Summary nodes = SpecialNodeCounter.summarize(healthPlan.definitions().values());
		SpellDraftBudget budget;
		SpellAnalysis analysis;
		if (operatorTest) {
			analysis = analyzePlan(healthPlan, true, java.util.Set.of());
			budget = operatorBudget(nodes);
		} else {
			budget = draftBudget(player, definition);
			if (budget == null) throw new SpellAnalysisException("Certification rejected: matching draft budget missing");
			analysis = analyzeSurvivalPlan(healthPlan, budget, nodes);
		}
		SpellCardRank rank = operatorTest ? null : draftRank(player, definition);
		if (!operatorTest && rank == null) {
			throw new SpellAnalysisException("Certification rejected: matching draft rank missing");
		}
		budget.validatePerformance(analysis, SpellAnalysisLimits.certification(), rank,
				operatorTest ? 0 : GrazeHelper.getEffectivePowerLevel(player));
		int maxSpawnPerTickBudget = operatorTest ? budget.maxSpawnPerTick()
				: budget.maxSpawnPerTickForPower(rank, GrazeHelper.getEffectivePowerLevel(player));
		String hash = SpellHash.canonicalBundleHash(healthPlan.definitions());
		long startCost = YHModConfig.COMMON.certificationStartCostUnits.get();
		int rewardDuration = rewardDurationTicks(durationTicks);
		long durationCost = CastCost.unitsForDuration(rewardDuration);
		long castCost = saturatedAdd(durationCost, budget.nodeCostUnits(nodes));
		castCost = SpellItemCost.scaleTypeCost(castCost, definition.itemForm.cardType(),
				SpellCostContext.SPELL_CAST_NON_STG);
		long issueCost = YHModConfig.COMMON.certificationIssueFeeEnabled.get() ? castCost : 0;
		return new CertificationQuote(UUID.randomUUID().toString(), hash, durationTicks, halfSize,
				startCost, issueCost, castCost, rewardDuration,
				spellHp, budget.legacyExperimentalQuota(), budget, nodes,
				operatorTest, healthPlan, analysis, maxSpawnPerTickBudget, player.level().getGameTime());
	}

	@Nullable
	private static SpellDraftBudget draftBudget(ServerPlayer player, SpellDefinition definition) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem
					&& !dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.isComplete(stack)
					&& !CertifiedSpellValidator.isCertified(stack)) {
				ResourceLocation bound = dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getSpellId(stack);
				if (bound != null && definition.id != null && definition.id.equals(bound)) {
					return dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getDraftBudget(stack);
				}
			}
		}
		return null;
	}

	@Nullable
	private static SpellCardRank draftRank(ServerPlayer player, SpellDefinition definition) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem
					&& !dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.isComplete(stack)
					&& !CertifiedSpellValidator.isCertified(stack)) {
				ResourceLocation bound = dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getSpellId(stack);
				if (bound != null && definition.id != null && definition.id.equals(bound)) {
					return dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getRank(stack);
				}
			}
		}
		return null;
	}

	private static SpellDraftBudget operatorBudget(SpecialNodeCounter.Summary nodes) {
		SpellAnalysisLimits limits = SpellAnalysisLimits.certification();
		return new SpellDraftBudget(nodes.ordinaryNodes(), limits.maxSpawnPerTick(),
				limits.maxPeakAlive(), limits.maxProjectileTicks(), limits.maxHookExecutions(),
				nodes.experimentalCount(SpellCapability.TELEPORT),
				nodes.experimentalCount(SpellCapability.ERASE_ENEMY_DANMAKU),
				nodes.experimentalCount(SpellCapability.CLEAR_SCREEN),
				nodes.experimentalCount(SpellCapability.BOSS_ON_DAMAGE),
				nodes.experimentalCount(SpellCapability.CONFINED_TARGET),
				nodes.experimentalCount(SpellCapability.EXPERIMENTAL_FIRE), 0);
	}

	public static int rewardDurationTicks(int certifiedDurationTicks) {
		return Math.max(0, Math.min(1200, certifiedDurationTicks));
	}

	private static SpellAnalysis analyzePlan(SpellHealthPlan plan, boolean operatorTest,
			java.util.Set<SpellCapability> extraAllowed) {
		SpellAnalysisLimits configured = SpellAnalysisLimits.certification();
		long projectionWindow = plan.totalDurationTicks() > 0
				? Math.min(configured.certificationWindowTicks(), plan.totalDurationTicks())
				: configured.certificationWindowTicks();
		SpellAnalysisLimits limits = configured.withCertificationWindow(projectionWindow);
		List<SpellAnalysis> analyses = new ArrayList<>();
		for (SpellDefinition definition : plan.definitions().values()) {
			analyses.add(operatorTest
					? SpellAnalyzer.analyzeOperatorTest(definition, limits)
					: SpellAnalyzer.analyze(definition, SpellAnalysisProfile.CERTIFICATION,
						limits, extraAllowed));
		}
		return SpellAnalysis.combine(analyses);
	}

	private static SpellAnalysis analyzeSurvivalPlan(SpellHealthPlan plan, SpellDraftBudget budget,
			SpecialNodeCounter.Summary nodes) {
		if (nodes.operatorOnlyNodes() > 0) {
			throw new SpellAnalysisException("Certification rejected: OP-only nodes " + nodes.operatorOnlyNodes());
		}
		if (nodes.deniedNodes() > 0) {
			throw new SpellAnalysisException("Certification rejected: denied nodes " + nodes.deniedNodes());
		}
		if (!budget.permitsExperimental(nodes)) {
			throw new SpellAnalysisException("Certification rejected: experimental capability grants exceeded");
		}
		java.util.Set<SpellCapability> granted = nodes.experimentalNodes() > 0
				? SpellCapabilityPolicies.experimentalCapabilities() : java.util.Set.of();
		return analyzePlan(plan, false, granted);
	}

	private static long saturatedAdd(long a, long b) {
		if (b <= 0) return a;
		return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
	}
}
