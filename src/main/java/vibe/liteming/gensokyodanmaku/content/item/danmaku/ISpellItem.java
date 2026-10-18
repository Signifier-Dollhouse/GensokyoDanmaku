package vibe.liteming.gensokyodanmaku.content.item.danmaku;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public interface ISpellItem {

	default boolean isCastReady(ItemStack stack) {
		return true;
	}

	boolean castSpell(ItemStack stack, Player player, boolean consume, boolean cooldown);
}
