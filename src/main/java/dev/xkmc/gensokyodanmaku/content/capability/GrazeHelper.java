package dev.xkmc.gensokyodanmaku.content.capability;

import dev.xkmc.gensokyodanmaku.init.registrate.YHAttributes;
import dev.xkmc.gensokyodanmaku.content.spell.item.SpellContainer;
import dev.xkmc.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator;
import dev.xkmc.gensokyodanmaku.content.item.danmaku.SpellItemCost;

import net.minecraft.world.entity.LivingEntity;

import net.minecraft.world.phys.Vec3;

import dev.xkmc.gensokyodanmaku.init.GensokyoDanmaku;
import dev.xkmc.gensokyodanmaku.init.data.YHModConfig;
import dev.xkmc.gensokyodanmaku.init.registrate.YHSounds;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

public final class GrazeHelper {

	public static boolean isPlayerSpellBeingCast(Player player) {
		return GrazeCapability.HOLDER.get(player).isPlayerSpellActive()
				|| SpellContainer.hasActiveSpellCard(player);
	}

	public static void onPlayerSpellCast(ServerPlayer player) {
		GrazeCapability.HOLDER.get(player).startPlayerSpell();
	}

	public static final double SPELL_TARGET_RANGE = 64.0;

	private GrazeHelper() {}

		public static boolean canReceiveDanmaku(Player player) {
		return player != null && !player.isSpectator() && player.isAlive();
	}

	public static boolean isManualCombatMode() {
		return YHModConfig.COMMON.manualDanmakuCombat.get();
	}

	public static int getMaxResource(Player player) {
		return YHModConfig.COMMON.initialResource.get();
	}

public static double getEffectivePowerLevel(Player player) {
		return Mth.clamp(GrazeCapability.HOLDER.get(player).getPower(), 0, Math.max(0, getMaxPower(player)));
	}

	public static double getMaximumPowerLevel() {
		return Math.max(0, YHModConfig.COMMON.danmakuMaxPower.get() + 500);
	}

	public static int getMaxPower(Player player) {
		return YHModConfig.COMMON.danmakuMaxPower.get();
	}

	public static float getHitBoxScale(Player player) {
		return 1.0f;
	}

	public static boolean forbidDanmaku(Player player) {
		return false;
	}

	public static boolean isSpellStack(ItemStack stack) {
		return stack.getItem() instanceof dev.xkmc.danmakuapi.content.item.SpellItem;
	}

	public static ItemStack findNonSpell(Player player) {
		return ItemStack.EMPTY;
	}

	public static boolean castSpell(ServerPlayer player) {
		return false;
	}

	public static boolean castSpell(ServerPlayer player, ItemStack stack) {
		return false;
	}

	public static boolean tryToggleManualCombat(ServerPlayer player) {
		var cap = GrazeCapability.HOLDER.get(player);
		boolean next = !cap.isInDanmakuCombat();
		cap.setForcedDanmakuCombat(next, true);
		cap.sync();
		return next;
	}

	public static boolean tryCastBombSpell(ServerPlayer player) {
		var cap = GrazeCapability.HOLDER.get(player);
		if (cap.getBomb() <= 0) return false;
		cap.setBomb(cap.getBomb() - 1);
		cap.sync();
		return true;
	}

	public static boolean hasSpellCard(Player player) {
		return false;
	}

	public static PlayerDanmakuPolicy.TargetDisposition classifyPlayerSpellTarget(Class<?> entityClass, boolean playerHasTeam) {
		return PlayerDanmakuPolicy.classifyTarget(
				net.minecraft.world.entity.player.Player.class.isAssignableFrom(entityClass), playerHasTeam,
				false,
				false,
				net.minecraft.world.entity.monster.Enemy.class.isAssignableFrom(entityClass),
				net.minecraft.world.entity.NeutralMob.class.isAssignableFrom(entityClass));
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
		return YHModConfig.COMMON.initialResource.get() +
				(int) player.getAttributeValue(YHAttributes.INITIAL_RESOURCE.holder());
	}

	public static int getInitialPower(Player player) {
		return YHModConfig.COMMON.initialPower.get() +
				(int) player.getAttributeValue(YHAttributes.INITIAL_POWER.holder());
	}

	public static double getGrazeEffectiveness(Player player) {
		return YHModConfig.COMMON.grazeEffectiveness.get() +
				player.getAttributeValue(YHAttributes.GRAZE_EFFECTIVENESS.holder());
	}


	public static Vec3 getAimDirection(Player player) {
		return player.getViewVector(1.0F);
	}

	public static Vec3 getAimTarget(Player player, Vec3 origin) {
		return origin.add(getAimDirection(player).scale(SPELL_TARGET_RANGE));
	}

	public static String spellCardKey(ItemStack stack) {
		if (stack.getItem() instanceof dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem) {
			var spellId = dev.xkmc.gensokyodanmaku.content.item.danmaku.DynamicSpellItem.getSpellId(stack);
			if (spellId != null) return "spell:" + spellId;
		}
		return "item:" + net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
	}

	public static boolean tryForceCloseSpell(ServerPlayer player, ItemStack stack) {
		var cap = GrazeCapability.get(player);
		if (cap != null && cap.isNonSpellActive(spellCardKey(stack))) {
			cap.clearActiveNonSpellCard();
			return true;
		}
		return false;
	}

	public static void closeActiveNonSpellForEditor(ServerPlayer player) {
		var cap = GrazeCapability.get(player);
		if (cap != null && cap.getActiveNonSpellCardKey() != null) {
			cap.clearActiveNonSpellCard();
		}
	}

	public static boolean forbidSpellCardWithMessage(Player player) {
		return forbidDanmaku(player);
	}

	public static LivingEntity resolveSpellTarget(Player player) {
		LivingEntity target = dev.xkmc.l2library.content.raytrace.RayTraceUtil.serverGetTarget(player);
		if (target != null && target != player && target.isAlive() && target.level() == player.level() && !player.isAlliedTo(target)) {
			return target;
		}
		return null;
	}
}
