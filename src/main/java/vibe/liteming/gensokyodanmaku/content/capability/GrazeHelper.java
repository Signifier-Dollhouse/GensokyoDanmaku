package vibe.liteming.gensokyodanmaku.content.capability;

import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.ISpellItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellItemCost;
import vibe.liteming.gensokyodanmaku.content.spell.payment.SpellCostContext;
import vibe.liteming.gensokyodanmaku.compat.curios.CuriosSpellCards;
import java.util.function.Predicate;
import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;
import vibe.liteming.gensokyodanmaku.compat.stg.event.StgCombatEvent;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import vibe.liteming.gensokyodanmaku.init.registrate.YHAttributes;
import vibe.liteming.gensokyodanmaku.init.registrate.YHEffects;
import vibe.liteming.gensokyodanmaku.init.registrate.YHSounds;
import vibe.liteming.gensokyodanmaku.mixin.LivingEntityLootInvoker;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import dev.xkmc.danmakuapi.api.IYoukaiEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuHostProxy;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRuntimeHost;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.common.NeoForge;
import dev.xkmc.fastprojectileapi.entity.GrazingEntity;
import vibe.liteming.gensokyodanmaku.events.DanmakuGrazeEvent;

public final class GrazeHelper {

	public static final double SPELL_TARGET_RANGE = 64.0;

	private GrazeHelper() {}

	/** Server-side graze settlement; mirrors YH's event and per-tick feedback ordering. */
	public static void graze(Player player, GrazingEntity projectile) {
		if (player.level().isClientSide()) return;
		var cap = GrazeCapability.HOLDER.get(player);
		if (cap.isInvul()) return;
		if (NeoForge.EVENT_BUS.post(new DanmakuGrazeEvent(player, projectile)).isCanceled()) return;
		if (cap.graze() && player instanceof ServerPlayer sp) {
			GensokyoDanmaku.HANDLER.toClientPlayer(new GrazeToClient(0), sp);
		}
	}

	/** Ordinary API item fire is locked during recovery and spell-card release. */
	public static boolean forbidItemDanmaku(Player player) {
		var cap = GrazeCapability.HOLDER.get(player);
		return forbidDanmaku(player) || cap.isInvul() || cap.isWeak()
				|| isPlayerSpellBeingCast(player);
	}

	public static boolean isPlayerSpellBeingCast(Player player) {
		return GrazeCapability.HOLDER.get(player).isPlayerSpellActive()
				|| SpellContainer.hasActiveSpellCard(player);
	}

	public static void onPlayerSpellCast(ServerPlayer player) {
		GrazeCapability.HOLDER.get(player).startPlayerSpell();
	}

	/** Terminal spell-health settlement, adapted from YH's native Youkai path. */
	public static boolean tryDanmakuDefeat(Player player, LivingEntity entity,
			DamageSource source) {
		if (entity instanceof Player || !(entity.level() instanceof ServerLevel level)) return false;
		var cap = GrazeCapability.HOLDER.get(player);
		boolean danmakuVictory = cap.isInSession(entity.getUUID());
		if (player instanceof ServerPlayer serverPlayer) {
			var snapshot = cap.snapshotOpponents();
			NeoForge.EVENT_BUS.post(
					new StgCombatEvent.Victory(
							serverPlayer, entity, snapshot.ids(), snapshot.entities()));
		}
		boolean defeated = danmakuVictory && entity.addEffect(new MobEffectInstance(
				YHEffects.BEATEN.holder(),
				YHModConfig.COMMON.beatenDurationTicks.get(), 0));
		if (defeated) {
			entity.setHealth(entity.getMaxHealth());
			entity.setLastHurtByPlayer(player);
			((LivingEntityLootInvoker) entity)
					.gensokyoDanmaku$dropAllDeathLoot(level, source);
		}
		cap.stopSession(entity.getUUID(), StgCombatEvent.SessionEndReason.VICTORY);
		return defeated;
	}

	public static boolean canReceiveDanmaku(Player player) {
		return player != null && !player.isCreative() && !player.isSpectator() && player.isAlive()
				&& !player.hasEffect(vibe.liteming.gensokyodanmaku.init.registrate.YHEffects.BEATEN.holder());
	}

	public static boolean isManualCombatMode() {
		return YHModConfig.COMMON.manualDanmakuCombat.get();
	}

	public static int getMaxResource(Player player) {
		int add = 0;
		if (player != null && player.getAttributes().hasAttribute(YHAttributes.MAX_RESOURCE.holder())) {
			add = (int) player.getAttributeValue(YHAttributes.MAX_RESOURCE.holder());
		}
		return YHModConfig.COMMON.danmakuMaxResource.get() + add;
	}

	public static double getEffectivePowerLevel(Player player) {
		return Mth.clamp(GrazeCapability.HOLDER.get(player).getPowerLevel(), 0, Math.max(0, getMaxPower(player)));
	}

	public static double getMaximumPowerLevel() {
		return Math.max(0, YHModConfig.COMMON.danmakuMaxPower.get() + YHAttributes.MAX_POWER_BONUS_LIMIT);
	}

	public static int getMaxPower(Player player) {
		int add = 0;
		if (player != null && player.getAttributes().hasAttribute(YHAttributes.MAX_POWER.holder())) {
			add = (int) player.getAttributeValue(YHAttributes.MAX_POWER.holder());
		}
		return YHModConfig.COMMON.danmakuMaxPower.get() + add;
	}

	public static float getHitBoxScale(Player player) {
		if (player != null && player.getAttributes().hasAttribute(YHAttributes.HITBOX.holder())) {
			return (float) Math.max(0, player.getAttributeValue(YHAttributes.HITBOX.holder()));
		}
		return 1.0f;
	}

	public static boolean forbidDanmaku(Player player) {
		return player.hasEffect(vibe.liteming.gensokyodanmaku.init.registrate.YHEffects.BEATEN.holder());
	}

	public static boolean isSpellStack(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return false;
		if (stack.getItem() instanceof ISpellItem spell) {
			return spell.isCastReady(stack);
		}
		return stack.getItem() instanceof dev.xkmc.danmakuapi.content.item.SpellItem;
	}

	public static boolean hasSpellCard(Player player) {
		return !findSpellItem(player, stack -> isAvailableSpellStack(player, stack, true)).isEmpty();
	}

	/** YH hand/inventory/Curios selection order, shared by entry, casts and bombs. */
	private static ItemStack findSpellItem(Player player, Predicate<ItemStack> predicate) {
		if (player == null) return ItemStack.EMPTY;
		ItemStack main = player.getMainHandItem();
		if (predicate.test(main)) return main;
		ItemStack off = player.getOffhandItem();
		if (predicate.test(off)) return off;
		for (var stack : player.getInventory().items) {
			if (predicate.test(stack)) return stack;
		}
		return CuriosSpellCards.findFirstSpellItem(player, predicate);
	}

	public static ItemStack findSpellCard(Player player) {
		return findSpellItem(player, stack -> isAvailableSpellStack(player, stack, false));
	}

	private static boolean isAvailableSpellStack(Player player, ItemStack stack, boolean forCombatEntry) {
		if (!isSpellStack(stack) || !(stack.getItem() instanceof ISpellItem)) return false;
		if (stack.getItem() instanceof DynamicSpellItem && DynamicSpellItem.isNonSpell(stack)) return false;
		if (GrazeCapability.HOLDER.get(player).isSpellCardUnavailable(spellCardKey(stack))) return false;
		return !(player instanceof ServerPlayer sp) || (forCombatEntry
				? SpellItemCost.canAffordCombatEntry(sp, stack) : SpellItemCost.canAfford(sp, stack));
	}

	public static ItemStack findNonSpell(Player player) {
		return findSpellItem(player, GrazeHelper::isAvailableNonSpell);
	}

	private static boolean isAvailableNonSpell(ItemStack stack) {
		return isSpellStack(stack) && stack.getItem() instanceof DynamicSpellItem
				&& DynamicSpellItem.isNonSpell(stack);
	}

	public static boolean castSpell(ServerPlayer player) {
		return castSpell(player, findSpellCard(player));
	}

	public static boolean castSpell(ServerPlayer player, ItemStack stack) {
		boolean nonSpell = stack.getItem() instanceof DynamicSpellItem && DynamicSpellItem.isNonSpell(stack);
		if (!nonSpell && forbidSpellCardWithMessage(player)) return false;
		if (!(stack.getItem() instanceof ISpellItem spell)) return false;
		if (player.getCooldowns().isOnCooldown(stack.getItem())) return false;
		ItemStack activation = stack.copyWithCount(1);
		boolean success = spell.castSpell(stack, player, !player.getAbilities().instabuild, true);
		if (success) GensokyoDanmaku.HANDLER.toClientPlayer(
				new vibe.liteming.gensokyodanmaku.content.spell.client.SpellCardActivationToClient(activation), player);
		return success;
	}

	public static boolean tryToggleManualCombat(Player player) {
		if (player.level().isClientSide()) return false;
		if (!(player instanceof ServerPlayer sp)) return false;
		if (!isManualCombatMode() || !canReceiveDanmaku(sp)) return false;
		if (forbidDanmaku(sp)) {
			return false;
		}
		var trial = vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager.INSTANCE
				.getActiveTrial(sp);
		if (trial != null && trial.occupiesCombat()) {
			return false;
		}
		var cap = GrazeCapability.HOLDER.get(sp);
		if (cap.isInDanmakuCombat()) {
			cap.clearCombatState(true);
			sp.displayClientMessage(YHLangData.STG_EXIT.get(), true);
			return true;
		}
		if (!hasSpellCard(sp)) {
			sp.displayClientMessage(YHLangData.STG_NEED_SPELL.get(), true);
			return false;
		}
		cap.setForcedDanmakuCombat(true, false);
		cap.sync();
		sp.displayClientMessage(YHLangData.STG_ENTER.get(), true);
		return true;
	}

	public static boolean tryCastBombSpell(ServerPlayer player) {
		if (forbidDanmaku(player)) return false;
		ItemStack stack = findSpellCardForAutoBomb(player);
		if (!(stack.getItem() instanceof ISpellItem spell)) return false;
		ItemStack activation = stack.copyWithCount(1);
		// The spell payment router is the only Bomb deduction path.
		boolean success = spell.castSpell(stack, player, !player.getAbilities().instabuild, true);
		if (success) GensokyoDanmaku.HANDLER.toClientPlayer(
				new vibe.liteming.gensokyodanmaku.content.spell.client.SpellCardActivationToClient(activation), player);
		return success;
	}

	public static ItemStack findSpellCardForAutoBomb(ServerPlayer player) {
		ItemStack ordinary = findBombCard(player, false);
		if (!ordinary.isEmpty() || GrazeCapability.HOLDER.get(player).getBomb() > 0) return ordinary;
		return findBombCard(player, true);
	}

	private static ItemStack findBombCard(ServerPlayer player, boolean lastOnly) {
		java.util.function.Predicate<ItemStack> usable = stack -> {
			if (!(stack.getItem() instanceof ISpellItem spell) || !spell.isCastReady(stack)) return false;
			if (stack.getItem() instanceof DynamicSpellItem && DynamicSpellItem.isNonSpell(stack)) return false;
			boolean last = stack.getItem() instanceof DynamicSpellItem
					&& DynamicSpellItem.getCardType(stack) == vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType.LAST_SPELL;
			return last == lastOnly && !player.getCooldowns().isOnCooldown(stack.getItem())
					&& !GrazeCapability.HOLDER.get(player).isSpellCardUnavailable(spellCardKey(stack))
					&& vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellItemCost.canAfford(player, stack);
		};
		return findSpellItem(player, usable);
	}

	public static PlayerDanmakuPolicy.TargetDisposition classifyPlayerSpellTarget(Class<?> entityClass, boolean playerHasTeam) {
		return PlayerDanmakuPolicy.classifyTarget(
				Player.class.isAssignableFrom(entityClass), playerHasTeam,
				false,
				IYoukaiEntity.class.isAssignableFrom(entityClass) || SpellRuntimeHost.class.isAssignableFrom(entityClass),
				Enemy.class.isAssignableFrom(entityClass),
				NeutralMob.class.isAssignableFrom(entityClass));
	}

	/** Original YH collateral-target policy for player spells without an explicit lock. */
	public static boolean isUntargetedPlayerSpellTarget(Player player, @Nullable LivingEntity target) {
		if (target == null || target == player || !target.isAlive() || target.level() != player.level()
				|| player.isAlliedTo(target) || target instanceof DanmakuHostProxy) return false;
		if (target instanceof ShooterEntity shooter) {
			var owner = shooter.getOwner();
			return owner != player && (owner == null || !player.isAlliedTo(owner));
		}
		var disposition = classifyPlayerSpellTarget(target.getClass(),
				target instanceof Player candidate && candidate.getTeam() != null);
		boolean engaged = (target instanceof IYoukaiEntity || target instanceof SpellRuntimeHost)
				&& GrazeCapability.HOLDER.get(player).isInSession(target.getUUID());
		if (!engaged && target instanceof IYoukaiEntity youkai) engaged = youkai.isTarget(player);
		if (!engaged && target instanceof Mob mob) engaged = mob.getTarget() == player;
		return PlayerDanmakuPolicy.isUntargetedTarget(disposition, engaged);
	}

	public record GrazeToClient(int type) implements SerialPacketBase<GrazeToClient> {
		@Override
		public void handle(Player player) {
			playClientSound(type);
		}

		@OnlyIn(Dist.CLIENT)
		private static void playClientSound(int type) {
			var clientPlayer = Minecraft.getInstance().player;
			if (clientPlayer == null) return;
			if (type == 0) {
				var r = clientPlayer.getRandom();
				clientPlayer.playSound(YHSounds.GRAZE.get(), r.nextFloat() * 0.2f + 1, r.nextFloat() * 0.2f + 1f);
			} else {
				clientPlayer.playSound(YHSounds.MISS.get(), 0.7f, 1);
			}
		}
	}

	public static int getInitialResource(Player player) {
		int add = 0;
		if (player != null && player.getAttributes() != null && player.getAttributes().hasAttribute(YHAttributes.INITIAL_RESOURCE.holder())) {
			add = (int) player.getAttributeValue(YHAttributes.INITIAL_RESOURCE.holder());
		}
		return YHModConfig.COMMON.initialResource.get() + add;
	}

	public static int getInitialPower(Player player) {
		int add = 0;
		if (player != null && player.getAttributes() != null && player.getAttributes().hasAttribute(YHAttributes.INITIAL_POWER.holder())) {
			add = (int) player.getAttributeValue(YHAttributes.INITIAL_POWER.holder());
		}
		return YHModConfig.COMMON.initialPower.get() + add;
	}

	public static double getGrazeEffectiveness(Player player) {
		double add = 0;
		if (player != null && player.getAttributes() != null && player.getAttributes().hasAttribute(YHAttributes.GRAZE_EFFECTIVENESS.holder())) {
			add = player.getAttributeValue(YHAttributes.GRAZE_EFFECTIVENESS.holder());
		}
		return YHModConfig.COMMON.grazeEffectiveness.get() + add;
	}

	public static Vec3 getAimDirection(Player player) {
		return player.getViewVector(1.0F);
	}

	public static Vec3 getAimTarget(Player player, Vec3 origin) {
		return origin.add(getAimDirection(player).scale(SPELL_TARGET_RANGE));
	}

	public static String spellCardKey(ItemStack stack) {
		String certificateId = CertifiedSpellValidator.getCertificateId(stack);
		if (certificateId != null) return "certificate:" + certificateId;
		if (stack.getItem() instanceof DynamicSpellItem) {
			var spellId = DynamicSpellItem.getSpellId(stack);
			if (spellId != null) return "spell:" + spellId;
		}
		return "item:" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
	}

	public static boolean tryForceCloseSpell(ServerPlayer player, ItemStack stack) {
		if (!SpellContainer.hasActiveSpell(player)) return false;
		var cap = GrazeCapability.HOLDER.get(player);
		if (cap.isNonSpellActive(spellCardKey(stack))) {
			SpellContainer.clearActiveNonSpell(player);
			cap.clearActiveNonSpellCard();
			return true;
		}
		return SpellContainer.forceCloseActiveSpell(player, spellCardKey(stack));
	}

	public static void closeActiveNonSpellForEditor(ServerPlayer player) {
		SpellContainer.clearActiveNonSpell(player);
	}

	public static boolean forbidSpellCardWithMessage(Player player) {
		if (forbidDanmaku(player)) return true;
		if (player instanceof ServerPlayer sp) {
			var trial = vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager.INSTANCE.getActiveTrial(sp);
			if (trial != null && trial.occupiesCombat()) {
				if (trial.isActive()) trial.onPlayerCastsOtherSpell();
				return true;
			}
		}
		return false;
	}

	@Nullable
	public static LivingEntity getTarget(Player player) {
		return GrazeCapability.HOLDER.get(player).findAny(player).orElse(null);
	}

	@Nullable
	public static LivingEntity resolveSpellTarget(Player player) {
		var aim = selectSpellTarget(player);
		aim.beginSession(player, false);
		return aim.target();
	}

	/** Selecting a target must not start combat until the proxy actually joins the world. */
	public record SpellAim(@Nullable LivingEntity target, boolean startSession) {
		/** Quote the first targeted cast without publishing a session before payment. */
		public SpellCostContext paymentContext(ServerPlayer player) {
			if (GrazeCapability.HOLDER.get(player).isInDanmakuCombat()) return SpellCostContext.SPELL_CAST_STG;
			if (!startSession || target == null || !canReceiveDanmaku(player)) return SpellCostContext.SPELL_CAST_NON_STG;
			boolean entering = target instanceof Player opponent
					? canReceiveDanmaku(opponent) && (!isManualCombatMode() || hasSpellCard(player))
					: (target instanceof IYoukaiEntity || target instanceof SpellRuntimeHost) && !isManualCombatMode();
			return entering ? SpellCostContext.SPELL_CAST_STG : SpellCostContext.SPELL_CAST_NON_STG;
		}

		public void beginSession(Player player, boolean nonSpell) {
			if (startSession && target != null) addSession(player, target);
		}
	}

	public static SpellAim selectSpellTarget(Player player) {
		LivingEntity target = dev.xkmc.l2library.content.raytrace.RayTraceUtil.serverGetTarget(player);
		if (isValidPlayerSpellTarget(player, target)) {
			return new SpellAim(target, true);
		}
		target = getTarget(player);
		return new SpellAim(isValidPlayerSpellTarget(player, target) ? target : null, false);
	}

	public static boolean isValidPlayerSpellTarget(Player player, @Nullable LivingEntity target) {
		if (vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationContactGateway.blocksContact(player, target)) return false;
		if (target == null || target == player || !target.isAlive() || target.level() != player.level()
				|| player.isAlliedTo(target) || target instanceof DanmakuHostProxy) return false;
		if (target instanceof ShooterEntity shooter) {
			var owner = shooter.getOwner();
			return owner != player && (owner == null || !player.isAlliedTo(owner));
		}
		if (target instanceof IYoukaiEntity || target instanceof SpellRuntimeHost || target instanceof Player) return true;
		if (target instanceof Enemy) return true;
		return target instanceof Mob mob && mob.getTarget() == player;
	}

	/** Establish the original YH targeting session before the spell emits projectiles. */
	public static void addSession(Player player, LivingEntity target) {
		if (player.level().isClientSide() || !canReceiveDanmaku(player)) return;
		var cap = GrazeCapability.HOLDER.get(player);
		if (target instanceof DanmakuHostProxy) return;
		if (target instanceof IYoukaiEntity || target instanceof SpellRuntimeHost) {
			if (isManualCombatMode() && !cap.isInDanmakuCombat()) return;
			if (!cap.isInSession(target.getUUID())) cap.initSession(target);
			return;
		}
		if (target instanceof Player opponent) enterPvpSpellDuel(player, opponent);
	}

	/** YH manual/automatic PvP entry, shared by native and data-driven spell cards. */
	public static void enterPvpSpellDuel(Player attacker, Player opponent) {
		if (attacker.level().isClientSide()) return;
		if (attacker == opponent || attacker.level() != opponent.level() || attacker.isAlliedTo(opponent)) return;
		if (!canReceiveDanmaku(attacker) || !canReceiveDanmaku(opponent)) return;
		if (vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager.INSTANCE.isOccupyingCombat(attacker)
				|| vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager.INSTANCE.isOccupyingCombat(opponent)) return;
		var atkCap = GrazeCapability.HOLDER.get(attacker);
		var defCap = GrazeCapability.HOLDER.get(opponent);
		if (atkCap.isCertificationCombat() || defCap.isCertificationCombat()) return;
		if (isManualCombatMode()) {
			if (!atkCap.isForcedDanmakuCombat() && !hasSpellCard(attacker)) return;
			if (!atkCap.isForcedDanmakuCombat()) atkCap.setForcedDanmakuCombat(true, false);
			if (hasSpellCard(opponent) || defCap.isForcedDanmakuCombat()) {
				if (!defCap.isForcedDanmakuCombat()) defCap.setForcedDanmakuCombat(true, false);
				atkCap.addPlayerOpponent(opponent);
				defCap.addPlayerOpponent(attacker);
				defCap.sync();
			}
			atkCap.sync();
			return;
		}
		atkCap.addPlayerOpponent(opponent);
		defCap.addPlayerOpponent(attacker);
		atkCap.sync();
		defCap.sync();
	}
}
