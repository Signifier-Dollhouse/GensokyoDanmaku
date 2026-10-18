package vibe.liteming.gensokyodanmaku.content.client;

import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.IItemDecorator;

public class DanmakuItemDeco implements IItemDecorator {

	@Override
	public boolean render(GuiGraphics g, Font font, ItemStack stack, int x, int y) {
		Player player = Minecraft.getInstance().player;

		// 1. Non-spell has the highest priority: blue border when inactive, gold border when active
		if (DynamicSpellItem.isNonSpell(stack)) {
			int color = (player != null && DanmakuClientState.isNonSpellActive(player, stack))
					? 0xffffc928 : 0xff267dff;
			drawBorder(g, x, y, color);
			return true;
		}

		// 2. Bound spell drafts (unfinished, uncertified, non-non-spell): white border
		if (DanmakuClientState.isBoundSpellDraft(stack)) {
			drawBorder(g, x, y, 0xffffffff);
			return true;
		}

		// 3. Local player suppression state: red overlay
		if (DanmakuClientState.isLocalPlayerSuppressed()) {
			g.fill(x, y, x + 16, y + 16, 0x7fff0000);
			return true;
		}

		if (player == null || !GrazeHelper.isSpellStack(stack)) return false;

		// 4. Last spell cooldown progress overlay
		float cooldown = DanmakuClientState.getLastSpellCooldownProgress(
				player, stack, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
		boolean rendered = cooldown > 0;
		if (rendered) {
			int height = (int) Math.ceil(16 * cooldown);
			g.fill(x, y + 16 - height, x + 16, y + 16, 0x99cc2020);
		}

		// 5. Battle spell cards: green border for the next castable card, red border for uncastable
		boolean castable = DanmakuClientState.isSpellCardCastable(player, stack);
		ItemStack next = DanmakuClientState.findNextCastableSpellCard(player);
		boolean selected = !next.isEmpty() && (next == stack || ItemStack.matches(next, stack));
		if (!selected && castable) return rendered;
		int color = selected ? 0xff20d060 : 0xffff3333;
		drawBorder(g, x, y, color);
		return true;
	}

	private static void drawBorder(GuiGraphics g, int x, int y, int color) {
		g.fill(x, y, x + 16, y + 1, color);
		g.fill(x, y + 15, x + 16, y + 16, color);
		g.fill(x, y + 1, x + 1, y + 15, color);
		g.fill(x + 15, y + 1, x + 16, y + 15, color);
	}
}
