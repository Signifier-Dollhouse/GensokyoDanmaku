package vibe.liteming.gensokyodanmaku.content.spell.certification;


import vibe.liteming.gensokyodanmaku.content.spell.analysis.CertificationActionPlacement;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysis;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysisLimits;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysisProfile;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalyzer;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysisException;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCapability;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCapabilityPolicies;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellDraftBudget;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCardRank;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHash;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHealthPlan;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellItemCost;
import vibe.liteming.gensokyodanmaku.content.spell.payment.PaymentReceipt;
import vibe.liteming.gensokyodanmaku.content.spell.payment.PaymentResult;
import vibe.liteming.gensokyodanmaku.content.spell.payment.SpellCostContext;
import vibe.liteming.gensokyodanmaku.content.spell.payment.SpellPaymentRouter;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

/**
 * Certification service: quote computation and trial startup (design doc §5.2-5.4,
 * §13 cost model, §18 protocol). Server-authoritative; every parameter is
 * re-clamped here.
 */
public final class CertificationService {

	private static final Logger LOGGER = LoggerFactory.getLogger("YoukaiHomecoming/Certification");

	private CertificationService() {
	}

	// ------------------------------------------------------------ quote

	public static CertificationQuote quote(ServerPlayer player, SpellDefinition definition) {
		return quote(player, definition, false);
	}

	/** OP-only /yhdev quote: keeps certification limits but permits operator actions. */
	public static CertificationQuote quoteOperatorTest(ServerPlayer player, SpellDefinition definition) {
		return quote(player, definition, true);
	}

	private static CertificationQuote quote(ServerPlayer player, SpellDefinition definition,
									 boolean operatorTest) {
		if (definition.itemForm.cardType() == SpellCardType.NON_SPELL) {
			throw new SpellAnalysisException("Non-spells do not enter certification");
		}
		CertificationActionPlacement.validate(definition);
		// The plan selects the same success path the trial will play.
		SpellHealthPlan healthPlan = SpellHealthPlan.analyze(definition, spellId -> {
			SpellDefinition dependency =
					vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry.get(spellId);
			if (dependency != null) CertificationActionPlacement.validate(dependency);
			return dependency;
		});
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
		return price(player, healthPlan, budget, nodes, analysis, operatorTest, maxSpawnPerTickBudget, player.level().getGameTime());
	}

	/** Finalize the server offer after validation, using only the frozen plan and the player's budget. */
	static CertificationQuote price(ServerPlayer player, SpellHealthPlan healthPlan, SpellDraftBudget budget,
			SpecialNodeCounter.Summary nodes, SpellAnalysis analysis, boolean operatorTest, int maxSpawnPerTickBudget,
			long gameTime) {
		int durationTicks = healthPlan.totalDurationTicks();
		double halfSize = YHModConfig.COMMON.certificationFixedArenaHalfSize.get();
		String hash = SpellHash.canonicalBundleHash(healthPlan.definitions());
		// Start fee is a fixed anti-spam toll (design §14), decoupled from spell power —
		// spam protection lives in maxConcurrentTrials and quote expiration.
		long startCost = operatorTest ? 0 : YHModConfig.COMMON.certificationStartCostUnits.get();
		// Cast/issue cost is duration-driven: 100-tick minimum, then
		// +0.2 BOMB / +1 XP per additional 20 ticks.
		int rewardDuration = rewardDurationTicks(durationTicks);
		long castCost = certifiedCost(healthPlan, budget, nodes);
		long issueCost = YHModConfig.COMMON.certificationIssueFeeEnabled.get() ? castCost : 0;
		// Resolve once. Config reloads during the trial must not switch the currency at checkout.
		var start = SpellPaymentRouter.quote(player, startCost, SpellCostContext.CERTIFICATION_START);
		var issue = issueCost > 0 ? SpellPaymentRouter.quote(player, issueCost, SpellCostContext.CERTIFICATION_ISSUE) : null;
		return new CertificationQuote(UUID.randomUUID().toString(), hash, durationTicks, halfSize,
				start, issue, YHModConfig.COMMON.certificationRefundOnFailure.get(), castCost, rewardDuration,
				healthPlan.totalHealth(), budget.legacyExperimentalQuota(), budget, nodes,
				operatorTest, healthPlan, analysis, maxSpawnPerTickBudget, gameTime);
	}

	@Nullable
	private static SpellDraftBudget draftBudget(ServerPlayer player, SpellDefinition definition) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem
					&& !vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.isComplete(stack)
					&& !CertifiedSpellValidator.isCertified(stack)) {
				ResourceLocation bound = vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getSpellId(stack);
				if (bound != null && definition.id != null && definition.id.equals(bound)) {
					return vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getDraftBudget(stack);
				}
			}
		}
		return null;
	}

	@Nullable
	private static SpellCardRank draftRank(ServerPlayer player, SpellDefinition definition) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem
					&& !vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.isComplete(stack)
					&& !CertifiedSpellValidator.isCertified(stack)) {
				ResourceLocation bound = vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getSpellId(stack);
				if (bound != null && definition.id != null && definition.id.equals(bound)) {
					return vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getRank(stack);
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

	public static boolean hasUnfinishedDraft(ServerPlayer player, @Nullable ResourceLocation definitionId) {
		return !findUnfinishedDraft(player, definitionId).isEmpty();
	}

	public static ItemStack findUnfinishedDraft(ServerPlayer player, @Nullable ResourceLocation definitionId) {
		if (definitionId == null) return ItemStack.EMPTY;
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem
					&& definitionId.equals(
					vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getSpellId(stack))
					&& !vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.isComplete(stack)
					&& !vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator.isCertified(stack)) {
				return stack;
			}
		}
		return ItemStack.EMPTY;
	}

	public static int clampDuration(int requested) {
		return Math.max(0, Math.min(1200, requested));
	}

	// ------------------------------------------------------------ start

	/**
	 * Pays the start fee and spawns the certification enemy. The definition is
	 * resolved from the quote cache — the start request only carries the quoteId,
	 * so the client can never swap the definition (design doc §18).
	 */
	public static boolean start(ServerPlayer player, CertificationQuote quote) {
		if (!YHModConfig.COMMON.certificationEnabled.get()) {
			LOGGER.info("[YH] start rejected: certification disabled in config");
			return false;
		}
		if (inRealBattle(player)) {
			// D15: a real boss battle or PvP duel is running — cannot start a
			// certification. A plain forced combat (player-declared or leftover)
			// is taken over by the certification instead.
			LOGGER.info("[YH] start rejected: player is in a real battle (D15)");
			return false;
		}
		if (CertificationManager.INSTANCE.hasActiveTrial(player)) {
			LOGGER.info("[YH] start rejected: player already has an active trial");
			return false;
		}
		if (!hasUnfinishedDraft(player, quote.healthPlan().rootDefinition().id)) {
			LOGGER.info("[YH] start rejected: matching unfinished draft is no longer present");
			return false;
		}
		if (quote.operatorTest() || !quoteCostsMatchCurrentConfig(quote)) return false;
		PaymentResult payment = SpellPaymentRouter.payQuoted(player, quote.startPayment());
		if (!payment.success()) {
			LOGGER.info("[YH] start rejected: payment failed: {}", payment);
			return false;
		}
		boolean started = spawnTrial(player, quote, payment.receipt(), quote.spellHp(),
				quote.healthPlan().rootDefinition().itemForm.cardType() == SpellCardType.TIMEOUT_SPELL, true);
		LOGGER.info("[YH] start result: started={} cost={} hash={}",
				started, quote.startCostUnits(), quote.definitionHash().substring(0, Math.min(8, quote.definitionHash().length())));
		return started;
	}

	/** A real opponent battle (Youkai session or PvP duel); forced combat alone is fine. */
	static boolean inRealBattle(ServerPlayer player) {
		var cap = vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability.HOLDER.get(player);
		return cap.hasActiveOpponentSession();
	}

	/** OP test path: starts without paying the start fee. */
	public static boolean startFree(ServerPlayer player, CertificationQuote quote) {
		return startFree(player, quote, (float) quote.spellHp());
	}

	/** OP test path with optional break health; null means no-hit survival completion. */
	public static boolean startFree(ServerPlayer player, CertificationQuote quote, @Nullable Float breakHealth) {
		if (!YHModConfig.COMMON.certificationEnabled.get()) return false;
		if (inRealBattle(player)) return false;
		if (CertificationManager.INSTANCE.hasActiveTrial(player)) return false;
		int hp = breakHealth == null ? quote.spellHp() : Math.max(1, Math.round(breakHealth));
		return spawnTrial(player, quote, null, hp, breakHealth == null, false);
	}

	private static boolean spawnTrial(ServerPlayer player, CertificationQuote quote,
									  @Nullable PaymentReceipt startReceipt, int breakHealth,
									  boolean timeoutCompletes, boolean requireDraft) {
		SpellCertificationEntity entity = null;
		CertificationController registered = null;
		ItemStack consumed = null;
		boolean prepared = false;
		try {
			SpellDefinition definition = CertificationManager.INSTANCE.getQuoteDefinition(quote.quoteId());
			if (definition == null) return false;
			// Revalidate after payment callbacks before taking a draft.
			if (inRealBattle(player) || !quote.definitionHash().equals(SpellHash.canonicalBundleHash(quote.healthPlan().definitions()))
					|| quote.durationTicks() != clampDuration(quote.durationTicks())
					|| quote.arenaHalfSize() != YHModConfig.COMMON.certificationFixedArenaHalfSize.get()
					|| !quoteStillValid(player, quote, requireDraft)) return false;
			if (requireDraft) {
				consumed = consumeDraft(player, definition.id, quote.draftBudget());
				if (consumed == null) return false;
			}
			String definitionHash = quote.definitionHash();
			long movementSeed = player.level().random.nextLong();
			entity = new SpellCertificationEntity(
					GDMEntities.SPELL_CERTIFICATION.get(), player.level());
			// plain spell HP: the enemy's max health comes from the spell definition
			var maxHealth = entity.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
			if (maxHealth != null) {
				maxHealth.setBaseValue(Math.max(1, breakHealth));
			}
			entity.initializeSpellHealth(Math.max(1, breakHealth));
			// the certification enemy glows so the player can always find their target
			entity.setGlowingTag(true);
			entity.setPos(player.position());
			entity.initCertification(player, definition, definitionHash, quote, movementSeed, timeoutCompletes);
			var controller = entity.controller();
			if (consumed != null) controller.setConsumedDraft(consumed);
			if (startReceipt != null) controller.setStartReceipt(startReceipt);
			if (!CertificationManager.INSTANCE.register(player, controller)) return false;
			// From here even synchronous removal during join settles through this controller.
			registered = controller;
			if (!player.level().addFreshEntity(entity) || inRealBattle(player) || entity.isRemoved()
					|| controller.state() != CertificationState.DEPOSIT_PAID) return false;
			vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer.clear(player);
			controller.beginPrepare();
			prepared = !entity.isRemoved() && controller.state() == CertificationState.PREPARE;
			return prepared;
		} catch (RuntimeException ex) {
			LOGGER.error("Cannot prepare certification trial", ex);
			return false;
		} finally {
			if (registered == null) {
				try {
					if (startReceipt != null) SpellPaymentRouter.refund(player, startReceipt);
				} finally {
					returnConsumedDraft(player, consumed);
				}
			} else if (!prepared) {
				try {
					registered.abortIfUnfinished();
				} finally {
					entity.discard();
				}
			}
		}
	}

	private static long certifiedCost(SpellHealthPlan plan, SpellDraftBudget budget, SpecialNodeCounter.Summary nodes) {
		long durationCost = vibe.liteming.gensokyodanmaku.content.spell.payment.CastCost.unitsForDuration(
				rewardDurationTicks(plan.totalDurationTicks()));
		return SpellItemCost.scaleTypeCost(saturatedAdd(durationCost, budget.nodeCostUnits(nodes)),
				plan.rootDefinition().itemForm.cardType(), SpellCostContext.SPELL_CAST_NON_STG);
	}

	private static boolean quoteCostsMatchCurrentConfig(CertificationQuote quote) {
		long castCost = certifiedCost(quote.healthPlan(), quote.draftBudget(), quote.nodeSummary());
		long issueCost = YHModConfig.COMMON.certificationIssueFeeEnabled.get() ? castCost : 0;
		return quote.rewardDurationTicks() == rewardDurationTicks(quote.durationTicks())
				&& quote.castCostUnits() == castCost && quote.issueCostUnits() == issueCost;
	}

	private static boolean quoteStillValid(ServerPlayer player, CertificationQuote quote, boolean requireDraft) {
		if (quote.draftBudget() == null || quote.nodeSummary() == null || !quoteCostsMatchCurrentConfig(quote)) {
			return false;
		}
		if (requireDraft) {
			SpellDraftBudget current = draftBudget(player, quote.healthPlan().rootDefinition());
			if (!quote.draftBudget().equals(current)) return false;
		}
		try {
			SpecialNodeCounter.Summary currentNodes = SpecialNodeCounter.summarize(
					quote.healthPlan().definitions().values());
			if (!quote.nodeSummary().equals(currentNodes)) return false;
			SpellAnalysis currentAnalysis = quote.operatorTest()
					? analyzePlan(quote.healthPlan(), true, java.util.Set.of())
					: analyzeSurvivalPlan(quote.healthPlan(), quote.draftBudget(), currentNodes);
			SpellCardRank rank = quote.operatorTest() ? null : draftRank(player, quote.healthPlan().rootDefinition());
			if (!quote.operatorTest() && rank == null) return false;
			if (!quote.operatorTest()) {
				int expectedBudget = quote.draftBudget().maxSpawnPerTickForPower(rank,
						GrazeHelper.getEffectivePowerLevel(player));
				if (quote.maxSpawnPerTickBudget() != expectedBudget) return false;
			}
			quote.draftBudget().validatePerformance(currentAnalysis, SpellAnalysisLimits.certification(), rank,
					quote.operatorTest() ? 0 : GrazeHelper.getEffectivePowerLevel(player));
			return true;
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	/**
	 * Removes one draft card (unfinished dynamic spell, not certified/complete)
	 * bound to this definition from the player's inventory; returns a copy for
	 * the fail-return. Null when no draft card is held (e.g. operator give cards).
	 */
	@Nullable
	private static ItemStack consumeDraft(ServerPlayer player, ResourceLocation definitionId,
			SpellDraftBudget expectedBudget) {
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			ItemStack stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem
					&& definitionId != null && definitionId.equals(
					vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getSpellId(stack))
					&& !vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.isComplete(stack)
					&& !vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator.isCertified(stack)
					&& expectedBudget.equals(vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getDraftBudget(stack))) {
				ItemStack copy = stack.copy();
				stack.shrink(1);
				return copy;
			}
		}
		return null;
	}

	private static void returnConsumedDraft(ServerPlayer player, @Nullable ItemStack stack) {
		if (stack != null && !stack.isEmpty()) {
			PendingRewardStorage.returnToPlayer(player, UUID.randomUUID(), stack);
		}
	}

	public static ResourceLocation startProvider() {
		return ResourceLocation.parse(YHModConfig.COMMON.certificationStartPaymentProvider.get());
	}

	/**
	 * Certified reward duration is the exact health-plan timeout preview.
	 */
	public static int rewardDurationTicks(int certifiedDurationTicks) {
		return Math.max(0, Math.min(1200, certifiedDurationTicks));
	}

	private static SpellAnalysis analyzePlan(SpellHealthPlan plan, boolean operatorTest,
			java.util.Set<vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCapability> extraAllowed) {
		SpellAnalysisLimits configured = SpellAnalysisLimits.certification();
		// A health-plan quote is a finite trial. Project recurring work over the
		// successful path duration, while keeping the configured window for explicit
		// no-timeout plans and legacy definitions without a health declaration.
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

	static SpellAnalysis validateCertifiedPlan(SpellHealthPlan plan, SpellDraftBudget budget) {
		return analyzeSurvivalPlan(plan, budget,
				SpecialNodeCounter.summarize(plan.definitions().values()));
	}

	private static long saturatedAdd(long a, long b) {
		if (b <= 0) return a;
		return a > Long.MAX_VALUE - b ? Long.MAX_VALUE : a + b;
	}
}
