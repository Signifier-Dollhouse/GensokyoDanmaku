package vibe.liteming.gensokyodanmaku.content.capability;

import vibe.liteming.gensokyodanmaku.init.registrate.YHEffects;

import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuProxyEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.EntitySpellProxyEntity;
import dev.xkmc.l2core.capability.player.PlayerCapabilityTemplate;
import dev.xkmc.l2core.capability.player.PlayerCapabilityNetworkHandler;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

import dev.xkmc.fastprojectileapi.collision.EntityStorageHelper;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import vibe.liteming.gensokyodanmaku.compat.stg.StgCombatMode;
import vibe.liteming.gensokyodanmaku.compat.stg.YHStgApi;
import vibe.liteming.gensokyodanmaku.compat.stg.event.StgBombEvent;
import vibe.liteming.gensokyodanmaku.compat.stg.event.StgCombatEvent;
import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellPermissionService;
import vibe.liteming.gensokyodanmaku.content.spell.client.ActiveSpellHudService;
import vibe.liteming.gensokyodanmaku.events.DanmakuLastHitEvent;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import vibe.liteming.gensokyodanmaku.content.spell.payment.SpellPaymentProviders;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

import java.util.*;

@SerialClass
public class GrazeCapability extends PlayerCapabilityTemplate<GrazeCapability> {
	protected Player player;

	@Override
	public void init(Player player) {
		this.player = player;
	}


	public static GrazeCapability get(Player player) {
		var capability = player.getData(GensokyoDanmaku.GRAZE.get());
		// Attachments can be deserialized/copied before login or the first tick.
		// Bind on access so clone cleanup and early client projections have an owner.
		capability.init(player);
		return capability;
	}

	public static class HolderProxy {
		public GrazeCapability get(Player player) {
			return GrazeCapability.get(player);
		}
	}
	public static final HolderProxy HOLDER = new HolderProxy();


	private static final int MAX_GRAZE = 100, SHARD = 5, CYCLE = 3;
	private static final int WEAK = 60, GRAZE_CACHE = 10;
	private static final double ACTIVE_DANMAKU_HOST_SEARCH_RANGE = 128.0;

	/** Power and point progress are rendered on tracked players' STG circles. */
	@SerialField(toTracking = true)
	private int power;
	/** -1 means no explicit server grant; ordinary players then start at level 1. */
	@SerialField(toTracking = true)
	private int spellPermissionOverride = -1;
	/** Client projection of the effective level (operator/advancement/grant aware). */
	@SerialField(toTracking = true)
	private int spellPermissionLevel = 1;
	@SerialField(toTracking = true)
	private int hidden;
	@SerialField
	private int step, invul, weak;
	@SerialField(toTracking = true)
	private int bomb, life;
	@SerialField
	private Map<UUID, CombatSession> sessions = new LinkedHashMap<>();
	@SerialField
	private Set<UUID> playerOpponents = new LinkedHashSet<>();
	@SerialField
	private Set<String> brokenSpellCards = new LinkedHashSet<>();
	@SerialField
	private boolean forcedDanmakuCombat = false;
	/** Transient server-owned combat occupancy during certification; never implies PvP consent. */
	private boolean certificationCombat = false;
	/** Debug/admin forced combat may ignore the spell-card inventory requirement. */
	@SerialField
	private boolean combatAdminBypass = false;
	@SerialField
	private boolean statusInitialized = false;
	/** True after resources have been seeded at least once; persists across combat sessions. */
	@SerialField
	private boolean resourcesPrimed = false;
	/** Synced client projection used by inventory overlays. */
	@SerialField(toTracking = true)
	private boolean playerSpellActive = false;
	/** Tracked-client projection; session ownership remains server-authoritative. */
	@SerialField(toTracking = true)
	private boolean trackedDanmakuCombat = false;
	/** Synced client projection: the active spell currently owns player movement. */
	@SerialField
	private boolean spellMovementRestricted = false;
	/** Synced key for the single active non-spell runtime, if any. */
	@SerialField(toTracking = true)
	private String activeNonSpellCardKey = "";
	@SerialField(toTracking = true)
	private boolean lastSpellUsedThisCombat = false;
	@SerialField(toTracking = true)
	private int lastSpellCooldownTicks = 0;
	/** Synced denominator for the client inventory cooldown overlay. */
	@SerialField(toTracking = true)
	private int lastSpellCooldownTotalTicks = 0;
	/** STG spell casts own invulnerability until their active caster ends. */
	@SerialField
	private boolean spellInvulnerable = false;
	@SerialField(toTracking = true)
	private int playerSpellHealth, playerSpellMaxHealth, playerSpellElapsedTicks, playerSpellDurationTicks;
	@SerialField(toTracking = true)
	private int playerSpellCompletedHealth;
	@SerialField(toTracking = true)
	private int[] playerSpellHealthSegments = new int[0];
	private transient int playerSpellStatusReceivedTick;
	@SerialField
	private String stgCombatMode = StgCombatMode.NOVICE_AUTO_BOMB.name();

	private boolean dirty = false;
	private int tempGraze = 0;
	private int lastGraze = 0;
	private int pvpStatusSyncCooldown = 0;
	private boolean pvpStatusVisible = false;
	private int spellHudSyncCooldown = 0;

	public record SpellProgressStatus(int health, int maxHealth, int elapsedTicks, int durationTicks,
			int completedHealth, int[] healthSegments) {
		public static final SpellProgressStatus NONE = new SpellProgressStatus(0, 0, 0, 0, 0, new int[0]);

		public SpellProgressStatus {
			healthSegments = healthSegments == null ? new int[0] : healthSegments.clone();
		}

		@Override
		public int[] healthSegments() {
			return healthSegments.clone();
		}

		public boolean active() {
			return maxHealth > 0 || durationTicks > 0;
		}
	}

	@Override
	public void onClone(Player player, boolean isWasDeath) {
		init(player);
		if (isWasDeath) {
			sessions.clear();
			hidden = 0;
			step = 0;
			invul = 0;
			weak = 0;
			playerSpellActive = false;
			trackedDanmakuCombat = false;
			spellMovementRestricted = false;
			activeNonSpellCardKey = "";
			lastSpellUsedThisCombat = false;
			spellInvulnerable = false;
			playerSpellHealth = 0;
			playerSpellMaxHealth = 0;
			playerSpellElapsedTicks = 0;
			playerSpellDurationTicks = 0;
			playerSpellCompletedHealth = 0;
			playerSpellHealthSegments = new int[0];
			forcedDanmakuCombat = false;
			certificationCombat = false;
			combatAdminBypass = false;
			statusInitialized = false;
			playerOpponents.clear();
			brokenSpellCards.clear();
			// Respawn restores default STG resources (not zero)
			applyDefaultResources(true);
			resourcesPrimed = true;
			dirty = true;
		}
	}

	/**
	 * Marks combat status active. Seeds default resources only on first prime;
	 * never tops up depleted values on re-entry (that was abusable).
	 */
	public void initStatus() {
		if (!statusInitialized && !isInDanmakuCombat()) {
			brokenSpellCards.clear();
			lastSpellUsedThisCombat = false;
		}
		if (!resourcesPrimed) {
			applyDefaultResources(true);
			resourcesPrimed = true;
		}
		statusInitialized = true;
		dirty = true;
	}

	/** Force life/bomb/power to config defaults (respawn / battle defeat). */
	public void resetResourcesToDefault() {
		applyDefaultResources(true);
		resourcesPrimed = true;
		dirty = true;
	}

	/**
	 * Raise life/bomb/power up to defaults without lowering above-default values.
	 * Used after sleeping in a bed.
	 */
	public void topUpResourcesToDefault() {
		applyDefaultResources(false);
		resourcesPrimed = true;
		dirty = true;
	}

	private void applyDefaultResources(boolean forceExact) {
		int initResource = GrazeHelper.getInitialResource(player) * SHARD;
		int initPower = GrazeHelper.getInitialPower(player) * MAX_GRAZE;
		if (forceExact) {
			life = initResource;
			bomb = initResource;
			power = initPower;
		} else {
			life = Math.max(initResource, life);
			bomb = Math.max(initResource, bomb);
			power = Math.max(initPower, power);
		}
	}

	@Override
	public void tick(Player player) {
		this.player = player;
		if (player.level() instanceof ServerLevel) {
			int effectivePermission = SpellPermissionService.effectiveLevel(player);
			if (spellPermissionLevel != effectivePermission) {
				if (spellPermissionOverride < 0 && effectivePermission > spellPermissionLevel && effectivePermission < 4) {
					player.displayClientMessage(YHLangData.SPELL_PERMISSION_UNLOCKED.get(
							vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCapabilityPermission
									.byLevel(effectivePermission).displayName()), false);
				}
				spellPermissionLevel = effectivePermission;
				dirty = true;
			}
		}
		if (player.level() instanceof ServerLevel && GrazeHelper.isManualCombatMode()
				&& forcedDanmakuCombat && !combatAdminBypass && !isCertificationOccupied()
				&& sessions.isEmpty() && playerOpponents.isEmpty()
				&& !GrazeHelper.hasSpellCard(player)) {
			// Do not strand a manual-mode player after their last card ends. Active
			// boss/PvP opponents keep combat alive so a cardless hit still costs life;
			// an enabled non-spell alone does not qualify as an active spell card.
			clearCombatState(true);
		}
		if (player.level() instanceof ServerLevel) {
			// SpellContainer owns the active-card lifecycle. Keep the capability as a
			// projection so movement, invulnerability and HUD state cannot drift apart.
			boolean activeSpell = SpellContainer.hasActiveSpellCard(player);
			if (playerSpellActive != activeSpell) {
				playerSpellActive = activeSpell;
				dirty = true;
			}
			boolean movementRestricted = SpellContainer.restrictsManualMovement(player);
			if (spellMovementRestricted != movementRestricted) {
				spellMovementRestricted = movementRestricted;
				dirty = true;
			}
			if (spellInvulnerable && !activeSpell) {
				spellInvulnerable = false;
				dirty = true;
			}
		}
		if (!player.level().isClientSide() && (player.isCreative() || player.isSpectator())
				&& isInDanmakuCombat()) clearCombatState(true);
		boolean activeCombat = isInDanmakuCombat();
		if (tempGraze > 0) {
			tempGraze--;
			double val = GrazeHelper.getGrazeEffectiveness(player);
			int count = (int) val;
			if (player.getRandom().nextFloat() < val - count) count++;
			for (int i = 0; i < count; i++)
				consumeGraze();
			dirty = true;
		}
		if (invul > 0) invul--;
		if (weak > 0) weak--;
		// Spell-card cooldowns are intentionally combat-scoped: the cooldown is
		// visible while the player is fighting, but only advances once the STG
		// session has ended. This keeps a broken/cancelled card from becoming
		// immediately reusable during the same battle.
		if (!activeCombat && lastSpellCooldownTicks > 0) {
			if (lastSpellCooldownTotalTicks <= 0) {
				lastSpellCooldownTotalTicks = Math.max(lastSpellCooldownTicks,
						YHModConfig.COMMON.lastSpellCooldownTicks.get());
			}
			lastSpellCooldownTicks--;
			if (lastSpellCooldownTicks <= 0) lastSpellCooldownTotalTicks = 0;
			dirty = true;
		}
		int maxPower = GrazeHelper.getMaxPower(player) * MAX_GRAZE;
		int maxResource = GrazeHelper.getMaxResource(player) * SHARD;
		if (power > maxPower) power = maxPower;
		if (life > maxResource) life = maxResource;
		if (bomb > maxResource) bomb = maxResource;
		if (player.level() instanceof ServerLevel sl) {
			if (!activeCombat) {
				if (!sessions.isEmpty()) {
					sessions.clear();
					dirty = true;
				}
			} else {
				for (var ent : new ArrayList<>(sessions.entrySet())) {
					if (ent.getValue().youkai == null) dirty = true;
					if (ent.getValue().shouldRemove(sl, player)) {
						sessions.remove(ent.getKey());
						dirty = true;
					}
				}
				if (!playerOpponents.isEmpty()) {
					for (UUID id : List.copyOf(playerOpponents)) {
						if (shouldRemovePlayerOpponent(sl, id)) {
							removePlayerOpponent(id, false, false);
						}
					}
				}
			}
			settleCombatIfIdle();
			if (dirty)
				sync();
			syncPvpOpponentStatus(sl);
			if (player instanceof ServerPlayer sp && --spellHudSyncCooldown <= 0) {
				spellHudSyncCooldown = 5;
				ActiveSpellHudService.sync(sp);
			}
		}
		dirty = false;
	}

	public boolean graze() {
		if (isInvul()) return false;
		if (tempGraze < GRAZE_CACHE)
			tempGraze++;
		boolean ans = player.tickCount != lastGraze;
		lastGraze = player.tickCount;
		return ans;
	}

	private void consumeGraze() {
		if (power < GrazeHelper.getMaxPower(player) * MAX_GRAZE) {
			power++;
			return;
		}
		if (sessions.isEmpty()) return;
		hidden++;
		if (hidden < MAX_GRAZE) return;
		hidden -= MAX_GRAZE;
		completePointCycle();
	}

	private void completePointCycle() {
		int max = GrazeHelper.getMaxResource(player) * SHARD;
		if (step < 0 || step >= CYCLE) step = Math.floorMod(step, CYCLE);
		step++;
		if (step >= CYCLE) {
			if (life < max) {
				life++;
				step = 0;
			} else if (bomb < max) {
				bomb++;
				step = CYCLE - 1;
			} else {
				step = CYCLE - 1;
			}
			return;
		}
		if (bomb < max) {
			bomb++;
		} else if (life < max) {
			step++;
			if (step >= CYCLE) {
				life++;
				step = 0;
			}
		}
	}

	public HitType performErase(LivingEntity e, float damage) {
		if (!prepareDanmakuHitContext(e)) return HitType.ERASE;
		return performDanmakuHit(e, damage);
	}

	public HitType performDanmakuHit(@Nullable LivingEntity source, float damage) {
		return performDanmakuHit(source, damage, false);
	}

	public HitType performDanmakuHit(@Nullable LivingEntity source, float damage,
			boolean playerSpellProjectile) {
		if (!GrazeHelper.canReceiveDanmaku(player)) return HitType.NONE;
		// Certification is No-Hit, including contacts during i-frames. Resolve
		// only contacts emitted by the author's active certification entity.
		if (player instanceof ServerPlayer sp
				&& vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationContactGateway.tryHandleContact(sp, source)) {
			return HitType.LAST;
		}
		if (!hasInitializedCombatContext(source)) return HitType.NONE;
		// Timed miss/bomb i-frames still suppress repeated contacts. Spell-cast
		// protection, however, must not hide a spellcard_init bar: that bar is
		// the active spell's protection and needs to absorb the hit itself.
		if (invul > 0 || spellInvulnerable && !SpellContainer.hasActiveSpellBar(player)) {
			return HitType.INVUL;
		}
		int erased = eraseActiveDanmakuForHit(source);
		// A breaking hit settles the card by type. A certified survival card spends BOMB only.
		if (player instanceof ServerPlayer sp) {
			HitType spellHit = SpellContainer.consumeSpellBarHit(sp, source, damage, playerSpellProjectile);
			if (spellHit != null) {
				invul = YHModConfig.COMMON.spellHealthInvulTime.get();
				dirty = true;
				return spellHit;
			}
		}
		if (getStgCombatMode().autoBombOnHit() && player instanceof ServerPlayer sp
				&& GrazeHelper.tryCastBombSpell(sp)) {
			NeoForge.EVENT_BUS.post(new StgBombEvent.Auto(sp, source, erased));
			return HitType.BOMB;
		}
		int maxLoss = (int) (YHModConfig.COMMON.maxPowerLossOnMiss.get() * MAX_GRAZE);
		int loss = Math.min(power / 2, maxLoss);
		power -= loss;
		dirty = true;
		invul = YHModConfig.COMMON.missInvulTime.get();
		// legacy behaviour: a miss also leaves the player weak for the same duration —
		// enemy danmaku fades out, own danmaku deals no damage and firing is disabled.
		// (danmaku losing effect on a miss matches the source-game convention)
		weak = Math.max(weak, invul);
		if (player instanceof ServerPlayer sp) {
			GensokyoDanmaku.HANDLER.toClientPlayer(new GrazeHelper.GrazeToClient(1), sp);
			SpellContainer.clearCombat(sp);
		}
		if (life < SHARD) {
			if (source != null && NeoForge.EVENT_BUS.post(new DanmakuLastHitEvent(player, source)).isCanceled()) {
				dirty = true;
				return HitType.LIFE;
			}
			exitDanmakuCombatOnLastHit(source);
			return HitType.LAST;
		}
		life -= SHARD;
		restoreInitialBomb();
		return HitType.LIFE;
	}
	public void setWeak(int duration) {
		weak = duration;
		dirty = true;
	}

	public void startPlayerSpell() {
		playerSpellActive = true;
		if (isInDanmakuCombat()) {
			spellInvulnerable = true;
		}
		dirty = true;
		sync();
	}

	public int eraseActiveDanmaku(double radius, boolean sessionsOnly) {
		return eraseEnemyDanmakuInRadius(player.position(), radius, sessionsOnly);
	}

	public int eraseEnemyDanmakuInRadius(Vec3 center, double radius, boolean sessionsOnly) {
		double range = Math.max(0, radius);
		Set<UUID> erasedYoukai = new HashSet<>();
		Set<UUID> erasedProxy = new HashSet<>();
		int erased = 0;
		for (var s : sessions.values()) {
			erased += eraseSessionDanmaku(s, center, range, erasedYoukai);
		}
		if (!sessionsOnly && range > 0 && player.level() instanceof ServerLevel sl) {
			erased += eraseEnemyDanmakuHosts(sl, hostSearchArea(player.position(), range), center, range,
					erasedYoukai, erasedProxy);
			erased += eraseEnemyDanmakuHosts(sl, hostSearchArea(center, range), center, range,
					erasedYoukai, erasedProxy);
		}
		return erased;
	}

	public float powerBonus() {
		if (!isInDanmakuCombat()) return 0;
		int support = power / MAX_GRAZE;
		return support * YHModConfig.COMMON.danmakuPowerBonus.get().floatValue();
	}

	public List<InfoLine> getInfoLines() {
		if (!isInDanmakuCombat()) return List.of();
		var icon = new InfoIcon(
				ResourceLocation.fromNamespaceAndPath(GensokyoDanmaku.MODID, "textures/gui/elements.png"),
				20, 20
		);
		// Session ownership is server-authoritative and is not copied into the client
		// capability. The tracked combat bit is the client projection, so expose the
		// full resource HUD whenever that projection is active.
		if (player != null && player.level().isClientSide) return fullInfo(icon);
		if (sessions.isEmpty()) {
			if (forcedDanmakuCombat || certificationCombat || !playerOpponents.isEmpty()) {
				return fullInfo(icon);
			}
			boolean holding = YHStgApi.shouldShowPower(player);
			boolean bypass = player.getAbilities().instabuild && player.isShiftKeyDown();
			if (!holding) return List.of();
			if (!bypass) {
				return List.of(new InfoLine("%.2f".formatted(power * 0.01), icon, 10, 10));
			}

		}
		return fullInfo(icon);
	}

	private List<InfoLine> fullInfo(InfoIcon icon) {
		return List.of(
				new InfoLine("%.1f".formatted(life * 1d / SHARD), icon, 0, 10),
				new InfoLine("%.1f".formatted(bomb * 1d / SHARD), icon, 0, 0),
				new InfoLine("%.2f".formatted(power * 1d / MAX_GRAZE), icon, 10, 10),
				new InfoLine("%.2f".formatted(hidden * 1d / MAX_GRAZE), icon, 10, 0)
		);
	}

	public boolean isInSession(UUID uuid) {
		return sessions.containsKey(uuid);
	}

	/**
	 * Whether this player is in any active combat session.
	 */
	public boolean isInSession() {
		return !sessions.isEmpty();
	}

	public boolean hasYoukaiSessionOtherThan(UUID excludedId) {
		return PlayerDanmakuPolicy.hasForeignSession(sessions.keySet(), excludedId);
	}

	public boolean isInDanmakuCombat() {
		if (player != null && player.level().isClientSide) return trackedDanmakuCombat;
		return forcedDanmakuCombat || certificationCombat || !sessions.isEmpty() || !playerOpponents.isEmpty();
	}

	public boolean isCertificationCombat() {
		return certificationCombat;
	}

	/** Server-authoritative trial occupancy: enables combat HUD/resources without implying PvP consent. */
	public void setCertificationCombat(boolean enabled) {
		if (enabled) {
			if (!GrazeHelper.canReceiveDanmaku(player)) return;
			if (!isInDanmakuCombat()) {
				if (player instanceof ServerPlayer sp) {
					SpellContainer.clearOutsideCombat(sp);
				}
				initStatus();
			}
			certificationCombat = true;
		} else if (certificationCombat) {
			certificationCombat = false;
			settleCombatIfIdle();
		}
		dirty = true;
	}

	/**
	 * True only while a real youkai/PvP opponent session exists. Manual "forced" combat alone is
	 * not a session: it is entered for free and must not be priced as an in-combat cast, or the
	 * manual-mode upkeep would evict the player one tick after entry (bomb=0 with life left).
	 */
	public boolean hasActiveOpponentSession() {
		return !sessions.isEmpty() || !playerOpponents.isEmpty();
	}

	public boolean isForcedDanmakuCombat() {
		return forcedDanmakuCombat;
	}

	private void settleCombatIfIdle() {
		if (isInDanmakuCombat()) return;
		boolean changed = false;
		if (!brokenSpellCards.isEmpty()) {
			brokenSpellCards.clear();
			changed = true;
		}
		if (statusInitialized) {
			statusInitialized = false;
			changed = true;
		}
		// Keep life/bomb/power across sessions so above-default gains persist
		// and depleted values are not free-refilled on the next initStatus().
		if (clearTransientPoints()) changed = true;
		if (step != 0) {
			step = 0;
			changed = true;
		}
		if (changed) dirty = true;
	}

	/** A server billing in points must let the player bring graze progress into certification. */
	private boolean clearTransientPoints() {
		if (hidden == 0 || SpellPaymentProviders.POINTS.toString().equals(
				YHModConfig.COMMON.certificationStartPaymentProvider.get())) return false;
		hidden = 0;
		return true;
	}

	public boolean hasPlayerOpponent(UUID id) {
		return playerOpponents.contains(id);
	}

	public boolean isSpellCardUnavailable(@Nullable String cardKey) {
		return isInDanmakuCombat() && cardKey != null && !cardKey.isBlank()
				&& brokenSpellCards.contains(cardKey);
	}

	public void disableSpellCardForCombat(@Nullable String cardKey) {
		if (!isInDanmakuCombat() || cardKey == null || cardKey.isBlank()) return;
		brokenSpellCards.add(cardKey);
		dirty = true;
		if (player instanceof ServerPlayer sp) {
			sp.displayClientMessage(YHLangData.SPELL_BROKEN_UNAVAILABLE.get(), true);
			sync();
		}
	}

	public HitType breakSpellCardForCombat(@Nullable String cardKey, @Nullable LivingEntity source) {
		if (cardKey != null && !cardKey.isBlank()) {
			brokenSpellCards.add(cardKey);
		}
		dirty = true;
		if (player instanceof ServerPlayer sp) {
			sp.displayClientMessage(YHLangData.SPELL_BROKEN_UNAVAILABLE.get(), true);
			// Match an ordinary LIFE loss: play the miss sound and defeat burst.
			// The last LIFE continues into the authoritative beaten flow below.
			GensokyoDanmaku.HANDLER.toClientPlayer(new GrazeHelper.GrazeToClient(1), sp);
		}
		if (life < SHARD) {
			if (source != null && NeoForge.EVENT_BUS.post(new DanmakuLastHitEvent(player, source)).isCanceled()) {
				return HitType.LIFE;
			}
			exitDanmakuCombatOnLastHit(source);
			return HitType.LAST;
		}
		life -= SHARD;
		restoreInitialBomb();
		return HitType.LIFE;
	}

	public void setForcedDanmakuCombat(boolean enabled) {
		setForcedDanmakuCombat(enabled, false);
	}

	public void setForcedDanmakuCombat(boolean enabled, boolean adminBypass) {
		if (enabled && !GrazeHelper.canReceiveDanmaku(player)) return;
		if (enabled) {
			if (!isInDanmakuCombat()) {
				if (player instanceof ServerPlayer sp) {
					SpellContainer.clearOutsideCombat(sp);
				}
				initStatus();
			}
			forcedDanmakuCombat = true;
			combatAdminBypass = adminBypass;
		} else if (forcedDanmakuCombat) {
			forcedDanmakuCombat = false;
			combatAdminBypass = false;
			settleCombatIfIdle();
		}
		dirty = true;
	}

	public void clearPlayerOpponents() {
		if (player.level() instanceof ServerLevel sl) {
			clearPlayerOpponents(sl, true);
			return;
		}
		if (playerOpponents.isEmpty()) return;
		playerOpponents.clear();
		resetPvpOpponentStatus();
		dirty = true;
		settleCombatIfIdle();
	}

	public void initSession(LivingEntity youkai) {
		if (isCertificationOccupied() || youkai instanceof vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity) return;
		if (!GrazeHelper.canReceiveDanmaku(player)) return;
		if (!statusInitialized) initStatus();
		if (sessions.containsKey(youkai.getUUID())) return;
		sessions.put(youkai.getUUID(), new CombatSession().init(youkai));
		if (youkai instanceof Mob mob) {
			mob.setTarget(player);
		}
		dirty = true;
		if (player instanceof ServerPlayer sp) {
			OpponentSnapshot snap = snapshotOpponents(sp);
			NeoForge.EVENT_BUS.post(new StgCombatEvent.SessionStart(sp, youkai, snap.ids(), snap.entities()));
		}
	}

	private static boolean hasActiveSession(LivingEntity youkai) {
		for (LivingEntity target : List.<LivingEntity>of()) {
			if (target instanceof Player player && HOLDER.get(player).isInSession(youkai.getUUID())) {
				return true;
			}
		}
		return false;
	}

	public void addPlayerOpponent(Player target) {
		if (target == player || target.level() != player.level()) return;
		if (!GrazeHelper.canReceiveDanmaku(player) || !GrazeHelper.canReceiveDanmaku(target)) return;
		if (!statusInitialized) initStatus();
		if (playerOpponents.add(target.getUUID())) {
			pvpStatusSyncCooldown = 0;
			dirty = true;
		}
	}

	public void stopSession(UUID uuid) {
		stopSession(uuid, StgCombatEvent.SessionEndReason.CLEARED);
	}

	/**
	 * Ends one Youkai session and fires {@link StgCombatEvent.SessionEnd}.
	 * Prefer {@link StgCombatEvent.SessionEndReason#VICTORY} when the Youkai combat progress was cleared.
	 */
	public void stopSession(UUID uuid, StgCombatEvent.SessionEndReason reason) {
		CombatSession session = sessions.remove(uuid);
		if (session == null) return;
		LivingEntity opponent = session.getTarget(player);
		session.resetTarget(player);
		if (player instanceof ServerPlayer sp) {
			OpponentSnapshot snap = snapshotOpponents(sp);
			NeoForge.EVENT_BUS.post(new StgCombatEvent.SessionEnd(
					sp, uuid, opponent, reason == null ? StgCombatEvent.SessionEndReason.CLEARED : reason,
					snap.ids(), snap.entities()));
		}
		settleCombatIfIdle();
		dirty = true;
	}

	private boolean isCertificationOccupied() {
		return certificationCombat
				|| vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager.INSTANCE
						.isOccupyingCombat(player);
	}

	public boolean shouldHurt(LivingEntity target) {
		if (!canPlayerDanmakuHit(target)) return false;
		if (target instanceof vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity) {
			return true;
		}
		// Ordinary mobs are damage targets, not automatically STG session hosts.
		if (target instanceof vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntimeHost
				&& !(target instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuHostProxy)
				&& !sessions.containsKey(target.getUUID())
				&& (!GrazeHelper.isManualCombatMode() || isInDanmakuCombat())) initSession(target);
		return true;
	}

	/** Side-effect-free collision filter; creating sessions belongs to an actual hit. */
	public boolean canPlayerDanmakuHit(LivingEntity target) {
		if (weak > 0 || target == player || target.isAlliedTo(player)
				|| target.hasEffect(YHEffects.BEATEN.holder())
				|| target instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuHostProxy) return false;
		if (target instanceof vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity cert) {
			return player != null && player.getUUID().equals(cert.authorId());
		}
		if (isCertificationOccupied()) return false;
		if (target instanceof Player other) {
			if (HOLDER.get(other).isCertificationOccupied()) return false;
			return GrazeHelper.canReceiveDanmaku(other)
					&& (forcedDanmakuCombat || playerOpponents.contains(other.getUUID()));
		}
		return sessions.containsKey(target.getUUID())
				|| target instanceof vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntimeHost
				|| target instanceof net.minecraft.world.entity.monster.Enemy
				|| target instanceof Mob mob && mob.getTarget() == player
				|| sessions.isEmpty();
	}

	public boolean shouldAbsorbDanmakuFrom(@Nullable LivingEntity source) {
		if (!isInDanmakuCombat()) return false;
		if (isCertificationOccupied()) {
			return source instanceof vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity cert
					&& player != null && player.getUUID().equals(cert.authorId());
		}
		if (source instanceof Player other) {
			if (HOLDER.get(other).isCertificationOccupied()) return false;
			return playerOpponents.contains(other.getUUID())
					|| forcedDanmakuCombat && HOLDER.get(other).isForcedDanmakuCombat();
		}
		if (forcedDanmakuCombat) return true;
		return source != null && sessions.containsKey(source.getUUID());
	}

	/** Establish the STG context on the server before resolving the first contact. */
	public boolean prepareDanmakuHitContext(@Nullable LivingEntity source) {
		if (!GrazeHelper.canReceiveDanmaku(player) || source == null
				|| source == player || source.isAlliedTo(player)) return false;
		if (isCertificationOccupied()) {
			if (!(source instanceof vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity cert)
					|| player == null || !player.getUUID().equals(cert.authorId())) {
				return false;
			}
			if (!statusInitialized) initStatus();
			return true;
		}
		if (source instanceof Player attacker && HOLDER.get(attacker).isCertificationOccupied()) return false;
		if (forcedDanmakuCombat) {
			if (!statusInitialized) initStatus();
			return true;
		}
		if (source instanceof Player attacker) {
			if (attacker.level() != player.level()) return false;
			if (!playerOpponents.contains(attacker.getUUID())) {
				if (GrazeHelper.isManualCombatMode()) return false;
				addPlayerOpponent(attacker);
				HOLDER.get(attacker).addPlayerOpponent(player);
			}
		} else if (!sessions.containsKey(source.getUUID())) {
			if (GrazeHelper.isManualCombatMode()) return false;
			initSession(source);
		}
		if (!statusInitialized) initStatus();
		return true;
	}

	private boolean hasInitializedCombatContext(@Nullable LivingEntity source) {
		return statusInitialized && shouldAbsorbDanmakuFrom(source);
	}

	public Optional<LivingEntity> findAny(Player player) {
		for (CombatSession session : sessions.values()) {
			LivingEntity target = session.getTarget(player);
			if (target != null && target.isAlive() && target.level() == player.level()) {
				return Optional.of(target);
			}
		}
		if (player.level() instanceof ServerLevel level) {
			for (UUID id : playerOpponents) {
				if (level.getEntity(id) instanceof LivingEntity target && target.isAlive()) {
					return Optional.of(target);
				}
			}
		}
		return Optional.empty();
	}

	public void remove(UUID uuid) {
		sessions.remove(uuid);
	}

	public void setLife(int i) {
		life = i;
		dirty = true;
	}

	public void setBomb(int i) {
		bomb = i;
		dirty = true;
	}

	public void setPower(int i) {
		power = i;
		dirty = true;
	}

	public void setPoints(int i) {
		hidden = Math.max(0, Math.min(MAX_GRAZE - 1, i));
		dirty = true;
	}

	public void addPoints(int amount) {
		if (amount == 0) {
			return;
		}
		if (amount < 0) {
			hidden = Math.max(0, hidden + amount);
			dirty = true;
			return;
		}
		long total = hidden + (long) amount;
		hidden = (int) (total % MAX_GRAZE);
		long cycles = total / MAX_GRAZE;
		while (cycles > 0) {
			completePointCycle();
			cycles--;
			int max = GrazeHelper.getMaxResource(player) * SHARD;
			if (life >= max && bomb >= max && step == CYCLE - 1) {
				break;
			}
		}
		dirty = true;
	}

	public StgCombatMode getStgCombatMode() {
		return StgCombatMode.fromSerialized(stgCombatMode);
	}

	public void setStgCombatMode(StgCombatMode mode) {
		stgCombatMode = Objects.requireNonNull(mode, "mode").name();
		dirty = true;
	}

	public boolean isInvul() {
		return invul > 0 || spellInvulnerable;
	}

	public boolean isPlayerSpellActive() {
		return playerSpellActive;
	}

	/** Returns the server-selected non-spell card key, or {@code null} when none is active. */
	@Nullable
	public String getActiveNonSpellCardKey() {
		return activeNonSpellCardKey == null || activeNonSpellCardKey.isBlank() ? null : activeNonSpellCardKey;
	}

	public boolean isNonSpellActive(@Nullable String cardKey) {
		return cardKey != null && cardKey.equals(getActiveNonSpellCardKey());
	}

	public void setActiveNonSpellCard(@Nullable String cardKey) {
		String next = cardKey == null ? "" : cardKey;
		if (next.equals(activeNonSpellCardKey)) return;
		activeNonSpellCardKey = next;
		dirty = true;
		if (player instanceof ServerPlayer) sync();
	}

	public void clearActiveNonSpellCard() {
		setActiveNonSpellCard(null);
	}

	public boolean canActivateLastSpell() {
		return isInDanmakuCombat() && !lastSpellUsedThisCombat && lastSpellCooldownTicks <= 0;
	}

	/** Commit Last Spell activation atomically after its proxy entered the world. */
	public void activateLastSpell() {
		lastSpellUsedThisCombat = true;
		lastSpellCooldownTotalTicks = Math.max(0, YHModConfig.COMMON.lastSpellCooldownTicks.get());
		lastSpellCooldownTicks = lastSpellCooldownTotalTicks;
		life = 0;
		bomb = 0;
		dirty = true;
		if (player instanceof ServerPlayer) sync();
	}

	public int getLastSpellCooldownTicks() {
		return Math.max(0, lastSpellCooldownTicks);
	}

	public float getLastSpellCooldownProgress(float partialTick) {
		int total = Math.max(0, lastSpellCooldownTotalTicks);
		if (total <= 0 || lastSpellCooldownTicks <= 0) return 0;
		float remaining = Math.max(0, lastSpellCooldownTicks - Math.max(0, Math.min(1, partialTick)));
		return Math.max(0, Math.min(1, remaining / total));
	}

	/** Client rendering predicate shared by the base player STG circle passes. */
	public boolean shouldRenderPlayerStgCircle() {
		return playerSpellActive || trackedDanmakuCombat || isInDanmakuCombat();
	}

	public boolean isSpellMovementRestricted() {
		return spellMovementRestricted;
	}

	public boolean isWeak() {
		return weak > 0;
	}

	public int getLife() {
		return life;
	}

	public int getBomb() {
		return bomb;
	}

	public int getPower() {
		return power;
	}

	public int getSpellPermissionOverride() {
		return spellPermissionOverride;
	}

	public int getSpellPermissionLevel() {
		return Math.max(0, Math.min(4, spellPermissionLevel));
	}

	public void setSpellPermissionOverride(int level) {
		if (level < 0 || level > 4) throw new IllegalArgumentException("spell permission must be between 0 and 4");
		spellPermissionOverride = level;
		spellPermissionLevel = level;
		if (level == 0 && player instanceof ServerPlayer serverPlayer) {
			SpellContainer.clearSpellCasts(serverPlayer);
		}
		dirty = true;
		sync();
	}

	public void clearSpellPermissionOverride() {
		spellPermissionOverride = -1;
		spellPermissionLevel = SpellPermissionService.effectiveLevel(player);
		dirty = true;
		sync();
	}

	/** Player-facing power level. Internally power is stored in hundredths. */
	public double getPowerLevel() {
		return Math.max(0, power) / (double) MAX_GRAZE;
	}

	public int getPoints() {
		return hidden;
	}

	public SpellProgressStatus getPlayerSpellStatus() {
		return new SpellProgressStatus(playerSpellHealth, playerSpellMaxHealth,
				playerSpellElapsedTicks, playerSpellDurationTicks,
				playerSpellCompletedHealth, playerSpellHealthSegments);
	}

	/** Client receipt time, used only to interpolate the displayed countdown. */
	public void markPlayerSpellStatusReceived(int clientTick) {
		playerSpellStatusReceivedTick = clientTick;
	}

	public int getPlayerSpellStatusReceivedTick() {
		return playerSpellStatusReceivedTick;
	}

	public void setPlayerSpellStatus(SpellProgressStatus status) {
		playerSpellHealth = Math.max(0, status.health());
		playerSpellMaxHealth = Math.max(0, status.maxHealth());
		playerSpellElapsedTicks = Math.max(0, status.elapsedTicks());
		playerSpellDurationTicks = Math.max(0, status.durationTicks());
		playerSpellCompletedHealth = Math.max(0, status.completedHealth());
		playerSpellHealthSegments = status.healthSegments();
		dirty = true;
	}

	public void sync() {
		if (player instanceof ServerPlayer sp) {
			trackedDanmakuCombat = isInDanmakuCombat();
			GensokyoDanmaku.GRAZE.type().network.toClient(sp);
			GensokyoDanmaku.GRAZE.type().network.toTracking(sp);
		}
	}

	private void syncPvpOpponentStatus(ServerLevel sl) {
		if (!(player instanceof ServerPlayer sp)) return;
		if (playerOpponents.isEmpty()) {
			resetPvpOpponentStatus();
			return;
		}
		if (!dirty && pvpStatusVisible && --pvpStatusSyncCooldown > 0) return;
		pvpStatusSyncCooldown = 5;
		pvpStatusVisible = true;
		for (UUID id : playerOpponents) {
			if (!(sl.getEntity(id) instanceof ServerPlayer target)) continue;
			var cap = HOLDER.get(target);
			int maxResource = GrazeHelper.getMaxResource(target) * SHARD;
			var spell = cap.getPlayerSpellStatus();
			GensokyoDanmaku.HANDLER.toClientPlayer(PvpDanmakuStatusToClient.status(
					target.getId(),
					target.getGameProfile().getName(),
					cap.getLife(),
					cap.getBomb(),
					maxResource,
					maxResource,
					spell,
					cap.getPower()
			), sp);
		}
	}

	private int eraseSessionDanmaku(CombatSession session, Vec3 center, double radius, Set<UUID> erasedYoukai) {
		if (!(session.getTarget(player) instanceof LivingEntity youkai)) return 0;
		if (!erasedYoukai.add(youkai.getUUID())) return 0;
		return eraseDanmaku(youkai, center, radius);
	}

	private int eraseDanmaku(LivingEntity youkai, Vec3 center, double radius) {
        var driver = vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager.getDriver(youkai);
        if (driver != null) {
            if (radius > 0) return driver.eraseDanmakuInRadius(center, radius, player);
            int count = driver.activeDanmakuCount();
            driver.eraseDanmaku(player);
            return count;
        }
        if (youkai instanceof DanmakuProxyEntity proxy) {
            if (radius > 0) return proxy.eraseDanmakuInRadius(center, radius, player);
            return proxy.eraseAllDanmakuAndCount(player);
        }
        if (youkai instanceof EntitySpellProxyEntity proxy && radius > 0)
            return proxy.eraseDanmakuInRadius(center, radius, player);
        if (youkai instanceof vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntimeHost host) {
            int count = host.activeDanmakuCount();
            host.eraseDanmaku(player);
            return count;
        }
        return 0;
    }

	private int eraseEnemyDanmakuHosts(ServerLevel sl, AABB area, Vec3 center, double radius,
									  Set<UUID> erasedYoukai, Set<UUID> erasedProxy) {
		int erased = 0;
		for (var youkai : sl.getEntitiesOfClass(LivingEntity.class, area)) {
			if (!erasedYoukai.add(youkai.getUUID())) continue;
			if (!shouldEraseYoukaiHost(youkai)) continue;
			erased += eraseDanmaku(youkai, center, radius);
		}
		for (var proxy : sl.getEntitiesOfClass(DanmakuProxyEntity.class, area)) {
			if (!erasedProxy.add(proxy.getUUID())) continue;
			if (!shouldEraseProxyHost(proxy)) continue;
			erased += proxy.eraseDanmakuInRadius(center, radius, player);
		}
		for (var proxy : sl.getEntitiesOfClass(EntitySpellProxyEntity.class, area)) {
			if (!erasedProxy.add(proxy.getUUID())) continue;
			if (!shouldEraseEntityProxyHost(proxy)) continue;
			erased += proxy.eraseDanmakuInRadius(center, radius, player);
		}
		return erased;
	}

		private boolean shouldEraseProxyHost(DanmakuProxyEntity proxy) {
		if (proxy.isOwnedBy(player)) return false;
		LivingEntity owner = proxy.owner();
		if (owner == null) return false;
		if (owner.isAlliedTo(player)) return false;
		if (owner instanceof Player target) {
			return forcedDanmakuCombat || playerOpponents.contains(target.getUUID());
		}
		return true;
	}

    private boolean shouldEraseEntityProxyHost(EntitySpellProxyEntity proxy) {
        LivingEntity owner = proxy.owner();
        if (owner == null || owner == player || owner.isAlliedTo(player)) return false;
        if (owner instanceof Player target)
            return forcedDanmakuCombat || playerOpponents.contains(target.getUUID());
        return sessions.containsKey(owner.getUUID()) || proxy.targetEntity() == player
                || owner instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == player;
    }

	private boolean shouldEraseYoukaiHost(LivingEntity youkai) {
		if (youkai.isAlliedTo(player)) return false;
		return sessions.containsKey(youkai.getUUID())
                || youkai instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == player;
	}


	private static AABB hostSearchArea(Vec3 center, double radius) {
		double range = Math.max(ACTIVE_DANMAKU_HOST_SEARCH_RANGE, radius);
		return AABB.ofSize(center, range * 2, range * 2, range * 2);
	}

	private boolean shouldRemovePlayerOpponent(ServerLevel sl, UUID id) {
		var entity = sl.getEntity(id);
		return !(entity instanceof ServerPlayer target) || !target.isAlive() || target.level() != player.level() ||
				!HOLDER.get(target).hasPlayerOpponent(player.getUUID());
	}

	private void clearPlayerOpponents(ServerLevel sl, boolean reciprocal) {
		if (playerOpponents.isEmpty()) return;
		List<UUID> ids = List.copyOf(playerOpponents);
		playerOpponents.clear();
		resetPvpOpponentStatus();
		dirty = true;
		if (reciprocal) {
			for (UUID id : ids) {
				if (sl.getEntity(id) instanceof ServerPlayer target) {
					HOLDER.get(target).removePlayerOpponent(player.getUUID(), false, true);
				}
			}
		}
		settleCombatIfIdle();
	}

	private boolean removePlayerOpponent(UUID id, boolean reciprocal, boolean syncAfter) {
		if (!playerOpponents.remove(id)) return false;
		resetPvpOpponentStatus();
		dirty = true;
		if (reciprocal && player.level() instanceof ServerLevel sl && sl.getEntity(id) instanceof ServerPlayer target) {
			HOLDER.get(target).removePlayerOpponent(player.getUUID(), false, true);
		}
		settleCombatIfIdle();
		if (syncAfter) sync();
		return true;
	}

	private void resetPvpOpponentStatus() {
		pvpStatusSyncCooldown = 0;
		if (pvpStatusVisible && player instanceof ServerPlayer sp) {
			GensokyoDanmaku.HANDLER.toClientPlayer(PvpDanmakuStatusToClient.clearAll(), sp);
		}
		pvpStatusVisible = false;
	}

	private int eraseActiveDanmakuForHit(@Nullable LivingEntity source) {
		int erased = eraseActiveDanmaku(0, true);
		// A command-bound proxy may sit outside the player's host search area.
		// Clear the actual source's output as part of the same hit transition.
		if (source != null && player.level() instanceof ServerLevel sl) {
			for (EntitySpellProxyEntity proxy : sl.getEntitiesOfClass(EntitySpellProxyEntity.class,
					source.getBoundingBox().inflate(2))) {
				if (proxy.owner() == source && proxy.targetEntity() == player) {
					erased += proxy.eraseAllDanmakuAndCount(player);
				}
			}
		}
		if (source instanceof ServerPlayer sp) {
			SpellContainer.clearCombat(sp);
		}
		return erased;
	}

	private void restoreInitialBomb() {
		bomb = GrazeHelper.getInitialResource(player) * SHARD;
		dirty = true;
	}

	/**
	 * Public defeat entry (used by the certification No-Hit failure): run the
	 * full danmaku battle defeat flow — clear sessions, reset resources, apply
	 * weak/beaten, fire {@link StgCombatEvent.Defeat}.
	 */
	public void defeat(@Nullable LivingEntity fatalSource) {
		exitDanmakuCombatOnLastHit(fatalSource);
	}

	/**
	 * Full STG defeat: clear sessions, reset resources, apply weak/beaten, fire {@link StgCombatEvent.Defeat}.
	 */
	private void exitDanmakuCombatOnLastHit(@Nullable LivingEntity fatalSource) {
		// Snapshot opponents before clearing so external mods can settle dialogue/score.
		OpponentSnapshot snap = player instanceof ServerPlayer sp
				? snapshotOpponents(sp)
				: new OpponentSnapshot(List.of(), List.of());
		eraseDefeatDanmaku();
		// Defeat restores default resources (same as respawn)
		resetResourcesToDefault();
		for (var s : sessions.values()) {
			s.resetTarget(player);
		}
		sessions.clear();
		clearPlayerOpponents();
		forcedDanmakuCombat = false;
		certificationCombat = false;
		combatAdminBypass = false;
		statusInitialized = false;
		brokenSpellCards.clear();
		playerSpellActive = false;
		spellMovementRestricted = false;
		activeNonSpellCardKey = "";
		lastSpellUsedThisCombat = false;
		spellInvulnerable = false;
		hidden = 0;
		step = 0;
		weak = WEAK;
		if (player instanceof ServerPlayer sp) {
			SpellContainer.clear(sp);
			sp.playNotifySound(SoundEvents.PLAYER_DEATH, SoundSource.PLAYERS, 1.0f, 0.8f);
			int duration = YHModConfig.COMMON.beatenDurationTicks.get();
			boolean enteredBeaten = duration > 0 && !sp.hasEffect(YHEffects.BEATEN.holder())
					&& sp.addEffect(new MobEffectInstance(YHEffects.BEATEN.holder(), duration, 0));
			if (enteredBeaten && sp.level().getGameRules().getBoolean(GameRules.RULE_SHOWDEATHMESSAGES)) {
				var message = YHLangData.STG_DEFEAT.get(sp.getDisplayName());
				sp.server.getPlayerList().broadcastSystemMessage(message, false);
			}
			NeoForge.EVENT_BUS.post(new StgCombatEvent.Defeat(sp, fatalSource, snap.ids(), snap.entities()));
			sync();
		}
		dirty = true;
	}

	private void eraseDefeatDanmaku() {
		// Session hosts own the normal boss projectiles. Clear them before removing session metadata.
		eraseActiveDanmaku(0, true);
		if (!(player.level() instanceof ServerLevel level)) return;

		for (UUID opponentId : playerOpponents) {
			if (level.getEntity(opponentId) instanceof ServerPlayer opponent) {
				SpellContainer.clearCombat(opponent);
			}
		}

		Set<UUID> sessionIds = Set.copyOf(sessions.keySet());
		Set<UUID> cleanedProxies = new HashSet<>();
		cleanupDefeatSpellProxies(level, hostSearchArea(player.position(), ACTIVE_DANMAKU_HOST_SEARCH_RANGE),
				sessionIds, cleanedProxies);
		for (CombatSession session : sessions.values()) {
			LivingEntity opponent = session.getTarget(player);
			if (opponent != null) {
				cleanupDefeatSpellProxies(level,
						hostSearchArea(opponent.position(), ACTIVE_DANMAKU_HOST_SEARCH_RANGE),
						sessionIds, cleanedProxies);
			}
		}
	}

	private void cleanupDefeatSpellProxies(ServerLevel level, AABB area, Set<UUID> sessionIds,
										 Set<UUID> cleanedProxies) {
		for (EntitySpellProxyEntity proxy : level.getEntitiesOfClass(EntitySpellProxyEntity.class, area)) {
			if (!cleanedProxies.add(proxy.getUUID())) continue;
			LivingEntity owner = proxy.owner();
			boolean sessionOwner = owner != null && sessionIds.contains(owner.getUUID());
			boolean targetsDefeatedPlayer = proxy.targetEntity() == player;
			if ((sessionOwner || targetsDefeatedPlayer) && (owner == null || !owner.isAlliedTo(player))) {
				proxy.cleanup();
			}
		}
	}

	/** Snapshot of active Youkai sessions + player opponents for public STG events. */
	public OpponentSnapshot snapshotOpponents() {
		if (player instanceof ServerPlayer sp) return snapshotOpponents(sp);
		return new OpponentSnapshot(List.of(), List.of());
	}

	private OpponentSnapshot snapshotOpponents(ServerPlayer sp) {
		LinkedHashSet<UUID> ids = new LinkedHashSet<>();
		ArrayList<LivingEntity> entities = new ArrayList<>();
		for (var entry : sessions.entrySet()) {
			ids.add(entry.getKey());
			LivingEntity le = entry.getValue().getTarget(player);
			if (le != null && !entities.contains(le)) entities.add(le);
		}
		if (sp.level() instanceof ServerLevel sl) {
			for (UUID id : playerOpponents) {
				ids.add(id);
				if (sl.getEntity(id) instanceof LivingEntity le && !entities.contains(le)) {
					entities.add(le);
				}
			}
		} else {
			ids.addAll(playerOpponents);
		}
		return new OpponentSnapshot(List.copyOf(ids), List.copyOf(entities));
	}

	public record OpponentSnapshot(List<UUID> ids, List<LivingEntity> entities) {
	}

	/**
	 * Clear active combat sessions / opponents.
	 * Does not wipe life/bomb/power — those persist until death, defeat, or sleep top-up.
	 */
	public void clearCombatState(boolean eraseDanmaku) {
		if (eraseDanmaku) {
			eraseActiveDanmaku(0, true);
			if (player.level() instanceof ServerLevel level) {
				for (UUID opponentId : playerOpponents) {
					if (level.getEntity(opponentId) instanceof ServerPlayer opponent) {
						SpellContainer.clearCombat(opponent);
					}
				}
			}
		}
		for (var session : sessions.values()) {
			session.resetTarget(player);
		}
		sessions.clear();
		clearPlayerOpponents();
		forcedDanmakuCombat = false;
		combatAdminBypass = false;
		statusInitialized = false;
		brokenSpellCards.clear();
		playerSpellActive = false;
		spellMovementRestricted = false;
		activeNonSpellCardKey = "";
		lastSpellUsedThisCombat = false;
		spellInvulnerable = false;
		clearTransientPoints();
		step = 0;
		dirty = true;
		if (player instanceof ServerPlayer sp) {
			SpellContainer.clearCombat(sp);
			sync();
		}
	}

	public static void register() {
	}

	@SerialClass
	public static class CombatSession {

		@SerialField
		private UUID uuid;
		@SerialField
		private int uid;

		private LivingEntity youkai;

		public CombatSession init(LivingEntity e) {
			uuid = e.getUUID();
			uid = e.getId();
			youkai = e;
			return this;
		}

		public boolean shouldRemove(ServerLevel sl, Player player) {
			if (youkai == null) {
				if (sl.getEntity(uuid) instanceof LivingEntity e) {
					youkai = e;
					uid = youkai.getId();
				} else return true;
			}
			if (!youkai.isAlive() || !EntityStorageHelper.isPresent(youkai))
				return !vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager.hasDrainingDanmaku(youkai);
			return false;
		}

		@Nullable
		public LivingEntity getTarget(Player player) {
			if (youkai != null) return youkai;
			return player.level().getEntity(uid) instanceof LivingEntity le ? le : null;
		}

		protected void resetTarget(Player player) {
			if (getTarget(player) instanceof Mob mob && mob.getTarget() == player) {
				mob.setTarget(null);
			}
		}

		protected void eraseDanmaku(Player player) {
			LivingEntity target = getTarget(player);
			if (target instanceof vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntimeHost host) {
				host.eraseDanmaku(player);
			} else if (target != null) {
				var driver = vibe.liteming.gensokyodanmaku.content.spell.runtime.MobSpellManager.getDriver(target);
				if (driver != null) driver.eraseDanmaku(player);
			}
		}

	}

	public record InfoLine(String text, InfoIcon icon, int x, int y) {

	}

	public record InfoIcon(ResourceLocation loc, int w, int h) {

	}

	public enum HitType {
		NONE, INVUL, BOMB, LIFE, ERASE, LAST;

		public boolean skipDamage() {
			return this == BOMB || this == LIFE || this == INVUL || this == LAST;
		}

		public boolean erase() {
			return this == BOMB || this == LIFE || this == ERASE || this == LAST;
		}

	}

}

