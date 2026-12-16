package vibe.liteming.gensokyodanmaku.content.spell.certification;


import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHealthPlan;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.content.spell.payment.PaymentReceipt;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.content.spell.payment.SpellPaymentRouter;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntime;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellMovementDirective;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Server-authoritative certification state machine (design doc §7).
 * <p>
 * DRAFT → QUOTED → DEPOSIT_PAID → PREPARE → ACTIVE → SUCCESS|FAILED|ABORTED|
 * SYSTEM_ERROR. Every transition validates preconditions; cleanup is unified so
 * /kill, unload, disconnect or dimension changes never leak virtual danmaku.
 */
public class CertificationController {
	private static final int DISPLAY_ITEM_SYNC_INTERVAL = 2;

	private final SpellCertificationEntity entity;
	private final ServerPlayer author;
	private final UUID authorId;
	private final SpellDefinition definition;
	private final SpellHealthPlan healthPlan;
	private final String definitionHash;
	private final CertificationQuote quote;
	private final CertificationArena arena;
	private final long movementSeed;
	private final CertificationEnemyMovement movement;
	private final boolean timeoutCompletes;
	private final net.minecraft.server.level.ServerBossEvent bossEvent = new net.minecraft.server.level.ServerBossEvent(
			Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);

	private CertificationState state = CertificationState.DEPOSIT_PAID;
	private int countdown;
	private int elapsedTicks;
	private boolean survivedLastSegment;
	private int successTicks;
	private int activeThreatTicks;
	@Nullable private CertificationFailReason failReason;
	private @Nullable PaymentReceipt startReceipt;
	private boolean combatOwnedByCertification;
	private boolean issuing;
	@Nullable private String snapshotHash;
	private final UUID draftReturnId = UUID.randomUUID();
	/** The draft card consumed at trial start; returned (same path as the reward) when the trial fails. */
	@Nullable private ItemStack consumedDraft;
	/** Floating spell-card display following the (invisible) certification enemy. */
	@Nullable private CertifiedSpellRewardService.SpellDisplayItem displayItem;

	public void setStartReceipt(PaymentReceipt receipt) {
		this.startReceipt = receipt;
	}

	public void setSnapshotHash(@Nullable String photoHash) {
		if (photoHash == null || photoHash.isBlank()) return;
		this.snapshotHash = photoHash;
		if (consumedDraft != null && !consumedDraft.isEmpty()) {
			DynamicSpellItem.setCardFaceHash(consumedDraft, photoHash);
			DynamicSpellItem.setCardFaceRefreshRequired(consumedDraft, false);
		}
		if (displayItem != null && !displayItem.isRemoved()) {
			ItemStack current = displayItem.getSlot(0).get().copy();
			if (!current.isEmpty()) {
				DynamicSpellItem.setCardFaceHash(current, photoHash);
				displayItem.getSlot(0).set(current);
			}
		}
	}

	@Nullable
	public String snapshotHash() {
		return snapshotHash;
	}

	/** The draft card consumed at trial start; returned on failure. */
	public void setConsumedDraft(ItemStack draft) {
		this.consumedDraft = draft.copy();
		String existing = DynamicSpellItem.getCardFaceHash(consumedDraft);
		if (existing != null && !existing.isBlank()) {
			if (this.snapshotHash == null) this.snapshotHash = existing;
		} else {
			DynamicSpellItem.setCardFaceHash(consumedDraft, definitionHash);
		}
	}

	void copyDraftArtworkTo(ItemStack stack) {
		if (snapshotHash != null && !snapshotHash.isBlank()) {
			DynamicSpellItem.setCardFaceHash(stack, snapshotHash);
		}
	}
	@Nullable private Vec3 lastPlayerPos;
	private long lastSyncTick = -1;

	public CertificationController(SpellCertificationEntity entity, ServerPlayer author,
								   SpellDefinition definition, String definitionHash,
								   CertificationQuote quote, long movementSeed, boolean timeoutCompletes) {
		this.entity = entity;
		this.author = author;
		this.authorId = author.getUUID();
		this.definition = definition;
		this.healthPlan = quote.healthPlan();
		this.definitionHash = definitionHash;
		this.quote = quote;
		this.arena = new CertificationArena(entity.position(), quote.arenaHalfSize());
		this.movementSeed = movementSeed;
		this.movement = new CertificationEnemyMovement(arena, movementSeed);
		this.timeoutCompletes = timeoutCompletes;
	}

	// ------------------------------------------------------------ accessors

	public CertificationState state() {
		return state;
	}

	public boolean occupiesCombat() {
		return state == CertificationState.PREPARE || state == CertificationState.ACTIVE;
	}

	public boolean isActive() {
		return state == CertificationState.ACTIVE;
	}

	public boolean isSuccess() {
		return state == CertificationState.SUCCESS;
	}

	public int elapsedTicks() {
		return elapsedTicks;
	}

	public SpellDefinition definition() { return definition; }
	public SpellHealthPlan healthPlan() { return healthPlan; }
	public CertificationQuote quote() { return quote; }
	public int targetTicks() {
		return quote.durationTicks();
	}

	public int spellHp() {
		return quote.spellHp();
	}

	public boolean canBeBroken() {
		return !timeoutCompletes;
	}

	@Nullable
	public CertificationFailReason failReason() {
		return failReason;
	}

	public ServerPlayer author() {
		return author;
	}

	public UUID authorId() {
		return authorId;
	}

	public String definitionHash() {
		return definitionHash;
	}

	public long movementSeed() {
		return movementSeed;
	}

	/**
	 * Applies the directive selected by the just-finished spell tick to the
	 * certification entity. The submitted spell belongs to the certification
	 * enemy; it must not take ownership of the player's input movement.
	 */
	public void applySpellMovement(SpellCertificationEntity e, SpellMovementDirective directive) {
		if (state != CertificationState.ACTIVE) return;
		SpellMovementDirective.Mode mode = directive.mode();
		if (mode == SpellMovementDirective.Mode.RANDOM) {
			movement.tick(e);
			return;
		}

		if (mode == SpellMovementDirective.Mode.NONE) {
			e.setDeltaMovement(Vec3.ZERO);
			return;
		}

		Vec3 displacement = directive.displacement();
		double max = YHModConfig.COMMON.certificationMaxDisplacementPerTick.get();
		if (displacement.lengthSqr() > max * max) {
			displacement = displacement.normalize().scale(max);
		}
		Vec3 next = e.position().add(displacement);
		Vec3 bounded = arena.clamp(next, YHModConfig.COMMON.certificationEnemyBoundaryMargin.get());
		Vec3 delta = bounded.subtract(e.position());
		if (delta.lengthSqr() > 1.0e-8) {
			e.move(MoverType.SELF, delta);
		}
		e.setDeltaMovement(Vec3.ZERO);
	}

	// ------------------------------------------------------------ lifecycle

	public void beginPrepare() {
		if (state != CertificationState.DEPOSIT_PAID) return;
		state = CertificationState.PREPARE;
		countdown = YHModConfig.COMMON.certificationCountdownTicks.get();
		bossEvent.addPlayer(author);
		bossEvent.setVisible(true);
		// the author becomes the enemy's target so spell aim (AimMode.Target) works,
		// and enters STG combat state so the battle circle / resources display (D3/D4)
		entity.targets.add(author);
		var cap = GrazeCapability.HOLDER.get(author);
		combatOwnedByCertification = true;
		cap.setCertificationCombat(true);
		cap.sync();
		// the floating spell card: the consumed draft (or a blank card) hovers at
		// the enemy's spot — the only visible representation of the enemy
		if (!(entity.level() instanceof net.minecraft.server.level.ServerLevel level)) {
			logState("begin prepare");
			author.displayClientMessage(vibe.liteming.gensokyodanmaku.init.data.YHLangData.CERT_PREPARE.get(countdown / 20), false);
			syncState();
			return;
		}
		ItemStack shown = consumedDraft != null && !consumedDraft.isEmpty()
				? consumedDraft.copy()
				: new ItemStack(vibe.liteming.gensokyodanmaku.init.registrate.YHDanmaku.DYNAMIC_SPELL.get());
		String faceHash = snapshotHash != null && !snapshotHash.isBlank() ? snapshotHash : definitionHash;
		DynamicSpellItem.setCardFaceHash(shown, faceHash);
		displayItem = new vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellRewardService.SpellDisplayItem(
				level, entity.getX(), entity.getY() + 0.5, entity.getZ(), shown);
		if (!level.addFreshEntity(displayItem) || displayItem == null || displayItem.isRemoved()) {
			fail(entity, CertificationFailReason.SYSTEM_ERROR);
			return;
		}
		logState("begin prepare");
		author.displayClientMessage(vibe.liteming.gensokyodanmaku.init.data.YHLangData.CERT_PREPARE.get(countdown / 20), false);
		syncState();
	}

	private void logState(String event) {
		vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku.LOGGER.info(
				"[Certification] {} state={} elapsed={}/{} threat={}",
				event, state, elapsedTicks, quote.durationTicks(), activeThreatTicks);
	}

	public void tick(SpellCertificationEntity e) {
		if (e.level().isClientSide) return;
		// lock-on: the certification enemy always faces the player while the
		// trial prepares or runs (death animation takes over afterwards)
		if (state == CertificationState.PREPARE || state == CertificationState.ACTIVE) {
			e.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
					author.getEyePosition());
		}
		long gameTime = e.level().getGameTime();
		if (gameTime - lastSyncTick >= 20) {
			lastSyncTick = gameTime;
			syncState();
		}
		switch (state) {
			case PREPARE -> tickPrepare(e);
			case ACTIVE -> tickActive(e);
			case SUCCESS -> tickSuccess(e);
			case FAILED, ABORTED, SYSTEM_ERROR -> tickTerminal(e);
			default -> {
			}
		}
	}

	/** Project the card after this tick's authoritative enemy movement. */
	public void syncDisplayItem(SpellCertificationEntity e) {
		if (displayItem != null && !displayItem.isRemoved()) {
			displayItem.setPos(e.getX(), e.getY() + 0.5, e.getZ());
			if (e.level() instanceof net.minecraft.server.level.ServerLevel level
					&& e.tickCount % DISPLAY_ITEM_SYNC_INTERVAL == 0) {
				level.getChunkSource().broadcastAndSend(displayItem,
						new net.minecraft.network.protocol.game.ClientboundTeleportEntityPacket(displayItem));
			}
		}
	}

	private void tickPrepare(SpellCertificationEntity e) {
		if (!checkAliveAndConnected()) {
			fail(e, CertificationFailReason.EXITED);
			return;
		}
		if (CertificationService.inRealBattle(author)) {
			fail(e, CertificationFailReason.OTHER_BATTLE);
			return;
		}
		if (--countdown <= 0) {
			vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer.clearActiveSpellCards(author);
			state = CertificationState.ACTIVE;
			// aiStep runs the first spell tick immediately after this transition.
			elapsedTicks = 1;
			survivedLastSegment = false;
			activeThreatTicks = 0;
			lastPlayerPos = author.position();
			// fresh runtime: spell loops are restarted by the controller (D6/D5)
			e.setSpellRuntime(new SpellRuntime(definition,
					healthPlan::resolve,
					healthPlan));
			logState("active start");
			author.displayClientMessage(quote.durationTicks() > 0
					? YHLangData.CERT_ACTIVE.get((quote.durationTicks() + 19) / 20)
					: YHLangData.CERT_ACTIVE_INFINITE.get(), false);
			syncState();
		}
	}

	private void tickActive(SpellCertificationEntity e) {
		if (!checkAliveAndConnected()) {
			fail(e, CertificationFailReason.EXITED);
			return;
		}
		if (!arena.contains(author.position())) {
			fail(e, CertificationFailReason.OUT_OF_ARENA);
			return;
		}
		if (lastPlayerPos != null) {
			double moved = author.position().distanceToSqr(lastPlayerPos);
			double max = YHModConfig.COMMON.certificationMaxDisplacementPerTick.get();
			if (moved > max * max) {
				fail(e, CertificationFailReason.ILLEGAL_MOVE);
				return;
			}
		}
		lastPlayerPos = author.position();
		if (CertificationService.inRealBattle(author)) {
			// another boss battle entered mid-certification (D15)
			fail(e, CertificationFailReason.OTHER_BATTLE);
			return;
		}
		// controller.tick() runs before SpellCertificationEntity ticks the runtime and danmaku.
		// Checking completion before advancing elapsedTicks guarantees the final tick's runtime
		// timeout callback and projectile contacts both settle first.
		if (quote.durationTicks() > 0 && elapsedTicks >= quote.durationTicks()) {
			if (!timeoutCompletes) fail(e, CertificationFailReason.TIMEOUT);
			else if (survivedLastSegment || !requiresFinalTimeout()) success(e);
			else fail(e, CertificationFailReason.SYSTEM_ERROR);
			return;
		}
		if (e.spellRuntime == null || e.spellRuntime.isFinished()) {
			// spell naturally ended: restart it for the remaining certification time (§5.4)
			e.setSpellRuntime(new SpellRuntime(definition, healthPlan::resolve, healthPlan));
		}
		if (e.getDanmakuHolder() != null && e.getDanmakuHolder().activeProjectileCount() > 0) {
			activeThreatTicks++;
		}
		elapsedTicks++;
		if ((elapsedTicks & 63) == 0) {
			logState("tick");
		}
	}

	private void tickSuccess(SpellCertificationEntity e) {
		// Keep the entity alive through defeat -> falling -> prone.  Cleanup before
		// the presentation reaches PRONE leaves observers with a truncated defeat.
		successTicks++;
		if (e.defeatPresentationComplete()) {
			cleanup(e);
		}
	}

	private void tickTerminal(SpellCertificationEntity e) {
		cleanup(e);
	}

	// ------------------------------------------------------------ transitions

	public void onProjectileContact(ServerPlayer target) {
		if (state != CertificationState.ACTIVE) return;
		if (!target.getUUID().equals(authorId)) return;
		fail(entity, CertificationFailReason.HIT);
	}

	/**
	 * The certification enemy's plain health reached zero: the spell is broken
	 * (requires the whole run to be no-hit/no-bomb — any hit or bomb already
	 * failed the trial).
	 */
	public void onSpellBroken() {
		if (state != CertificationState.ACTIVE) return;
		if (timeoutCompletes) return;
		if (atLastSegment() || !SpellHealthPlan.hasHealthDeclaration(definition)) success(entity);
		else onTransitionFailed();
	}

	private boolean atLastSegment() {
		var runtime = entity.spellRuntime;
		var chain = healthPlan.breakChain();
		var last = chain.get(chain.size() - 1);
		return runtime != null && last.spellId().equals(runtime.getDefinition().id)
				&& last.phaseId().equals(runtime.getCurrentPhaseId());
	}

	private boolean requiresFinalTimeout() {
		return definition.itemForm.cardType() == SpellCardType.TIMEOUT_SPELL
				&& SpellHealthPlan.hasHealthDeclaration(definition);
	}

	public void onTransitionFailed() {
		if (isActive()) fail(entity, CertificationFailReason.SYSTEM_ERROR);
	}

	public void onSpellTimeout() {
		if (!isActive()) return;
		if (!timeoutCompletes) {
			fail(entity, CertificationFailReason.TIMEOUT);
		} else if (requiresFinalTimeout()) {
			if (atLastSegment() && entity.spellRuntime.getTotalTick() == quote.durationTicks()) {
				survivedLastSegment = true;
			} else {
				onTransitionFailed();
			}
		}
	}

	/** Player cast a different spell card mid-trial: no-bomb/no-hit forbids it. */
	public void onPlayerCastsOtherSpell() {
		if (state != CertificationState.ACTIVE) return;
		fail(entity, CertificationFailReason.OTHER_SPELL);
	}

	/** Player used a bomb mid-trial: no-bomb/no-hit forbids it. */
	public void onPlayerBomb() {
		if (state != CertificationState.ACTIVE) return;
		fail(entity, CertificationFailReason.BOMB);
	}

	public void abort() {
		fail(entity, CertificationFailReason.ABORTED);
	}

	public void onDisconnect() {
		fail(entity, CertificationFailReason.DISCONNECT);
		cleanup(entity);
	}

	/** Removal can arrive before a terminal tick, including during an event callback. */
	public void abortIfUnfinished() {
		try {
			fail(entity, CertificationFailReason.SYSTEM_ERROR);
		} finally {
			hideBossBar();
			CertificationManager.INSTANCE.remove(authorId, this);
		}
	}

	void onIssueFailed() {
		fail(entity, CertificationFailReason.SYSTEM_ERROR);
	}

	private void success(SpellCertificationEntity e) {
		if (!isActive() || issuing) return;
		issuing = true;
		CertifiedSpellRewardService.Issue issued = null;
		try {
			issued = CertifiedSpellRewardService.issue(e);
		} catch (RuntimeException ex) {
			GensokyoDanmaku.LOGGER.error("Failed to issue certified reward", ex);
		} finally {
			issuing = false;
		}
		if (issued == null) {
			onIssueFailed();
			return;
		}
		consumedDraft = null;
		startReceipt = null;
		state = CertificationState.SUCCESS;
		CertifiedSpellRewardService.showReward(e, author, issued.id(), issued.stack());
		successTicks = 0;
		e.eraseAllDanmaku(null);
		if (e.getDanmakuHolder() != null) e.getDanmakuHolder().clearSentQueue();
		// the floating draft display is replaced by the actual reward item
		removeDisplayItem();
		// the broken spell card plays the defeat animation: beaten for exactly
		// 1 second (defeat -> falling -> prone) before the entity is cleaned up
		e.addEffect(new net.minecraft.world.effect.MobEffectInstance(
				net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.wrapAsHolder(vibe.liteming.gensokyodanmaku.init.registrate.YHEffects.BEATEN.get()), 20, 0));
		e.beginDanmakuDefeat();
		restoreCombatState();
		logState("success");
		postCertificationEvent();
		author.displayClientMessage(vibe.liteming.gensokyodanmaku.init.data.YHLangData.CERT_SUCCESS.get(), false);
		syncState();
	}

	private void postCertificationEvent() {
		if (!net.neoforged.fml.ModList.get().isLoaded("kubejs")) return;
		vibe.liteming.gensokyodanmaku.compat.kubejs.spell.SpellScriptHooks.certification(
				author, state, definitionHash, failReason == null ? "" : failReason.id());
	}

	private boolean isTerminal() {
		return state == CertificationState.SUCCESS || state == CertificationState.FAILED
				|| state == CertificationState.ABORTED || state == CertificationState.SYSTEM_ERROR;
	}

	private void fail(SpellCertificationEntity e, CertificationFailReason reason) {
		if (isTerminal()) return;
		failReason = reason;
		// Publish the terminal state before any refund, removal or script can re-enter.
		state = switch (reason) {
			case SYSTEM_ERROR, RUNTIME_LIMIT -> CertificationState.SYSTEM_ERROR;
			case ABORTED -> CertificationState.ABORTED;
			default -> CertificationState.FAILED;
		};
		try {
			// Defeat resets STG resources. Credit the receipt only after that reset.
			if (reason == CertificationFailReason.HIT) defeatPlayer();
			else restoreCombatState();
		} finally {
			refund();
			returnDraft(e);
		}
		logState("fail " + reason.id());
		e.eraseAllDanmaku(null);
		if (e.getDanmakuHolder() != null) e.getDanmakuHolder().clearSentQueue();
		removeDisplayItem();
		postCertificationEvent();
		author.displayClientMessage(vibe.liteming.gensokyodanmaku.init.data.YHLangData.CERT_FAIL.get(reason.displayName()), false);
		syncState();
	}

	/** HIT failure: full danmaku battle defeat flow (design doc §5.6). */
	private void defeatPlayer() {
		combatOwnedByCertification = false;
		entity.targets.remove(author.getUUID());
		vibe.liteming.gensokyodanmaku.compat.stg.YHStgApi.defeat(author);
	}

	private void returnDraft(SpellCertificationEntity e) {
		ItemStack draft = consumedDraft;
		if (draft == null) return;
		// Showing the reward can synchronously disconnect the author and re-enter cleanup.
		consumedDraft = null;
		if (!CertifiedSpellRewardService.returnDraft(e, author, draftReturnId, draft)) {
			consumedDraft = draft;
		}
	}

	private void restoreCombatState() {
		if (combatOwnedByCertification) {
			combatOwnedByCertification = false;
			var cap = GrazeCapability.HOLDER.get(author);
			cap.setCertificationCombat(false);
			cap.sync();
		}
		entity.targets.remove(author.getUUID());
	}

	private void refund() {
		if (startReceipt == null) return;
		PaymentReceipt receipt = startReceipt;
		startReceipt = null;
		long amount = failReason.fullRefund() ? receipt.amount() : quote.failureRefund(receipt.amount());
		if (amount > 0) {
			// Keep the provider's original transaction identity even for a partial refund.
			SpellPaymentRouter.refund(author, amount == receipt.amount() ? receipt
					: new PaymentReceipt(receipt.receiptId(), receipt.provider(), receipt.context(), amount, receipt.payload()));
		}
	}

	// ------------------------------------------------------------ helpers

	private boolean checkAliveAndConnected() {
		if (!author.level().players().contains(author)) return false;
		if (!author.isAlive()) return false;
		return author.level() == entity.level();
	}

	private void cleanup(SpellCertificationEntity e) {
		if (e.isRemoved()) return;
		hideBossBar();
		restoreCombatState();
		logState("cleanup");
		removeDisplayItem();
		returnDraft(e);
		if (consumedDraft != null) return;
		e.eraseAllDanmaku(null);
		if (e.getDanmakuHolder() != null) e.getDanmakuHolder().clearSentQueue();
		CertificationManager.INSTANCE.remove(authorId, this);
		e.discard();
	}

	private void removeDisplayItem() {
		if (displayItem != null && !displayItem.isRemoved()) {
			displayItem.discard();
		}
		displayItem = null;
	}

	private void syncState() {
		var runtime = entity.spellRuntime;
		int currentMaxHealth = runtime == null || runtime.getSpellMaxHealth() <= 0
				? entity.spellHealthMaximum() : runtime.getSpellMaxHealth();
		int currentHealth = (int) Math.max(0, entity.getHealth());
		int healthTotal = runtime == null || runtime.getSpellHealthTotal() <= 0
				? currentMaxHealth : runtime.getSpellHealthTotal();
		int completedHealth = runtime == null ? 0 : runtime.getSpellHealthCompleted();
		int[] healthSegments = runtime == null ? new int[]{currentMaxHealth} : runtime.getSpellHealthSegments();
		int currentElapsed = runtime == null ? elapsedTicks : runtime.getSpellElapsedTicks();
		int currentDuration = runtime == null ? quote.durationTicks() : runtime.getSpellDurationTicks();
		int remainingHealth = totalRemainingHealth(healthTotal, completedHealth, currentMaxHealth, currentHealth);
		syncBossBar(healthTotal, remainingHealth, currentHealth, currentMaxHealth,
				currentElapsed, currentDuration);
		vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationStateToClient.send(
				entity, state, currentElapsed, currentDuration,
				healthTotal, currentHealth, currentMaxHealth, completedHealth, healthSegments,
				failReason == null ? null : failReason.id());
	}

	private static int totalRemainingHealth(int total, int completed, int segmentMax, int health) {
		long remaining = (long) total - completed - segmentMax + Math.min(health, segmentMax);
		return (int) Math.max(0, Math.min(total, remaining));
	}

	private void syncBossBar(int totalHealth, int remainingHealth, int health, int maxHealth,
			int elapsed, int duration) {
		if (state != CertificationState.PREPARE && state != CertificationState.ACTIVE) {
			hideBossBar();
			return;
		}
		int remainingTicks = Math.max(0, duration - elapsed);
		bossEvent.setProgress(totalHealth <= 0 ? 0
				: Math.max(0, Math.min(1, remainingHealth / (float) totalHealth)));
		bossEvent.setName(duration > 0
				? YHLangData.CERT_BOSSBAR.get(definition.display.displayName(), health, maxHealth,
				(remainingTicks + 19) / 20)
				: YHLangData.CERT_BOSSBAR_INFINITE.get(definition.display.displayName(), health, maxHealth));
		bossEvent.setVisible(true);
	}

	private void hideBossBar() {
		bossEvent.setVisible(false);
		bossEvent.removeAllPlayers();
	}

}
