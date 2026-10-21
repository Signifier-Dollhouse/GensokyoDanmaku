package vibe.liteming.gensokyodanmaku.content.client;

import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellItemCost;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Client-only projection of the local player's danmaku visibility state. */
public final class DanmakuClientState {
	private DanmakuClientState() {
	}

	/** YH uses the projectile's emission snapshot before owner-level packet fading. */
	public static boolean isFriendlyToLocalPlayer(SimplifiedProjectile projectile) {
		Player player = Minecraft.getInstance().player;
		if (player != null) {
			if (projectile instanceof RuntimeDanmakuBulletEntity bullet
					&& bullet.isPlayerSpellProjectile()) return !bullet.isHarmfulToPlayer(player.getUUID());
			if (projectile instanceof RuntimeDanmakuLaserEntity laser
					&& laser.isPlayerSpellProjectile()) return !laser.isHarmfulToPlayer(player.getUUID());
		}
		return projectile instanceof IDanmakuEntity danmaku && danmaku.isClientFriendly();
	}

	public static boolean isLocalPlayerSuppressed() {
		Player player = Minecraft.getInstance().player;
		if (player == null) return false;
		var cap = GrazeCapability.HOLDER.get(player);
		return cap.isPlayerSpellActive() || cap.isInvul() || cap.isWeak();
	}

	public static boolean isNonSpellActive(Player player, ItemStack stack) {
		if (player == null || stack.isEmpty() || !DynamicSpellItem.isNonSpell(stack)) return false;
		return GrazeCapability.HOLDER.get(player).isNonSpellActive(GrazeHelper.spellCardKey(stack));
	}

	public static boolean isBoundSpellDraft(ItemStack stack) {
		return stack.getItem() instanceof DynamicSpellItem
				&& DynamicSpellItem.getSpellId(stack) != null
				&& !DynamicSpellItem.isComplete(stack)
				&& !CertifiedSpellValidator.isCertified(stack);
	}

	public static float getLastSpellCooldownProgress(Player player, ItemStack stack, float partialTick) {
		if (player == null || !(stack.getItem() instanceof DynamicSpellItem)
				|| DynamicSpellItem.getCardType(stack) != SpellCardType.LAST_SPELL) return 0;
		return GrazeCapability.HOLDER.get(player).getLastSpellCooldownProgress(partialTick);
	}

	public static boolean isSpellCardCastable(Player player, ItemStack stack) {
		if (player == null || stack.isEmpty()) return false;
		var cap = GrazeCapability.HOLDER.get(player);
		String cardKey = GrazeHelper.spellCardKey(stack);
		if (cap.isSpellCardUnavailable(cardKey)) {
			return false;
		}
		SpellCardType type = stack.getItem() instanceof DynamicSpellItem
				? DynamicSpellItem.getCardType(stack) : SpellCardType.NORMAL;
		if (type == SpellCardType.NON_SPELL) return false;
		if (type == SpellCardType.LAST_SPELL) {
			return cap.getBomb() <= 0 && cap.canActivateLastSpell() && !cap.isPlayerSpellActive();
		}

		boolean inCombat = cap.isInDanmakuCombat();
		if (player.getAbilities().instabuild) return true;
		long costUnits = SpellItemCost.getPayableStackCostUnits(stack, inCombat);
		if (inCombat) {
			long requiredRawBomb = Math.max(1, (long) Math.ceil(costUnits / 20.0));
			return cap.getBomb() >= requiredRawBomb;
		} else {
			int xpLevels = (int) Math.ceil(costUnits / 20.0);
			return player.experienceLevel >= xpLevels;
		}
	}

	public static ItemStack findNextCastableSpellCard(Player player) {
		if (player == null) return ItemStack.EMPTY;
		ItemStack mainhand = player.getMainHandItem();
		if (isCastableSpellStack(player, mainhand)) return mainhand;
		ItemStack offhand = player.getOffhandItem();
		if (isCastableSpellStack(player, offhand)) return offhand;
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.items.size(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (isCastableSpellStack(player, stack)) return stack;
		}
		return vibe.liteming.gensokyodanmaku.compat.curios.CuriosSpellCards.findFirstSpellItem(
				player, stack -> isCastableSpellStack(player, stack));
	}

	private static boolean isCastableSpellStack(Player player, ItemStack stack) {
		return GrazeHelper.isSpellStack(stack) && !DynamicSpellItem.isNonSpell(stack)
				&& isSpellCardCastable(player, stack);
	}
}
